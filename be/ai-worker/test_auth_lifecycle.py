"""Isolated HTTP fixtures only; no owner credentials, services or model loading."""
import json
import traceback
import unittest
from concurrent.futures import ThreadPoolExecutor
from threading import Barrier
from unittest.mock import patch

import requests
from pydantic import SecretStr
import backend_client as client


def response(status=200, payload=None):
    result = requests.Response()
    result.status_code = status
    result._content = json.dumps(payload).encode() if payload is not None else b''
    return result


class AuthLifecycleTest(unittest.TestCase):
    def setUp(self):
        self.stack = []
        for name, value in [('BACKEND_JWT_TOKEN', ''), ('BACKEND_USERNAME', 'fixture-worker'),
                            ('BACKEND_PASSWORD', 'fixture-password'),
                            ('AI_CALLBACK_SECRET', SecretStr('fixture-only-worker-secret-32bytes'))]:
            item = patch.object(client.config, name, value)
            item.start();self.addCleanup(item.stop)
        for name, value in [('_cached_login_token', 'old-jwt'), ('_login_generation', 0)]:
            item = patch.object(client, name, value)
            item.start();self.addCleanup(item.stop)

    def test_initial_login_is_cached_and_never_sends_secret_or_bearer(self):
        client._cached_login_token = None
        with patch.object(client.requests, 'post', return_value=response(200, {'accessToken': 'new-jwt'})) as post:
            self.assertEqual(client.resolve_access_token(), 'new-jwt')
            self.assertEqual(client.resolve_access_token(), 'new-jwt')
            post.assert_called_once()
            self.assertEqual(post.call_args.kwargs['json'], {'username': 'fixture-worker', 'password': 'fixture-password'})
            self.assertNotIn('headers', post.call_args.kwargs)
            self.assertFalse(post.call_args.kwargs['allow_redirects'])

    def test_catalog_401_logs_in_once_and_retries_with_new_jwt(self):
        with patch.object(client.requests, 'get', side_effect=[response(401), response(200, [])]) as get, \
                patch.object(client.requests, 'post', return_value=response(200, {'accessToken': 'new-jwt'})) as post:
            self.assertEqual(client.fetch_products(), [])
            post.assert_called_once();self.assertEqual(get.call_count, 2)
            self.assertEqual(get.call_args_list[0].kwargs['headers'], {'Authorization': 'Bearer old-jwt'})
            self.assertEqual(get.call_args_list[1].kwargs['headers'], {'Authorization': 'Bearer new-jwt'})

    def test_planogram_and_managed_media_share_bounded_renewal(self):
        for operation, success in [(lambda: client.fetch_planogram('pg-a'), response(200, {'planogramId': 'pg-a'})),
                                   (lambda: client.download_media('/api/media/files/org-a/products/id.png'), response(200))]:
            client._cached_login_token = 'old-jwt'
            with patch.object(client.requests, 'get', side_effect=[response(401), success]) as get, \
                    patch.object(client.requests, 'post', return_value=response(200, {'accessToken': 'new-jwt'})) as post:
                operation();post.assert_called_once();self.assertEqual(get.call_count, 2)
                for call in get.call_args_list: self.assertNotIn('X-AI-Worker-Secret', call.kwargs['headers'])

    def test_second_401_stops_without_a_second_login(self):
        with patch.object(client.requests, 'get', return_value=response(401)) as get, \
                patch.object(client.requests, 'post', return_value=response(200, {'accessToken': 'new-jwt'})) as post:
            with self.assertRaises(requests.HTTPError): client.fetch_products()
            post.assert_called_once();self.assertEqual(get.call_count, 2)

    def test_login_401_is_not_retried_and_original_request_is_not_replayed(self):
        with patch.object(client.requests, 'get', return_value=response(401)) as get, \
                patch.object(client.requests, 'post', return_value=response(401)) as post:
            with self.assertRaises(requests.HTTPError): client.fetch_products()
            post.assert_called_once();get.assert_called_once();self.assertIsNone(client._cached_login_token)

    def test_static_token_never_falls_back_to_configured_credentials(self):
        with patch.object(client.config, 'BACKEND_JWT_TOKEN', 'static-jwt'), \
                patch.object(client.requests, 'get', return_value=response(401)) as get, patch.object(client.requests, 'post') as post:
            with self.assertRaises(requests.HTTPError): client.fetch_products()
            get.assert_called_once();post.assert_not_called()
            self.assertEqual(get.call_args.kwargs['headers']['Authorization'], 'Bearer static-jwt')

    def test_non401_errors_do_not_login_or_retry(self):
        for status in [302, 400, 403, 404, 500]:
            with self.subTest(status=status), patch.object(client.requests, 'get', return_value=response(status)) as get, \
                    patch.object(client.requests, 'post') as post:
                with self.assertRaises(requests.HTTPError): client.fetch_products()
                get.assert_called_once();post.assert_not_called()

    def test_callback_secret_failure_with_valid_jwt_does_not_reauthenticate(self):
        with patch.object(client.requests, 'post', return_value=response(401)) as post, \
                patch.object(client.requests, 'get', return_value=response(200, {'orgId': 'org-a'})) as get:
            with self.assertRaises(requests.HTTPError): client.report_result('session-a', 'FAILED')
            post.assert_called_once();get.assert_called_once()
            self.assertTrue(get.call_args.args[0].endswith('/api/auth/me'))
            self.assertEqual(get.call_args.kwargs['headers'], {'Authorization': 'Bearer old-jwt'})

    def test_callback_expired_jwt_reauthenticates_and_replays_unchanged_payload_once(self):
        with patch.object(client.requests, 'post', side_effect=[response(401), response(200, {'accessToken': 'new-jwt'}), response(200)]) as post, \
                patch.object(client.requests, 'get', return_value=response(401)) as get:
            client.report_result('session-a', 'FAILED', error_msg='fixture failure')
            self.assertEqual(post.call_count, 3)
            original, login, replay = post.call_args_list
            self.assertEqual(original.kwargs['json'], replay.kwargs['json'])
            self.assertTrue(login.args[0].endswith('/api/auth/login'));self.assertNotIn('headers', login.kwargs)
            self.assertEqual(replay.kwargs['headers']['Authorization'], 'Bearer new-jwt')
            self.assertEqual(original.kwargs['headers']['X-AI-Worker-Secret'], replay.kwargs['headers']['X-AI-Worker-Secret'])
            get.assert_called_once()

    def test_callback_probe_failure_does_not_login_or_replay(self):
        with patch.object(client.requests, 'post', return_value=response(401)) as post, \
                patch.object(client.requests, 'get', return_value=response(503)):
            with self.assertRaises(requests.HTTPError): client.report_result('session-a', 'FAILED')
            post.assert_called_once()

    def test_concurrent_401s_share_one_successful_or_failed_login(self):
        for login_status in [200, 401]:
            with self.subTest(login_status=login_status):
                client._cached_login_token = 'old-jwt';client._login_generation = 0
                barrier = Barrier(4)
                def get(url, **kwargs):
                    if kwargs['headers']['Authorization'] == 'Bearer old-jwt':
                        barrier.wait(timeout=5);return response(401)
                    return response(200, [])
                def run():
                    try: return client.fetch_products()
                    except (requests.HTTPError, RuntimeError): return 'denied'
                with patch.object(client.requests, 'get', side_effect=get), \
                        patch.object(client.requests, 'post', return_value=response(login_status, {'accessToken': 'new-jwt'})) as post, \
                        ThreadPoolExecutor(max_workers=4) as pool:
                    results = list(pool.map(lambda _: run(), range(4)))
                post.assert_called_once()
                self.assertEqual(results, [([] if login_status == 200 else 'denied')] * 4)

    def test_login_errors_and_http_failures_do_not_expose_sensitive_objects(self):
        for failure in [requests.ConnectionError('fixture-password old-jwt fixture-only-worker-secret-32bytes'),
                        response(401, {'password': 'fixture-password', 'token': 'old-jwt'})]:
            client._cached_login_token = None
            with patch.object(client.requests, 'post', side_effect=failure if isinstance(failure, Exception) else None,
                              return_value=failure):
                try: client.resolve_access_token()
                except requests.RequestException as error:
                    text = ''.join(traceback.format_exception(error))
                    for secret in ['fixture-password', 'old-jwt', 'fixture-only-worker-secret-32bytes']:
                        self.assertNotIn(secret, text)
                    self.assertIsNone(error.request)
                    if error.response is not None:
                        self.assertIsNone(error.response.request);self.assertEqual(error.response.content, None)
                else: self.fail('Expected sanitized authentication failure')

    def test_login_rejects_redirect_missing_token_and_invalid_json(self):
        invalid = response(200);invalid._content = b'not-json'
        for result in [response(302), response(200, {}), response(200, {'accessToken': 123}), invalid]:
            client._cached_login_token = None
            with patch.object(client.requests, 'post', return_value=result) as post:
                with self.assertRaises((requests.HTTPError, RuntimeError)): client.resolve_access_token()
                post.assert_called_once()


if __name__ == '__main__': unittest.main()
