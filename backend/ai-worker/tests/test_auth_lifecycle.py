import unittest
from unittest.mock import MagicMock, patch

import requests
from pydantic import SecretStr

import backend_client as client


class WorkerIdentityTest(unittest.TestCase):
    def setUp(self):
        self.secret = patch.object(
            client.config, "AI_CALLBACK_SECRET", SecretStr("fixture-only-worker-key-for-unit-tests")
        )
        self.secret.start()

    def tearDown(self):
        self.secret.stop()

    def test_worker_request_is_service_authenticated_and_job_scoped(self):
        response = MagicMock(status_code=200)
        with patch.object(client.requests, "get", return_value=response) as get:
            client._worker_request("get", "http://backend/api/ai/test", "org-a", timeout=10)
        headers = get.call_args.kwargs["headers"]
        self.assertEqual("org-a", headers["X-Organization-Id"])
        self.assertEqual("fixture-only-worker-key-for-unit-tests", headers["X-AI-Worker-Secret"])
        self.assertNotIn("Authorization", headers)
        self.assertFalse(get.call_args.kwargs["allow_redirects"])

    def test_401_is_not_retried_or_followed_by_login(self):
        response = MagicMock(status_code=401)
        response.raise_for_status.side_effect = requests.HTTPError("unauthorized")
        with patch.object(client.requests, "post", return_value=response) as post:
            with self.assertRaises(requests.HTTPError):
                client.report_result("session", "FAILED", "org-a")
        post.assert_called_once()

    def test_missing_secret_fails_before_network(self):
        with (
            patch.object(client.config, "AI_CALLBACK_SECRET", SecretStr("")),
            patch.object(client.requests, "post") as post,
        ):
            with self.assertRaisesRegex(RuntimeError, "AI_CALLBACK_SECRET"):
                client.report_result("session", "FAILED", "org-a")
        post.assert_not_called()


if __name__ == "__main__":
    unittest.main()
