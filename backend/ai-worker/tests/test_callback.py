import os
import unittest
from unittest.mock import patch

import requests
from pydantic import SecretStr

import backend_client


class CallbackTest(unittest.TestCase):
    def setUp(self):
        secret = patch.object(
            backend_client.config,
            "AI_CALLBACK_SECRET",
            SecretStr("fixture-only-worker-key-for-unit-tests"),
        )
        secret.start()
        self.addCleanup(secret.stop)

    def test_success_uses_service_identity_and_org(self):
        with patch.object(backend_client.requests, "post") as post:
            post.return_value.status_code = 200
            backend_client.report_result("s", "FAILED", "org-a", error_msg="decode failed")
        headers = post.call_args.kwargs["headers"]
        self.assertEqual("org-a", headers["X-Organization-Id"])
        self.assertEqual("fixture-only-worker-key-for-unit-tests", headers["X-AI-Worker-Secret"])
        self.assertNotIn("Authorization", headers)
        self.assertFalse(post.call_args.kwargs["allow_redirects"])
        self.assertEqual("decode failed", post.call_args.kwargs["json"]["failureReason"])

    def test_terminal_callbacks_describe_current_pipeline(self):
        for status in ["COMPLETED", "FAILED"]:
            with self.subTest(status=status), patch.object(backend_client.requests, "post") as post:
                post.return_value.status_code = 200
                backend_client.report_result(
                    "s", status, "org-a", payload={"processingTimeMs": 123}
                )
                data = post.call_args.kwargs["json"]
                self.assertEqual(status, data["status"])
                self.assertEqual(123, data["processingTimeMs"])
                self.assertEqual(
                    f"{backend_client.config.DETECTOR_MODEL_VERSION}-"
                    f"{backend_client.config.DETECTOR_IMAGE_SIZE}-"
                    f"{backend_client.config.RECOGNIZER_MODEL_NAME}-"
                    f"{backend_client.config.RECOGNIZER_MODEL_VERSION}-"
                    "Cosine-planogram-audit-v4",
                    data["aiModelVersion"],
                )

    def test_http_and_network_failures_propagate(self):
        for status in [400, 401, 403, 500]:
            response = requests.Response()
            response.status_code = status
            with (
                self.subTest(status=status),
                patch.object(backend_client.requests, "post", return_value=response),
            ):
                with self.assertRaises(requests.HTTPError):
                    backend_client.report_result("s", "FAILED", "org-a")
        with patch.object(
            backend_client.requests, "post", side_effect=requests.ConnectionError("offline")
        ):
            with self.assertRaises(requests.ConnectionError):
                backend_client.report_result("s", "FAILED", "org-a")

    def test_bad_secret_fails_before_network(self):
        for value in ["", "short", " " * 40]:
            with (
                self.subTest(value=value),
                patch.object(backend_client.config, "AI_CALLBACK_SECRET", SecretStr(value)),
                patch.object(backend_client.requests, "post") as post,
            ):
                with self.assertRaisesRegex(RuntimeError, "AI_CALLBACK_SECRET"):
                    backend_client.report_result("s", "FAILED", "org-a")
                post.assert_not_called()

    def test_secret_loads_from_environment_and_is_redacted(self):
        from core.config import AppConfig

        with patch.dict(
            os.environ, {"AI_CALLBACK_SECRET": "fixture-only-worker-key-from-environment"}
        ):
            settings = AppConfig(_env_file=None)
        self.assertEqual(
            "fixture-only-worker-key-from-environment",
            settings.AI_CALLBACK_SECRET.get_secret_value(),
        )
        self.assertNotIn("fixture-only-worker-key-from-environment", repr(settings))


if __name__ == "__main__":
    unittest.main()
