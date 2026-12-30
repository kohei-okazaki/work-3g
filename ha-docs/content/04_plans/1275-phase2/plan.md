# Issue #1275 フェーズ2の実行方法

## Java

Dockerを起動し、リポジトリルートで実行する。Testcontainersはローカル開発で使用する[MySQL](../../../../Dockerfile.mysql) の専用コンテナを起動し、終了時に破棄する。`ha.mysql.integration` でMySQLテストを有効にする。OpenAPI契約テストは `ha-api` のSpring MVCとJSON Schema検証器を使用する。テストリソースには既存のOpenAPI定義を直接取り込む。

```powershell
docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api,:ha-business -am test '-Dgroups=integration' '-Dha.mysql.integration=true'
```

Dockerがない環境でOpenAPI契約だけを確認する場合は、同じコマンドから `'-Dha.mysql.integration=true'` を外す。既存CIのJava実行経路は `'-Dgroups=!integration'` で結合テストを除外する。

## Django

別ターミナルでDynamoDB Localを起動する。データはインメモリーに保持し、接続先はIPv4ループバックに限定する。

```powershell
docker run --rm -p 127.0.0.1:18000:8000 amazon/dynamodb-local@sha256:d89f8fcc6b1a39cb35976c248ed42a28c66ae00dc043099210f5571e42648ab4 -jar DynamoDBLocal.jar -inMemory -sharedDb
```

リポジトリルートから、プロジェクト指定の依存を導入済みのPython 3.14で実行する。Windowsで既定のログ先に権限がなければ、`DJANGO_LOG_DIR` に書き込めるディレクトリを設定する。

```powershell
Set-Location ha_track
$env:APP_ENV = 'local'
$env:HA_TRACK_DYNAMODB_LOCAL_PORT = '18000'
python manage.py test api.dynamodb_integration -v 2
```

テストは固有名のテーブルを作成し、終了時にそのテーブルを削除する。通常の `manage.py test` は既存の単体テストを実行する。

## Nuxt

リポジトリルートで実行する。Playwright がローカル API と同一サイトになるよう `localhost:4183` に Nuxt を起動する。ブラウザーの管理APIリクエストはテスト内で応答し、他のオリジンへのアクセスを遮断する。

```powershell
npm --prefix ha-root-front ci
npm --prefix ha-root-front exec -- playwright install chromium
npm --prefix ha-root-front run test:e2e
```

既存の型チェック・Vitest・カバレッジは従来のスクリプトで実行する。
