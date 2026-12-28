import os
from decimal import Decimal
from unittest.mock import patch
from uuid import uuid4

import boto3
from botocore.config import Config
from django.test import override_settings
from django.urls import reverse
from rest_framework import status
from rest_framework.test import APISimpleTestCase

from api.test_support import TEST_KEY, signed_post


@override_settings(TIME_ZONE="Asia/Tokyo", USE_TZ=True, TRACK_SIGNING_KEY=TEST_KEY)
class HealthInfoDynamoDBIntegrationTest(APISimpleTestCase):
    """Exercise the health-info route against a DynamoDB Local table."""

    @classmethod
    def setUpClass(cls):
        super().setUpClass()
        port = int(os.environ["HA_TRACK_DYNAMODB_LOCAL_PORT"])
        if not 1 <= port <= 65535:
            raise ValueError("HA_TRACK_DYNAMODB_LOCAL_PORT must be a TCP port")

        local_credential = "integrationtest"
        cls.resource = boto3.resource(
            "dynamodb",
            endpoint_url=f"http://127.0.0.1:{port}",
            region_name="ap-northeast-1",
            aws_access_key_id=local_credential,
            aws_secret_access_key=local_credential,
            config=Config(connect_timeout=2, read_timeout=5, proxies={}),
        )
        cls.table = cls.resource.create_table(
            TableName=f"ha-track-integration-{uuid4().hex}",
            KeySchema=[
                {"AttributeName": "seq_user_id", "KeyType": "HASH"},
                {"AttributeName": "created_at_epoch", "KeyType": "RANGE"},
            ],
            AttributeDefinitions=[
                {"AttributeName": "seq_user_id", "AttributeType": "N"},
                {"AttributeName": "created_at_epoch", "AttributeType": "N"},
            ],
            BillingMode="PAY_PER_REQUEST",
        )
        cls.addClassCleanup(cls.table.delete)
        cls.table.wait_until_exists()
        cls.enterClassContext(override_settings(HEALTH_INFO_DYNAMODB_TABLE_NAME=cls.table.name))
        cls.enterClassContext(
            patch("api.util.dynamo_util.get_dynamodb_resource", return_value=cls.resource)
        )

    def test_saves_decimals_and_utc_time_under_the_production_key(self):
        payload = self._payload(100)
        payload["health_infos"][0].update(
            body_fat_percentage=20.125, muscle_mass=31, waist_circumference=80
        )
        response = signed_post(self.client, payload)

        self.assertEqual(status.HTTP_200_OK, response.status_code, response.content)
        self.assertEqual(0, response.json()["result"])
        self.assertEqual(
            {
                "seq_user_id": Decimal("100"),
                "seq_health_info_id": Decimal("200"),
                "created_at_epoch": Decimal("1733024096"),
                "created_at": "2024-12-01T03:34:56+00:00",
                "height": Decimal("170.5"),
                "weight": Decimal("70.2"),
                "body_fat_percentage": Decimal("20.125"),
                "muscle_mass": Decimal("31"),
                "waist_circumference": Decimal("80"),
                "bmi": Decimal("24.2"),
                "standard_weight": Decimal("63.6"),
            },
            self._read_item(100),
        )

    def test_replaces_item_when_the_same_key_is_submitted_again(self):
        payload = self._payload(101)
        first = signed_post(self.client, payload)
        self.assertEqual(status.HTTP_200_OK, first.status_code, first.content)

        payload["health_infos"][0]["seq_health_info_id"] = 201
        payload["health_infos"][0]["weight"] = 68.25
        second = signed_post(self.client, payload)

        self.assertEqual(status.HTTP_200_OK, second.status_code, second.content)
        item = self._read_item(101)
        self.assertEqual(Decimal("201"), item["seq_health_info_id"])
        self.assertEqual(Decimal("68.25"), item["weight"])

    def test_rejects_a_mixed_list_before_writing_its_valid_element(self):
        payload = self._payload(102)
        payload["health_infos"].append({**payload["health_infos"][0], "created_at": "invalid"})

        response = signed_post(self.client, payload)

        self.assertEqual(status.HTTP_400_BAD_REQUEST, response.status_code)
        self.assertEqual(1, response.json()["result"])
        errors = response.json()["error_message"]["health_infos"]
        self.assertEqual({"1"}, set(errors))
        self.assertIn("created_at", errors["1"])
        self.assertIsNone(self._read_item(102))

    def test_unsigned_request_cannot_replace_an_item(self):
        payload = self._payload(103)
        self.assertEqual(200, signed_post(self.client, payload).status_code)
        payload["health_infos"][0]["weight"] = 75
        response = self.client.post(reverse("healthinfo"), payload, format="json")
        self.assertEqual(401, response.status_code)
        self.assertEqual(Decimal("70.2"), self._read_item(103)["weight"])

    def _read_item(self, seq_user_id):
        return self.table.get_item(
            Key={"seq_user_id": seq_user_id, "created_at_epoch": 1733024096},
            ConsistentRead=True,
        ).get("Item")

    def _payload(self, seq_user_id):
        return {
            "seq_user_id": seq_user_id,
            "health_infos": [
                {
                    "seq_health_info_id": 200,
                    "height": 170.5,
                    "weight": 70.2,
                    "bmi": 24.2,
                    "standard_weight": 63.6,
                    "created_at": "2024/12/01 12:34:56",
                }
            ],
        }
