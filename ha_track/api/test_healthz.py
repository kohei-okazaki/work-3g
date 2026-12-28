from unittest.mock import patch

from django.test import SimpleTestCase, override_settings


@override_settings(ALLOWED_HOSTS=["track.example.test"])
class HealthCheckTest(SimpleTestCase):
    target = "192.0.2.10:8086"

    @patch("api.views.put_dynamo_db")
    def test_get_returns_fixed_text_without_storage_access(self, put):
        for host in (self.target, "track.example.test"):
            with self.subTest(host=host):
                response = self.client.get("/healthz", HTTP_HOST=host)

                self.assertEqual(response.status_code, 200)
                self.assertEqual(response["Content-Type"], "text/plain; charset=utf-8")
                self.assertEqual(response.content, b"ok")
        put.assert_not_called()

    def test_only_get_is_allowed(self):
        for method in ("POST", "HEAD", "PUT", "DELETE", "OPTIONS"):
            with self.subTest(method=method):
                response = self.client.generic(method, "/healthz", HTTP_HOST=self.target)

                self.assertEqual(response.status_code, 405)
                self.assertEqual(response["Allow"], "GET")

    def test_host_check_still_applies_to_other_paths(self):
        for method, path in (
            ("GET", "/healthz/"),
            ("GET", "/healthz-extra"),
            ("POST", "/api/healthinfo/"),
        ):
            with self.subTest(path=path), self.assertLogs("django.security.DisallowedHost"):
                response = self.client.generic(method, path, HTTP_HOST=self.target)

                self.assertEqual(response.status_code, 400)

    def test_allowed_host_still_requires_batch_signature(self):
        response = self.client.post(
            "/api/healthinfo/",
            data={},
            content_type="application/json",
            HTTP_HOST="track.example.test",
        )

        self.assertEqual(response.status_code, 401)
