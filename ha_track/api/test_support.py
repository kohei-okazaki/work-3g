import hmac
import json
import secrets
import time

from django.urls import reverse

TEST_KEY = secrets.token_hex(32)


def signed_post(client, payload, *, timestamp=None, key=TEST_KEY, content_type="application/json"):
    body = payload if isinstance(payload, bytes) else json.dumps(payload).encode()
    path = reverse("healthinfo")
    timestamp = str(int(time.time()) if timestamp is None else timestamp)
    message = f"POST\n{path}\n{timestamp}\n".encode() + body
    signature = hmac.digest(key.encode(), message, "sha256").hex()
    return client.post(
        path,
        body,
        content_type=content_type,
        HTTP_X_TRACK_TIMESTAMP=timestamp,
        HTTP_AUTHORIZATION=f"Track-HMAC {signature}",
    )
