"""Managed media HTTP boundary tests; no models, services or real credentials."""
import unittest
from unittest.mock import patch
import requests
import backend_client


class MediaTest(unittest.TestCase):
    def test_original_and_reference_use_jwt_without_callback_secret(self):
        for folder in ['inspections', 'products']:
            with self.subTest(folder=folder), patch.object(backend_client, 'auth_headers', return_value={'Authorization': 'Bearer fixture'}), patch.object(backend_client.requests, 'get') as get:
                get.return_value.status_code = 200
                get.return_value.content = b'fixture-image-bytes'
                self.assertEqual(backend_client.download_media(f'/api/media/files/org-a/{folder}/fixture.png'), b'fixture-image-bytes')
                self.assertTrue(get.call_args.args[0].endswith(f'/api/media/files/org-a/{folder}/fixture.png'))
                self.assertEqual(get.call_args.kwargs['headers'], {'Authorization': 'Bearer fixture'})
                self.assertFalse(get.call_args.kwargs['allow_redirects'])

    def test_foreign_host_or_credential_url_is_rejected_without_http_request(self):
        for url in ['https://external.example/api/media/files/org-a/products/id.png',
                    '/api/media/files/org-a/products/id.png?token=fixture',
                    'http://fixture:credential@localhost:8080/api/media/files/org-a/products/id.png']:
            with self.subTest(url=url), patch.object(backend_client.requests, 'get') as get, patch.object(backend_client, 'auth_headers') as auth:
                with self.assertRaises(ValueError): backend_client.download_media(url)
                get.assert_not_called(); auth.assert_not_called()

    def test_private_read_failure_and_redirect_are_not_accepted(self):
        for status in [302, 401, 403, 404]:
            with self.subTest(status=status), \
                    patch.object(backend_client.config, 'BACKEND_USERNAME', ''), \
                    patch.object(backend_client.config, 'BACKEND_PASSWORD', ''), \
                    patch.object(backend_client, 'auth_headers', return_value={}), \
                    patch.object(backend_client.requests, 'get') as get:
                response = requests.Response(); response.status_code = status; get.return_value = response
                with self.assertRaises(requests.HTTPError): backend_client.download_media('/api/media/files/org-a/inspections/id.png')
                self.assertFalse(get.call_args.kwargs['allow_redirects'])

    def test_legacy_reference_never_receives_backend_credentials(self):
        with patch.object(backend_client.urllib.request, 'urlopen') as opened, patch.object(backend_client, 'auth_headers') as auth:
            opened.return_value.__enter__.return_value.read.return_value = b'legacy'
            self.assertEqual(backend_client.download_media('https://cdn.example/reference.png'), b'legacy')
            auth.assert_not_called()
            self.assertEqual(opened.call_args.args[0], 'https://cdn.example/reference.png')


if __name__ == '__main__': unittest.main()
