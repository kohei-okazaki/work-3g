import logging
from datetime import UTC

from django.conf import settings
from django.utils import timezone
from django.utils.timezone import localtime
from rest_framework import status
from rest_framework.exceptions import APIException, ParseError
from rest_framework.response import Response
from rest_framework.views import APIView

from .authentication import BatchRateThrottle, CanSyncHealthInfo
from .serializers import HealthInfoParser, HealthInfoPayloadSerializer
from .util.dynamo_util import put_dynamo_db

logger = logging.getLogger(__name__)


class HealthInfoAPIView(APIView):
    """
    Health information registration API.
    Stores health information in DynamoDB.
    """

    permission_classes = [CanSyncHealthInfo]
    parser_classes = [HealthInfoParser]
    throttle_classes = [BatchRateThrottle]

    def handle_exception(self, exc):
        if isinstance(exc, APIException):
            return super().handle_exception(exc)
        logger.error("Health sync aborted type=%s", type(exc).__name__)
        return Response(
            {"result": 1, "error_message": "internal_error"},
            status=status.HTTP_500_INTERNAL_SERVER_ERROR,
        )

    def post(self, request):
        if request.META.get("QUERY_STRING"):
            raise ParseError()
        serializer = HealthInfoPayloadSerializer(data=request.data)
        if not serializer.is_valid():
            body = {"result": 1, "error_message": serializer.errors}
            return Response(body, status=status.HTTP_400_BAD_REQUEST)

        seq_user_id = serializer.validated_data["seq_user_id"]
        health_infos = serializer.validated_data["health_infos"]

        errors: list = []

        for index, hi in enumerate(health_infos):
            try:
                created_at_utc = hi["created_at"].astimezone(UTC)
                created_at_epoch = int(created_at_utc.timestamp())

                item = {
                    "seq_health_info_id": hi["seq_health_info_id"],
                    "created_at_epoch": created_at_epoch,
                    "seq_user_id": seq_user_id,
                    "height": hi["height"],
                    "weight": hi["weight"],
                    "bmi": hi["bmi"],
                    "standard_weight": hi["standard_weight"],
                    "created_at": created_at_utc.isoformat(),
                }
                for field in ("body_fat_percentage", "muscle_mass", "waist_circumference"):
                    if hi.get(field) is not None:
                        item[field] = hi[field]
                put_dynamo_db(
                    table_name=settings.HEALTH_INFO_DYNAMODB_TABLE_NAME,
                    item=item,
                )

            except Exception as exc:
                logger.error("Health sync failed index=%d type=%s", index, type(exc).__name__)
                errors.append({"index": index, "error": "storage_failed"})

        if errors:
            body = {
                "result": 1,
                "error_message": errors,
            }
            return Response(body, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

        logger.info("Health sync complete count=%d", len(health_infos))
        return Response(
            {
                "result": 0,
                "synced_at": localtime(timezone.now()).strftime("%Y/%m/%d %H:%M:%S"),
            },
            status=status.HTTP_200_OK,
        )
