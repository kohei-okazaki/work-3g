# Python・Django・Django REST Framework

`ha_track/requirements.txt`、`Dockerfile.ha-track`、CI の依存宣言、`ha-calc-api/template.yaml` のランタイム指定から、対象の Python と依存版を確認する。計算 API の Lambda と Track の Django 設定を別々に追う。

- Track は `ha_track/ha_track/settings.py`・`urls.py` → `ha_track/api/views.py` → Serializer → `api/util/dynamo_util.py` → DynamoDB の書き込みをたどる。`REST_FRAMEWORK` の既定値と View の Authentication、Permission、Throttle の上書き、入口を保護する AWS ネットワーク設定を照合する。`ALLOWED_HOSTS` は Host 検証として評価し、呼び出し元の認可は別に確認する。
- list・detail・create・update が対象なら、認証済み主体の確定、オブジェクト単位のチェックの実行位置、QuerySet の所有者絞り込み、作成時の所有者キーの付与を追う。DRF の汎用 View、手動の取得経路、Serializer の検証に応じて適用箇所が変わる。
- Serializer の必須・型・範囲・文字長・ネスト検証と明示的なフィールド許可を確認する。応答の過剰公開、Mass Assignment、リクエスト由来の利用者 ID・権限・DynamoDB キーの扱い、検証失敗時の書き込みの有無を確認する。
- `DEBUG`、`SECRET_KEY` の注入と欠落時の挙動、`ALLOWED_HOSTS`、セキュリティミドルウェア、プロキシ越しの HTTPS、Cookie 設定、CSRF・CORS を実効環境ごとに確認する。Django ORM の生 SQL や boto3 の式を使う場合は入力値のバインドと式の組み立てを追う。
- `ha-calc-api` は `template.yaml` の HTTP API と Lambda の統合から `lambda/` の入力解析、計算、エラー・ログ出力までを追う。公開範囲の意図、認証・レート制限の適用点、異常入力時の応答、AWS 側の実行権限を確認する。

公式資料は [Django Security](https://docs.djangoproject.com/en/5.2/topics/security/)、[Django Deployment Checklist](https://docs.djangoproject.com/en/5.2/howto/deployment/checklist/)、[DRF Authentication](https://www.django-rest-framework.org/api-guide/authentication/)、[DRF Permissions](https://www.django-rest-framework.org/api-guide/permissions/)、[DRF Release Notes](https://www.django-rest-framework.org/community/release-notes/)を参照する。Django のリンクは 5.2 系列。別系列を対象とするときや DRF の版依存の挙動を判断するときは、対応版の公式資料、タグ、既存テストで照合する。
