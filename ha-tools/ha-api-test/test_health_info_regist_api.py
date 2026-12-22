import os

import pytest
import requests

"""
健康情報登録APIの自動テスト
"""
BASE_URL = "http://localhost:8081"


def test_health_info_registration():
    """健康情報登録 API が HTTP 200 と解析可能な JSON を返すことを確認する。"""
    api_key = os.environ.get("APP_API_KEY")
    if not api_key:
        pytest.fail("テスト利用者の APP_API_KEY を環境変数で指定してください")
    headers = {
        "Content-Type": "application/json",
        "Accept-Charset": "utf-8",
        "Api-Key": api_key,
    }
    payload = {
        "height": 170.00,
        "weight": 60,
        "transaction_id": 999999999,
    }

    post_url = f"{BASE_URL}/api/1/healthinfo"
    post_res = requests.post(post_url, json=payload, headers=headers, timeout=10)

    if post_res.status_code != 200:
        pytest.fail("POST request failed with status code {}".format(post_res.status_code))

    post_json = post_res.json()
