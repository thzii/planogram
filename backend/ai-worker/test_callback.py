"""HTTP client unit tests; no live callbacks or infrastructure."""
import unittest
from unittest.mock import patch
import requests
from pydantic import SecretStr
import backend_client


class CallbackTest(unittest.TestCase):
    def setUp(self):
        secret = patch.object(backend_client.config, 'AI_CALLBACK_SECRET', SecretStr('fixture-only-worker-key-for-unit-tests'))
        secret.start()
        self.addCleanup(secret.stop)

    def test_catalog_uses_existing_authenticated_endpoint(self):
        with patch.object(backend_client, 'auth_headers', return_value={'Authorization': 'Bearer unit-test'}), patch.object(backend_client.requests, 'get') as get:
            get.return_value.json.return_value = [{'productId': 'a', 'isActive': True}, {'productId': 'b', 'isActive': False}]
            products = backend_client.fetch_products()
            self.assertEqual([p['productId'] for p in products], ['a'])
            self.assertTrue(get.call_args.args[0].endswith('/api/products'))
            get.return_value.raise_for_status.assert_called_once()

    def test_success_verifies_http_status_and_sends_context(self):
        with patch.object(backend_client, 'auth_headers', return_value={'Authorization': 'Bearer unit-test'}), patch.object(backend_client.requests, 'post') as post:
            post.return_value.status_code = 200
            backend_client.report_result('s', 'FAILED', error_msg='Image decode failed')
            post.return_value.raise_for_status.assert_called_once()
            self.assertEqual(post.call_args.kwargs['json']['failureReason'], 'Image decode failed')
            self.assertEqual(post.call_args.kwargs['headers']['Authorization'], 'Bearer unit-test')
            self.assertEqual(post.call_args.kwargs['headers']['X-AI-Worker-Secret'], 'fixture-only-worker-key-for-unit-tests')
            self.assertFalse(post.call_args.kwargs['allow_redirects'])

    def test_terminal_callbacks_describe_the_current_pipeline(self):
        for status in ['COMPLETED', 'FAILED']:
            with self.subTest(status=status), patch.object(backend_client, 'auth_headers', return_value={}), patch.object(backend_client.requests, 'post') as post:
                post.return_value.status_code = 200
                backend_client.report_result('s', status, payload={'processingTimeMs': 123})
                data = post.call_args.kwargs['json']
                self.assertEqual(data['aiModelVersion'], 'YOLO11n-SKU110K-640-DINOv2-Cosine-block-compliance-v2')
                self.assertEqual(data['status'], status)
                self.assertEqual(data['processingTimeMs'], 123)

    def test_http_failure_propagates(self):
        for status in [400, 401, 403, 500]:
            with self.subTest(status=status), \
                    patch.object(backend_client.config, 'BACKEND_USERNAME', ''), \
                    patch.object(backend_client.config, 'BACKEND_PASSWORD', ''), \
                    patch.object(backend_client, 'auth_headers', return_value={}), \
                    patch.object(backend_client.requests, 'post') as post:
                response = requests.Response()
                response.status_code = status
                post.return_value = response
                with self.assertRaises(requests.HTTPError) as error:
                    backend_client.report_result('s', 'COMPLETED')
                self.assertEqual(error.exception.response.status_code, status)

    def test_network_failure_propagates(self):
        with patch.object(backend_client, 'auth_headers', return_value={}), patch.object(backend_client.requests, 'post', side_effect=requests.ConnectionError('offline')):
            with self.assertRaises(requests.ConnectionError):
                backend_client.report_result('s', 'COMPLETED')

    def test_authentication_configuration_failure_does_not_send(self):
        with patch.object(backend_client, 'auth_headers', side_effect=RuntimeError('No credentials')), patch.object(backend_client.requests, 'post') as post:
            with self.assertRaises(RuntimeError):
                backend_client.report_result('s', 'COMPLETED')
            post.assert_not_called()

    def test_missing_or_short_secret_never_sends_or_logs_in(self):
        for value in ['', 'short', ' ' * 40]:
            with self.subTest(value=value), patch.object(backend_client.config, 'AI_CALLBACK_SECRET', SecretStr(value)), patch.object(backend_client.requests, 'post') as post, patch.object(backend_client, 'auth_headers') as auth:
                with self.assertRaisesRegex(RuntimeError, 'AI_CALLBACK_SECRET'):
                    backend_client.report_result('s', 'FAILED')
                post.assert_not_called()
                auth.assert_not_called()

    def test_callback_secret_is_not_sent_to_catalog(self):
        with patch.object(backend_client, 'auth_headers', return_value={'Authorization': 'Bearer unit-test'}), patch.object(backend_client.requests, 'get') as get:
            get.return_value.json.return_value = []
            backend_client.fetch_products()
            self.assertNotIn('X-AI-Worker-Secret', get.call_args.kwargs['headers'])

    def test_redirect_is_rejected_without_forwarding_credentials(self):
        with patch.object(backend_client, 'auth_headers', return_value={}), patch.object(backend_client.requests, 'post') as post:
            response = requests.Response()
            response.status_code = 302
            post.return_value = response
            with self.assertRaises(requests.HTTPError):
                backend_client.report_result('s', 'FAILED')
            self.assertFalse(post.call_args.kwargs['allow_redirects'])
            post.assert_called_once()

    def test_secret_loads_from_environment_and_is_redacted(self):
        import os
        from core.config import AppConfig
        with patch.dict(os.environ, {'AI_CALLBACK_SECRET': 'fixture-only-worker-key-from-environment'}):
            settings = AppConfig(_env_file=None)
            self.assertEqual(settings.AI_CALLBACK_SECRET.get_secret_value(), 'fixture-only-worker-key-from-environment')
            self.assertNotIn('fixture-only-worker-key-from-environment', repr(settings))


if __name__ == '__main__':
    unittest.main()
