import hmac
import re
import time

from django.conf import settings
from django.core.exceptions import RequestDataTooBig
from rest_framework.authentication import BaseAuthentication
from rest_framework.exceptions import APIException, AuthenticationFailed, ParseError
from rest_framework.permissions import BasePermission
from rest_framework.throttling import UserRateThrottle


class PayloadTooLarge(APIException):
    status_code = 413
    default_detail = "Request body too large."


class BatchService:
    pk = "ha-batch"
    is_authenticated = True


class BatchAuthentication(BaseAuthentication):
    """Bind the Batch identity to the exact bytes containing the user and all records."""

    def authenticate_header(self, request):
        return "Track-HMAC"

    def authenticate(self, request):
        key = settings.TRACK_SIGNING_KEY
        timestamp = request.headers.get("X-Track-Timestamp", "")
        authorization = request.headers.get("Authorization", "")
        if (
            not key.strip()
            or len(key.encode()) < 32
            or not re.fullmatch(r"[0-9]{10}", timestamp)
            or abs(int(time.time()) - int(timestamp)) > 60
            or not re.fullmatch(r"Track-HMAC [0-9a-f]{64}", authorization)
        ):
            raise AuthenticationFailed()

        length = request.META.get("CONTENT_LENGTH") or ""
        if not re.fullmatch(r"[0-9]{1,10}", length):
            raise ParseError()
        if int(length) > settings.DATA_UPLOAD_MAX_MEMORY_SIZE:
            raise PayloadTooLarge()
        try:
            body = request.body
        except RequestDataTooBig as exc:
            raise PayloadTooLarge() from exc
        if len(body) != int(length):
            raise ParseError()

        prefix = f"{request.method}\n{request.path}\n{timestamp}\n".encode()
        signature = hmac.digest(key.encode(), prefix + body, "sha256").hex()
        if not hmac.compare_digest(authorization, f"Track-HMAC {signature}"):
            raise AuthenticationFailed()
        return BatchService(), None


class CanSyncHealthInfo(BasePermission):
    def has_permission(self, request, view):
        return isinstance(request.user, BatchService) and request.method == "POST"


class BatchRateThrottle(UserRateThrottle):
    scope = "batch"
