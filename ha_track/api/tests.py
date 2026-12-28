import json
import os
import time
from datetime import UTC, datetime
from decimal import Decimal
from unittest.mock import Mock, patch

from django.core.exceptions import ImproperlyConfigured
from django.test import SimpleTestCase, override_settings
from django.urls import resolve, reverse
from django.utils import timezone
from rest_framework import status
from rest_framework.test import APIRequestFactory, force_authenticate

from api.serializers import HealthInfoPayloadSerializer
from api.test_support import TEST_KEY, signed_post
from api.util.dynamo_util import get_dynamodb_resource, put_dynamo_db
from api.views import HealthInfoAPIView
from ha_track import settings


@override_settings(TIME_ZONE="Asia/Tokyo", USE_TZ=True)
class HealthInfoPayloadSerializerTest(SimpleTestCase):
    def test_valid_payload_converts_created_at_to_aware_datetime(self):
        serializer = HealthInfoPayloadSerializer(data=self._payload())

        self.assertTrue(serializer.is_valid(), serializer.errors)

        created_at = serializer.validated_data["health_infos"][0]["created_at"]
        self.assertTrue(timezone.is_aware(created_at))
        self.assertEqual(
            datetime(2024, 12, 1, 12, 34, 56),
            created_at.replace(tzinfo=None),
        )
        self.assertEqual("Asia/Tokyo", created_at.tzinfo.key)

    def test_invalid_created_at_format_is_rejected(self):
        payload = self._payload(created_at="2024-12-01 12:34:56")
        serializer = HealthInfoPayloadSerializer(data=payload)

        self.assertFalse(serializer.is_valid())
        self.assertIn("created_at", serializer.errors["health_infos"][0])

    def test_missing_required_payload_field_is_rejected(self):
        payload = self._payload()
        payload.pop("seq_user_id")
        serializer = HealthInfoPayloadSerializer(data=payload)

        self.assertFalse(serializer.is_valid())
        self.assertIn("seq_user_id", serializer.errors)

    def test_created_at_accepts_leap_day_and_rejects_invalid_or_empty_values(self):
        serializer = HealthInfoPayloadSerializer(
            data=self._payload(created_at="2024/02/29 00:00:00")
        )
        self.assertTrue(serializer.is_valid(), serializer.errors)
        self.assertEqual(
            datetime(2024, 2, 28, 15, tzinfo=UTC),
            serializer.validated_data["health_infos"][0]["created_at"].astimezone(UTC),
        )

        for value, code in (
            ("2025/02/29 00:00:00", "invalid"),
            ("2024/02/29 24:00:00", "invalid"),
            ("2024/02/29 00:00:00+09:00", "invalid"),
            ("", "blank"),
            ("   ", "blank"),
            (None, "null"),
        ):
            with self.subTest(value=value):
                serializer = HealthInfoPayloadSerializer(data=self._payload(created_at=value))
                self.assertFalse(serializer.is_valid())
                self.assertEqual(code, serializer.errors["health_infos"][0]["created_at"][0].code)

    def _payload(self, created_at="2024/12/01 12:34:56"):
        return {
            "seq_user_id": 100,
            "health_infos": [
                {
                    "seq_health_info_id": 200,
                    "height": 170.5,
                    "weight": 70.2,
                    "bmi": 24.2,
                    "standard_weight": 63.6,
                    "created_at": created_at,
                }
            ],
        }


@override_settings(TIME_ZONE="Asia/Tokyo", USE_TZ=True, TRACK_SIGNING_KEY=TEST_KEY)
class HealthInfoAPIViewTest(SimpleTestCase):
    def setUp(self):
        self.factory = APIRequestFactory()
        self.view = HealthInfoAPIView.as_view()

    def test_url_resolves_to_health_info_view(self):
        resolver_match = resolve(reverse("healthinfo"))

        self.assertIs(resolver_match.func.view_class, HealthInfoAPIView)

    @patch("api.views.timezone.now")
    @patch("api.views.put_dynamo_db")
    def test_post_registers_health_info_to_dynamodb(self, mock_put_dynamo_db, mock_now):
        mock_now.return_value = datetime(2025, 1, 2, 3, 4, 5, tzinfo=UTC)

        response = self._post(self._payload())

        self.assertEqual(status.HTTP_200_OK, response.status_code)
        self.assertEqual(0, response.data["result"])
        self.assertEqual("2025/01/02 12:04:05", response.data["synced_at"])

        mock_put_dynamo_db.assert_called_once()
        call_kwargs = mock_put_dynamo_db.call_args.kwargs
        self.assertEqual("health_info_local", call_kwargs["table_name"])

        item = call_kwargs["item"]
        self.assertEqual(200, item["seq_health_info_id"])
        self.assertEqual(1733024096, item["created_at_epoch"])
        self.assertEqual(100, item["seq_user_id"])
        self.assertEqual(Decimal("170.5"), item["height"])
        self.assertEqual(Decimal("70.2"), item["weight"])
        self.assertEqual(Decimal("24.2"), item["bmi"])
        self.assertEqual(Decimal("63.6"), item["standard_weight"])
        self.assertEqual("2024-12-01T03:34:56+00:00", item["created_at"])

    @patch("api.views.put_dynamo_db")
    def test_optional_measurements(self, put):
        payload = self._payload()
        row = payload["health_infos"][0]
        row.update(body_fat_percentage=19.125, muscle_mass=32, waist_circumference=None)
        self.assertEqual(200, self._post(payload).status_code)
        item = put.call_args.kwargs["item"]
        self.assertEqual(Decimal("19.125"), item["body_fat_percentage"])
        self.assertEqual(Decimal("32"), item["muscle_mass"])
        self.assertNotIn("waist_circumference", item)
        put.reset_mock()
        for key, value in (
            ("body_fat_percentage", 100),
            ("muscle_mass", 71),
            ("waist_circumference", 0),
            ("waist_circumference", 1.0001),
        ):
            with self.subTest(key=key, value=value):
                bad = self._payload()
                bad["health_infos"][0][key] = value
                self.assertEqual(400, self._post(bad).status_code)
        put.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_post_returns_bad_request_when_payload_is_invalid(self, mock_put_dynamo_db):
        response = self._post(self._payload(created_at="2024-12-01 12:34:56"))

        self.assertEqual(status.HTTP_400_BAD_REQUEST, response.status_code)
        self.assertEqual(1, response.data["result"])
        self.assertIn("created_at", response.data["error_message"]["health_infos"][0])
        mock_put_dynamo_db.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_post_rejects_missing_null_or_non_list_health_infos(self, mock_put_dynamo_db):
        for fields, key, code in (
            ({}, None, "required"),
            ({"health_infos": None}, None, "null"),
            ({"health_infos": {}}, "non_field_errors", "not_a_list"),
        ):
            with self.subTest(fields=fields):
                response = self._post({"seq_user_id": 100, **fields})

                self.assertEqual(status.HTTP_400_BAD_REQUEST, response.status_code)
                self.assertEqual(1, response.data["result"])
                errors = response.data["error_message"]["health_infos"]
                self.assertEqual(code, (errors if key is None else errors[key])[0].code)
                mock_put_dynamo_db.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_post_rejects_entire_list_when_second_item_is_invalid(self, mock_put_dynamo_db):
        payload = self._payload()
        invalid_item = {**payload["health_infos"][0], "seq_health_info_id": 201, "height": {}}
        del invalid_item["created_at"]
        payload["health_infos"].append(invalid_item)

        response = self._post(payload)

        self.assertEqual(status.HTTP_400_BAD_REQUEST, response.status_code)
        self.assertEqual(1, response.data["result"])
        errors = response.data["error_message"]["health_infos"]
        self.assertEqual([1], list(errors))
        self.assertEqual({"height", "created_at"}, set(errors[1]))
        self.assertEqual("invalid", errors[1]["height"][0].code)
        self.assertEqual("required", errors[1]["created_at"][0].code)
        response.render()
        wire_errors = json.loads(response.content)["error_message"]["health_infos"]
        self.assertEqual(["1"], list(wire_errors))
        mock_put_dynamo_db.assert_not_called()

    @patch("api.views.timezone.now", return_value=datetime(2025, 1, 2, 3, 4, 5, tzinfo=UTC))
    @patch("api.views.put_dynamo_db")
    def test_post_accepts_empty_health_infos_without_writing(self, mock_put_dynamo_db, _mock_now):
        response = self._post({"seq_user_id": 100, "health_infos": []})

        self.assertEqual(status.HTTP_200_OK, response.status_code)
        self.assertEqual({"result": 0, "synced_at": "2025/01/02 12:04:05"}, response.data)
        mock_put_dynamo_db.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_storage_failure_is_redacted_and_processing_continues(self, mock_put_dynamo_db):
        payload = self._payload()
        payload["health_infos"] *= 3
        mock_put_dynamo_db.side_effect = [None, RuntimeError("DynamoDB is unavailable"), None]
        with self.assertLogs("api", level="DEBUG") as logs:
            response = self._post(payload)

        self.assertEqual(status.HTTP_500_INTERNAL_SERVER_ERROR, response.status_code)
        self.assertEqual(1, response.data["result"])
        self.assertEqual(
            [{"index": 1, "error": "storage_failed"}],
            response.data["error_message"],
        )
        self.assertEqual(3, mock_put_dynamo_db.call_count)
        self.assertIn("RuntimeError", str(logs.output))
        for sensitive in (
            "DynamoDB is unavailable",
            "170.5",
            "seq_user_id",
            TEST_KEY,
            "Track-HMAC",
        ):
            self.assertNotIn(sensitive, str(logs.output))

    @patch("api.views.put_dynamo_db")
    @override_settings(ALLOWED_HOSTS=["ha-track.healthinfo-app-dev.local"])
    def test_cloud_map_host_and_batch_signature_are_both_required(self, put):
        self.assertEqual("/api/healthinfo/", reverse("healthinfo"))
        payload = self._payload()
        self.client.defaults["HTTP_HOST"] = "other.example.test"
        self.assertEqual(400, signed_post(self.client, payload).status_code)

        self.client.defaults["HTTP_HOST"] = "ha-track.healthinfo-app-dev.local"
        invalid = signed_post(self.client, payload, key=TEST_KEY[::-1])
        self.assertEqual(401, invalid.status_code)
        put.assert_not_called()

        response = signed_post(self.client, payload)
        self.assertEqual(200, response.status_code)
        self.assertEqual(0, response.data["result"])
        put.assert_called_once()

    @patch("api.views.put_dynamo_db")
    def test_missing_invalid_and_expired_signatures_never_write(self, put):
        path = reverse("healthinfo")
        payload = self._payload()
        unsigned = self.client.post(path, payload, content_type="application/json")
        self.assertEqual(401, unsigned.status_code)
        for options in (
            {"key": TEST_KEY[::-1]},
            {"timestamp": 0},
            {"timestamp": int(time.time()) + 90},
        ):
            self.assertEqual(401, signed_post(self.client, payload, **options).status_code)
        with override_settings(TRACK_SIGNING_KEY=""):
            self.assertEqual(401, signed_post(self.client, payload).status_code)
        put.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_authenticated_non_batch_user_cannot_sync(self, put):
        request = self.factory.post(reverse("healthinfo"), self._payload(), format="json")
        force_authenticate(request, user=Mock(is_authenticated=True))
        self.assertEqual(403, self.view(request).status_code)
        put.assert_not_called()

    @patch("api.views.put_dynamo_db")
    @patch("api.authentication.BatchRateThrottle.rate", "1/min", create=True)
    @patch("api.authentication.BatchRateThrottle.scope", "test_batch")
    def test_rate_limit_prevents_additional_writes(self, put):
        self.assertEqual(200, self._post(self._payload()).status_code)
        self.assertEqual(429, self._post(self._payload()).status_code)
        put.assert_called_once()

    @patch("api.views.put_dynamo_db")
    def test_success_log_only_reports_count(self, put):
        with self.assertLogs("api", level="DEBUG") as logs:
            self.assertEqual(200, self._post(self._payload()).status_code)
        self.assertEqual(["INFO:api.views:Health sync complete count=1"], logs.output)
        put.assert_called_once()

    @patch("api.views.put_dynamo_db")
    @patch("api.views.HealthInfoPayloadSerializer", side_effect=RuntimeError("private detail"))
    def test_unexpected_error_is_redacted(self, serializer, put):
        with self.assertLogs("api", level="ERROR") as logs:
            response = self._post(self._payload())
        self.assertEqual(500, response.status_code)
        self.assertEqual({"result": 1, "error_message": "internal_error"}, response.data)
        self.assertNotIn("private detail", str(logs.output))
        serializer.assert_called_once()
        put.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_signature_binds_user_and_records(self, put):
        for field in ("seq_user_id", "seq_health_info_id", "weight"):
            request = signed_post(self.factory, self._payload())
            original = request.body
            payload = self._payload()
            target = payload if field == "seq_user_id" else payload["health_infos"][0]
            target[field] += 1
            changed = json.dumps(payload).encode()
            self.assertNotEqual(original, changed)
            response = self.client.post(
                reverse("healthinfo"),
                changed,
                content_type="application/json",
                HTTP_X_TRACK_TIMESTAMP=request.headers["X-Track-Timestamp"],
                HTTP_AUTHORIZATION=request.headers["Authorization"],
            )
            self.assertEqual(401, response.status_code)
        put.assert_not_called()

    @patch("api.views.put_dynamo_db")
    def test_strict_payload_and_limits(self, put):
        payload = self._payload()
        payload["migrate_flg"] = True
        payload["health_infos"] *= 100
        self.assertEqual(200, self._post(payload).status_code)
        self.assertEqual(100, put.call_count)
        put.reset_mock()
        payload["health_infos"].append(payload["health_infos"][0])
        self.assertEqual(400, self._post(payload).status_code)
        body = json.dumps(self._payload()).encode().ljust(65536)
        self.assertEqual(413, signed_post(self.client, body + b" ").status_code)
        self.assertEqual(415, signed_post(self.client, body, content_type="text/plain").status_code)
        for invalid in (
            b"{",
            b"[]",
            b'{"seq_user_id":1,"seq_user_id":2,"health_infos":[]}',
            b'{"seq_user_id":NaN}',
            b'{"seq_user_id":1e999}',
            b"[" * 2000,
        ):
            self.assertEqual(400, signed_post(self.client, invalid).status_code)
        put.assert_not_called()
        self.assertEqual(200, signed_post(self.client, body).status_code)
        put.assert_called_once()

    @patch("api.views.put_dynamo_db")
    def test_rejects_out_of_range_and_wrong_json_types(self, put):
        for field in (
            "seq_user_id",
            "seq_health_info_id",
            "height",
            "weight",
            "bmi",
            "standard_weight",
        ):
            is_id = field.endswith("_id")
            invalid = [0, -1, True, "1", None, 2**63]
            invalid.extend([1.5] if is_id else [0.0001, 1000, 1.0001])
            for value in invalid:
                payload = self._payload()
                target = payload if field == "seq_user_id" else payload["health_infos"][0]
                target[field] = value
                with self.subTest(field=field, value=value):
                    self.assertEqual(400, self._post(payload).status_code)
        for extra in ({"unknown": 1}, {"migrate_flg": "true"}):
            self.assertEqual(400, self._post({**self._payload(), **extra}).status_code)
        payload = self._payload()
        payload["health_infos"][0]["seq_user_id"] = 101
        self.assertEqual(400, self._post(payload).status_code)
        put.assert_not_called()
        for number, identifier in ((0.001, 1), (999.999, 2**63 - 1)):
            payload = self._payload()
            payload["seq_user_id"] = identifier
            item = payload["health_infos"][0]
            item["seq_health_info_id"] = identifier
            for field in ("height", "weight", "bmi", "standard_weight"):
                item[field] = number
            self.assertEqual(200, self._post(payload).status_code)
        self.assertEqual(2, put.call_count)

    def _post(self, payload):
        request = signed_post(self.factory, payload)
        return self.view(request)

    def _payload(self, created_at="2024/12/01 12:34:56"):
        return {
            "seq_user_id": 100,
            "health_infos": [
                {
                    "seq_health_info_id": 200,
                    "height": 170.5,
                    "weight": 70.2,
                    "bmi": 24.2,
                    "standard_weight": 63.6,
                    "created_at": created_at,
                }
            ],
        }


class DynamoUtilTest(SimpleTestCase):
    @patch("api.util.dynamo_util.get_dynamodb_resource")
    def test_put_dynamo_db_puts_item_to_named_table(self, mock_get_dynamodb_resource):
        dynamodb = Mock()
        table = Mock()
        mock_get_dynamodb_resource.return_value = dynamodb
        dynamodb.Table.return_value = table
        item = {"seq_health_info_id": 200}

        put_dynamo_db("health_info", item)

        mock_get_dynamodb_resource.assert_called_once_with()
        dynamodb.Table.assert_called_once_with("health_info")
        table.put_item.assert_called_once_with(Item=item)

    @patch("api.util.dynamo_util.boto3.resource")
    def test_get_dynamodb_resource_uses_ap_northeast_1(self, mock_resource):
        with patch.dict(os.environ, {}, clear=True):
            get_dynamodb_resource()

        mock_resource.assert_called_once_with("dynamodb", region_name="ap-northeast-1")


class DynamoDBTableNameSettingsTest(SimpleTestCase):
    def test_local_environment_uses_fixed_table_name(self):
        with patch.object(settings, "APP_ENV", "local"):
            with patch.dict(
                os.environ,
                {"HEALTH_INFO_DYNAMODB_TABLE_NAME": "ignored_table"},
                clear=True,
            ):
                table_name = settings.get_health_info_dynamodb_table_name()

        self.assertEqual("health_info_local", table_name)

    def test_non_local_environment_uses_environment_variable(self):
        with patch.object(settings, "APP_ENV", "dev"):
            with patch.dict(
                os.environ,
                {"HEALTH_INFO_DYNAMODB_TABLE_NAME": "health_info_dev"},
                clear=True,
            ):
                table_name = settings.get_health_info_dynamodb_table_name()

        self.assertEqual("health_info_dev", table_name)

    def test_prd_environment_uses_prd_table_name(self):
        with patch.object(settings, "APP_ENV", "prd"):
            with patch.dict(
                os.environ,
                {"HEALTH_INFO_DYNAMODB_TABLE_NAME": "health_info_prd"},
                clear=True,
            ):
                table_name = settings.get_health_info_dynamodb_table_name()

        self.assertEqual("health_info_prd", table_name)

    def test_non_local_environment_requires_table_name(self):
        with patch.object(settings, "APP_ENV", "prd"):
            with patch.dict(os.environ, {}, clear=True):
                with self.assertRaises(ImproperlyConfigured):
                    settings.get_health_info_dynamodb_table_name()

    def test_non_local_environment_rejects_wrong_table_name(self):
        with patch.object(settings, "APP_ENV", "dev"):
            with patch.dict(
                os.environ,
                {"HEALTH_INFO_DYNAMODB_TABLE_NAME": "health_info_prd"},
                clear=True,
            ):
                with self.assertRaises(ImproperlyConfigured):
                    settings.get_health_info_dynamodb_table_name()

    def test_unsupported_environment_is_rejected(self):
        with patch.object(settings, "APP_ENV", "stg"):
            with patch.dict(
                os.environ,
                {"HEALTH_INFO_DYNAMODB_TABLE_NAME": "health_info_stg"},
                clear=True,
            ):
                with self.assertRaises(ImproperlyConfigured):
                    settings.get_health_info_dynamodb_table_name()
