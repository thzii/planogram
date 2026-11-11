import unittest
from unittest.mock import patch

import requests
from pydantic import SecretStr

import backend_client


class MediaTest(unittest.TestCase):
    def setUp(self):
        settings = patch.multiple(
            backend_client.config,
            AI_CALLBACK_SECRET=SecretStr("fixture-only-media-worker-key-for-unit-tests"),
            BACKEND_BASE_URL="http://localhost:8080",
        )
        settings.start()
        self.addCleanup(settings.stop)

    def test_managed_media_uses_job_scoped_worker_identity(self):
        with patch.object(backend_client.requests, "get") as get:
            get.return_value.status_code = 200
            get.return_value.content = b"image"
            self.assertEqual(
                b"image",
                backend_client.download_media("/api/media/files/org-a/products/image.png", "org-a"),
            )
        headers = get.call_args.kwargs["headers"]
        self.assertEqual("org-a", headers["X-Organization-Id"])
        self.assertNotIn("Authorization", headers)

    def test_foreign_org_host_or_credentials_are_rejected(self):
        urls = [
            "/api/media/files/org-b/products/image.png",
            "https://external.example/api/media/files/org-a/products/image.png",
            "/api/media/files/org-a/products/image.png?token=x",
            "http://user:pass@localhost:8080/api/media/files/org-a/products/image.png",
        ]
        for url in urls:
            with self.subTest(url=url), patch.object(backend_client.requests, "get") as get:
                with self.assertRaises(ValueError):
                    backend_client.download_media(url, "org-a")
                get.assert_not_called()

    def test_private_read_failure_and_redirect_are_rejected(self):
        for status in [302, 401, 403, 404]:
            response = requests.Response()
            response.status_code = status
            with (
                self.subTest(status=status),
                patch.object(backend_client.requests, "get", return_value=response),
            ):
                with self.assertRaises(requests.HTTPError):
                    backend_client.download_media(
                        "/api/media/files/org-a/products/image.png", "org-a"
                    )

    def test_external_reference_receives_no_backend_credentials(self):
        with patch.object(backend_client.urllib.request, "urlopen") as opened:
            opened.return_value.__enter__.return_value.read.return_value = b"legacy"
            self.assertEqual(
                b"legacy",
                backend_client.download_media("https://cdn.example/reference.png", "org-a"),
            )
        self.assertEqual("https://cdn.example/reference.png", opened.call_args.args[0])


if __name__ == "__main__":
    unittest.main()
