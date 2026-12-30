import os

import pytest
import requests

"""
健康情報登録APIの自動テスト
"""
BASE_URL = "http://localhost:8081"


def test_health_info_registration():
    """専用利用者の健康情報を登録し、所有者と計算結果を確認する。"""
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

    seq_user_id = 1
    post_url = f"{BASE_URL}/api/{seq_user_id}/healthinfo"
    post_res = requests.post(post_url, json=payload, headers=headers, timeout=10)

    if post_res.status_code != 200:
        pytest.fail(f"POST request failed with status code {post_res.status_code}")

    post_json = post_res.json()
    if post_json["result"] != "0" or post_json["user"]["seq_user_id"] != seq_user_id:
        pytest.fail("登録結果または利用者 ID が不正です")

    health_info = post_json["health_info"]
    health_info_id = health_info["seq_health_info_id"]
    if type(health_info_id) is not int or health_info_id <= 0:
        pytest.fail("健康情報 ID が採番されていません")
    # 失敗時もレスポンスや個々の健康値をログに残さない。
    expected = {
        "height": payload["height"],
        "weight": payload["weight"],
        "bmi": 20.761,
        "standard_weight": 63.579,
    }
    for field, value in expected.items():
        if health_info[field] != value:
            pytest.fail(f"登録結果の {field} が期待値と一致しません")
