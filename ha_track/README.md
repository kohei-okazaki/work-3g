# ha-track

[dev の公開停止・再開](../ha-infra/terraform/README.md#停止と再開)にかかわらず、Track は ALB・公開 DNS の対象外です。Batch の SG から内部 HTTP 80 で疎通と署名付き登録を個別に確認します。local は HTTP 8086 を使います。

## 概要
健康管理アプリで登録した健康情報を連携、蓄積するプロジェクト

## API一覧
- 健康情報登録API：
    - 概要：ユーザの健康情報を登録するAPI
    - URL：/api/healthinfo/
    - Method：POST

健康情報連携には Batch と Track の両方で同じ `TRACK_SIGNING_KEY` が必要。
環境ごとに専用のランダムな値（32バイト以上）を用意し、Composeではルートの
`.env`、ECSでは [Parameter Store](../ha-infra/terraform/README.md) から渡す。
未設定時はlocalで認証失敗、dev/prdで起動失敗になる。
署名の組み立て、サイズ、時刻、エラー応答は[連携API設計](../ha-docs/content/03_design/06_trackapi/設計書_6.0.健康情報連携API.md)を参照する。

dev では Batch から [Cloud Map 経由](../ha-infra/terraform/REFERENCE.md#cloud-map-の内部疎通)の HTTP 80 で受ける。Terraform の `track_django_allowed_hosts` が空なら `DJANGO_ALLOWED_HOSTS` は内部名だけになる。明示する場合も内部名を含める。local の Compose は従来どおり `http://ha-track:8086/api/healthinfo/` を使用する。

## 内部の疎通確認

`GET /healthz` は署名不要で HTTP 200 と `ok` を返します。GET 以外は 405 を返します。DynamoDB の状態は確認しません。Host の判定と確認手順は基本設計の[内部の疎通応答](../ha-docs/content/02_basic-design/06_trackapi/健康情報連携.md#内部の疎通応答)を参照してください。

## ログ
- 文字コード：UTF-8。正常時は件数、保存失敗時は明細位置と例外の型だけを記録する。

## 必要
- Python 3.14.11（Docker は Alpine Linux 3.25、[CI](../ha-infra/ci/buildspec-python-ci.yml) は専用 venv）
- Django 5.2 LTS（2028年4月までサポート）

Python は Django 5.2 LTS が公式に対応する最新の 3.14 系を使用する。
Python、Django REST framework、boto3、Gunicorn、Ruff には LTS の区分がないため、
この構成に対応する最新の安定版を使用する（2026年12月30日確認）。

更新時の確認先：
- [Python リリース](https://www.python.org/downloads/)
- [Django のサポート期間](https://www.djangoproject.com/download/)
- [Django の Python 対応表](https://docs.djangoproject.com/en/5.2/faq/install/#what-python-version-can-i-use-with-django)
- [Django REST framework](https://pypi.org/project/djangorestframework/)
- [boto3](https://pypi.org/project/boto3/)
- [Gunicorn](https://pypi.org/project/gunicorn/)
- [Ruff](https://pypi.org/project/ruff/)

## package install
[専用の仮想環境](../ha-docs/content/04_plans/1439/migration.md)を有効にし、`ha_track` で以下を実行する。

```sh
python -m pip install -r requirements.txt
python -m pip check
```

Docker では [Dockerfile](../Dockerfile.ha-track) で依存を導入して整合性を確認し、実行イメージから pip と ensurepip を取り除く。依存の変更時はイメージを再ビルドし、[脆弱性検査](../ha-docs/verification.md#脆弱性検査)を実行する。Alpine は musl を使うため、ネイティブライブラリの追加時はコンテナでも動作を確認する。コンテナ内のシェルには `sh` を使う。

## ローカルでの静的解析・テスト

Python 3.14.11 の仮想環境を有効にし、リポジトリルートから実行する。

```sh
cd ha_track
python -m pip install -r requirements.txt -r requirements-dev.txt
python -m ruff check --no-fix --no-cache .
python -m ruff format --check --no-cache .
python manage.py check
python -m coverage run manage.py test -v 2
python -m coverage report
python -m coverage xml
```

先に `APP_ENV` を `local` に設定する（Bashでは `export APP_ENV=local`、
PowerShellでは `$env:APP_ENV = "local"`）。テストはDjangoの標準ランナーが
`test*.py` を自動検出する。サブディレクトリにテストを追加する場合は
`__init__.py` を置く。DynamoDBはテスト内のモックで置き換える。

Ruffのいずれかのチェックに違反があるとCIは失敗する。カバレッジは行と分岐を計測し、
コンソールとCobertura形式の `coverage.xml` に出力する。計測データとXMLはGitの管理対象外。
[カバレッジの下限](.coveragerc)は88%です。DynamoDB Local を使う[結合テスト](../ha-docs/content/04_plans/1275-phase2/plan.md#django)は別途実行します。

## DynamoDBテーブル

| 環境 | APP_ENV | テーブル名 | 作成方法 |
| :--- | :--- | :--- | :--- |
| local | `local`（デフォルト） | `health_info_local` | AWS上に事前作成 |
| dev | `dev` | `health_info_dev` | Terraform |
| prd | `prd` | `health_info_prd` | Terraform |

dev/prdでは、環境変数 `HEALTH_INFO_DYNAMODB_TABLE_NAME` に対応するテーブル名を設定する。

ローカルDocker環境は、ホストの `~/.aws` を読み込み、AWS上の
`ap-northeast-1` にある `health_info_local` を参照する。

`health_info_local` が未作成の場合は、使用するAWSアカウントへ事前に作成する。

```bash
aws dynamodb create-table \
  --region ap-northeast-1 \
  --table-name health_info_local \
  --billing-mode PAY_PER_REQUEST \
  --attribute-definitions \
    AttributeName=seq_user_id,AttributeType=N \
    AttributeName=created_at_epoch,AttributeType=N \
  --key-schema \
    AttributeName=seq_user_id,KeyType=HASH \
    AttributeName=created_at_epoch,KeyType=RANGE
```
