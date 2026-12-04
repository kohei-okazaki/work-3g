import json
import os
from datetime import UTC, datetime
from decimal import Decimal
from unittest.mock import Mock, patch

from django.core.exceptions import ImproperlyConfigured
from django.test import SimpleTestCase, override_settings
from django.urls import resolve, reverse
from django.utils import timezone
from rest_framework import status
from rest_framework.test import APIRequestFactory

from api.serializers import HealthInfoPayloadSerializer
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


@override_settings(TIME_ZONE="Asia/Tokyo", USE_TZ=True)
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

    @patch("api.views.put_dynamo_db", side_effect=RuntimeError("DynamoDB is unavailable"))
    def test_post_returns_bad_request_when_dynamodb_write_fails(self, mock_put_dynamo_db):
        response = self._post(self._payload())

        self.assertEqual(status.HTTP_400_BAD_REQUEST, response.status_code)
        self.assertEqual(1, response.data["result"])
        self.assertEqual(
            [{"index": 0, "error": "unexpected", "detail": "DynamoDB is unavailable"}],
            response.data["error_message"],
        )
        mock_put_dynamo_db.assert_called_once()

    def _post(self, payload):
        request = self.factory.post(reverse("healthinfo"), data=payload, format="json")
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
