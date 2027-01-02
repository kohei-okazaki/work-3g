# ローカル開発環境

## 概要

健康管理アプリのローカル開発用Docker Compose設定と起動スクリプトを管理します。AWSインフラとCI/CDの手順は [ha-infra](../../ha-infra/README.md) を参照してください。

## 既存環境の更新

[移行手順](../../ha-docs/content/04_plans/1439/migration.md) で Windows と WSL2 のツールを確認し、[採用タグ](../../ARCHITECTURE.md#技術スタック) と [MySQL の検査結果](../../ha-docs/content/04_plans/1439/result.md#開発試験用-mysql) を照合します。既存 DB に接続せずイメージだけを再ビルドする場合は、以下の接続設定を準備してから WSL2 の Bash で実行します。

```bash
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml config --quiet
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build --pull mysql ha-batch ha-api ha-dashboard ha-root-api ha-root-front ha-track
```

MySQL は [Dockerfile.mysql](../../Dockerfile.mysql) から作成します。初回はビルドしてから起動してください。専用 DB のテストだけを行う場合は、ルートで `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` を実行します。既存ボリュームを使う場合はバックアップ・復旧手順を確認し、DB の更新を承認後の別作業に分けます。

## WSL2での起動

Docker DesktopのWSL2バックエンドと対象ディストリビューションのWSL Integrationを有効にします。WSL2で `docker info` と `docker compose version` を実行して接続とComposeの利用可否を確認してください。[Docker DesktopのWSL2設定](https://docs.docker.com/desktop/features/wsl/)

以下のコマンドはWSL2のシェルでリポジトリルートから実行します。`ha-tools/docker/const.txt` の `BASE_DIR` は、既定値 `/mnt/c/app/git/work-3g` と実際の配置が異なる場合に `pwd` の出力に合わせます。`ha-batch/docker/` のシェルを使う場合は、そちらの `const.txt` も同様に設定します。

初回のみ [.env.example](../../.env.example) をリポジトリルートの `.env` にコピーし、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD`、`MYSQL_ROOT_PASSWORD` を設定します。パスワードに `$` を含む場合は、Composeによる変数展開を防ぐために値をシングルクォートで囲みます。ComposeはJavaサービスにこのユーザー名とパスワードを同名で渡し、MySQLには `MYSQL_USER` と `MYSQL_PASSWORD` として渡します。`SPRING_DATASOURCE_URL` はCompose内のMySQLを指すように設定済みです。

既存のMySQLボリュームを使う場合は、登録済みユーザーの認証情報を指定してください。MySQLイメージはデータディレクトリの初期化時に環境変数からユーザーとパスワードを設定します。

ローカルの暗号処理は、AWS Systems Manager Parameter Store の `/local/crypt_mode`、`/local/crypt_key`、`/local/crypt_shift` を使用します。マウントした AWS プロファイルにはこれらのパラメーターを取得する権限が必要です。Dashboard と Batch の `AWS_PROFILE` は `default` から変更でき、他の Java アプリは `default` を使います。

[Amazon Bedrock の動作確認](../bedrock/README.md)は Dashboard と Batch のみが対象です。local は [common.yml](../../ha-common/src/main/resources/common.yml) と [common-local.yml](../../ha-common/src/main/resources/common-local.yml) で設定し、初期値はスタブです。変更後は Dashboard を再起動し、Batch のイメージを再ビルドします。AWS 共有プロファイル名は `AWS_PROFILE` で指定できます。Bedrock の実通信を止めても、他の AWS サービスの認証要件は変わりません。

```bash
# 初回やDockerイメージの再ビルドが必要なとき
bash ha-tools/docker/docker.sh build

# ビルド済みイメージで起動
bash ha-tools/docker/docker.sh start

# 状態確認と停止
bash ha-tools/docker/docker.sh check
bash ha-tools/docker/docker.sh stop
```

`build` は `--pull` で各 Dockerfile の指定タグに新しいベースイメージがあるか確認し、ビルド後にサービスも起動します。レジストリへの接続が必要です。`stop` は MySQL を含めて停止します。起動済みの MySQL を残してアプリだけを停止する場合は、今回起動したサービス名を指定してください。

```bash
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml stop ha-api ha-dashboard ha-root-api ha-root-front ha-track
```

ダッシュボード（<http://localhost:8080/login>）は Compose の開発ステージでソースをマウントし、Maven から起動します。ホストでの資材の変更監視は [ha-dashboard の開発手順](../../ha-dashboard/README.md#compose-で起動する) を参照してください。起動中の Maven は共通モジュールの `target` をホストと共有するため、同じ作業ツリーでの `mvn clean verify` と並行して起動しないでください。他の Java サービスはイメージ内のビルド済み JAR を使うため、Java の変更時にイメージを再ビルドします。

管理者画面フロント（<http://localhost:8083>）はビルド時に `npm ci` を実行し、起動時に `node --run dev` で Nuxt を起動します。ソースの変更はマウントを通じて反映されます。

管理者画面とダッシュボードは Linux 用の依存をイメージに収録し、ホストの `node_modules` は空の tmpfs で隠します。依存を更新するときはホストで npm を使ってください。依存宣言・ロックまたは Dashboard の `.npmrc` を変更したら、対象のサービスを再ビルドして起動します。

```bash
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build --pull ha-root-front
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml up -d ha-root-front
```

## Mavenでのビルド

Composeで使うJavaイメージは既存のDockerfileからビルドします。[WSL2での起動](#wsl2での起動)

JDK 25とMaven 3.10.3を用意したWSL2環境では、Mavenを直接実行できます。ha-dashboard を含むビルドには [Node.js と npm](../../ha-dashboard/README.md#フロントエンドの開発) も必要です。`-Plocal` はローカル用のMavenプロファイルです。開発環境向けにパッケージを作る場合は `-Pdev` を指定します。

```bash
# 親POMと共通モジュール（ha-common、ha-db、ha-business）をローカルリポジトリへインストール
mvn -f ha-pom/pom.xml -pl :ha-business -am -Plocal -Dmaven.test.skip=true clean install

# 全Javaモジュールのパッケージ作成
mvn -f ha-pom/pom.xml -Plocal -Dmaven.test.skip=true clean package

# バッチだけを依存モジュールとともにパッケージ作成
mvn -f ha-pom/pom.xml -pl :ha-batch -am -Plocal -Dmaven.test.skip=true clean package

# 共通モジュールのクリーンとコンパイル、全モジュールのPOM検証
mvn -f ha-pom/pom.xml -pl :ha-business -am -Plocal clean compile
mvn -f ha-pom/pom.xml -Plocal validate
```

API、ダッシュボード、管理者APIを個別にパッケージ化する場合は、`:ha-batch` をそれぞれ `:ha-api`、`:ha-dashboard`、`:ha-root-api` に置き換えます。

IDEやMavenからJavaアプリを直接起動する場合は、起動設定で `SPRING_PROFILES_ACTIVE=local` と接続先の `SPRING_DATASOURCE_URL` を指定し、`.env` の `SPRING_DATASOURCE_USERNAME` と `SPRING_DATASOURCE_PASSWORD` を環境変数として渡します。ホストからComposeのMySQLに接続する場合、JDBC URLのホストは `127.0.0.1` です。

## CSV・バッチ用ディレクトリ

健康情報照会CSVの出力先 `/home/admin/data/healthInfoReference/` と、月次健康情報集計の一時ディレクトリ `/home/admin/data/monthly/health_info/` は、処理時にアプリケーションが作成します。

健康情報一括登録バッチを手動実行するときは、WSL2側の任意のディレクトリに入力JSONを置き、コンテナの入力先へ読み取り専用でマウントします。先にローカル環境を起動してください。

```bash
input_dir="$HOME/work-3g-data/health_info_file_regist"
mkdir -p "$input_dir"
# このディレクトリに入力JSONを配置してから実行
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml \
  run --rm -v "$input_dir:/home/admin/data/health_info_file_regist:ro" ha-batch \
  --spring.batch.job.name=healthInfoFileRegistBatchJob "run.id=$(date +%Y%m%d%H%M%S%N)-$$"
```

## Flywayの手動実行

通常はJavaサービスの起動時にFlywayがローカルMySQLへマイグレーションを適用します。適用状況の確認や手動実行には `ha-db` のMavenプラグインを使います。Compose の `ha-batch` は JDK 25 と Maven 3.10.3 を含む `development` ステージを使い、接続情報は同サービスの設定を利用できます。配布用の最終ステージには JRE 25 と実行用 JAR を配置します。

```bash
# WSL2で実行。ha-batchのビルドとローカルMySQLの起動
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build --pull mysql ha-batch
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml up -d --wait mysql
docker compose --project-directory . -f ha-tools/docker/docker-compose.yml \
  run --rm --no-deps --entrypoint bash ha-batch
```

以降は、開いたコンテナのシェルで実行します。先に `ha-db` を依存モジュールとともにビルドして、マイグレーションSQLをクラスパスに配置します。

```bash
mvn -f ha-pom/pom.xml -pl :ha-db -am -Plocal -Dmaven.test.skip=true clean install
mvn -f ha-db/pom.xml flyway:info
```

`info` で接続先と未適用のマイグレーションを確認してから、必要な操作を実行します。

- マイグレーションを適用する場合は `mvn -f ha-db/pom.xml flyway:migrate` を実行します。
- 履歴の修復が必要な場合は、原因と対象を特定し、ローカルDBをバックアップした上で `mvn -f ha-db/pom.xml flyway:repair` を実行します。修復はスキーマ履歴を変更します。適用時と同じマイグレーションの配置先を使用し、修復後に `flyway:info` で履歴を確認してください。

## 栄養情報の原本を S3 に配置する

WSL のリポジトリルートで作業する。Compose の `ha-batch` は `SPRING_PROFILES_ACTIVE=local`、`AWS_PROFILE`（既定 `default`）と `~/.aws:/root/.aws:ro` を使用する。[共通設定](../../ha-common/src/main/resources/common-local.yml)の `aws.s3.backet` を確認し、東京リージョンの **local 専用バケット** を使う。起動シェルにはバケット名を渡さない。

1. [承認済みの本表第2章](../../ha-docs/content/03_design/00_共通仕様/食品成分表の取込仕様.md#版と調査資料) を未編集のまま、配置担当者が S3 コンソールで `s3://healthinfo-app-local/foods/import/20260327-mxt_kagsei-mext-000029402_02.xlsx` に配置する。日付別フォルダは作成しない。既に配置されている場合は再配置不要。
2. 配置には対象キーの `s3:PutObject`、[取得](https://docs.aws.amazon.com/AmazonS3/latest/API/API_GetObject.html)には対象キーに限定した `s3:ListBucket` と `s3:GetObject` と暗号化に応じて対象鍵の `kms:Decrypt` 等が必要。分析出力には食品の出力キーに限定した `s3:ListBucket`（`s3:prefix` 指定）、`s3:GetObject`、条件付きの `s3:PutObject` が必要。SSE-KMS 使用時は対象鍵の `kms:GenerateDataKey` と `kms:Decrypt` も確認する。実行プロファイルの権限は local の対象に限定する。バージョニングの変更や過去版の検索は不要。保管・GET・転送の料金を確認する。
3. Docker MySQL に [V1.0.19](../../ha-db/src/main/resources/db/migration/V1.0.19__food_import_fixed_key.sql) まで適用されたことを確認し、リポジトリルートで `bash ha-batch/docker/nutrition_import.sh` を実行する。[取込シェル](../../ha-batch/README.md#栄養情報の取込と分析出力)は引数なしで起動する。未配置は異常終了する。再実行もその時点の内容を検証する。
4. [履歴](../../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#結果と再開)でログと同じ `REQUEST_ID`、バケット、キー、SHA-256 と状態を確認する。取込結果は DB とログ、日次 JobSet の分析出力は原本と同じバケットの `s3://healthinfo-app-local/analysis/20261222/` 直下で確認する。[同日分の上書きと再送](../../ha-docs/content/03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md#出力)も参照する。dev の[定時起動](../../ha-infra/terraform/01_applications/modules/nutrition_events.tf)は dev の設定バケットだけを対象とする。

## ドキュメントサイト

WSL2上でNode.jsとnpmを使い、`ha-docs` で `npm ci`、`npm run dev` の順に実行します。開発サーバーは <http://localhost:8085> です。`npm run generate` で静的ファイルを `ha-docs/.output/public/` に生成します。対応するNode.jsのバージョンは [ha-docsの手順](../../ha-docs/README.md#build-setup) を参照してください。

## Docker / MySQL

Compose と Testcontainers は MySQL 9.7 LTS の公式イメージ `mysql:9.7.4.1` を基に、不要な MySQL Shell を除き、OS パッケージと gosu を更新した `mysql:9.7.4.1-work3g.1` を共用します。クライアントの mysql と mysqladmin は利用できます。RDS の `db_engine_version` は `9.7.4` です。対応する [RDS パッチ 9.7.4.R3](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/MySQL.Concepts.VersionMgmt.html) の適用状況は環境ごとに確認してください。

既存ボリュームの更新前にバックアップと復元方法を確認してください。8.4系のデータを使用している場合は、バックアップとアップグレード互換性の確認を先に行ってください。9.7系のデータを8.4系のサーバーで開くことはできません。

RDS MySQL 9.7 は標準でTLS接続を要求するため、Terraformがアプリケーションに渡すJDBC URLでは `sslMode=REQUIRED` を指定します。ローカルDocker内の接続設定はローカル開発用です。RDSの設定やアップグレード時の注意点は [IaC README](../../ha-infra/terraform/README.md) を参照してください。

### Flywayの互換性確認（2026年11月22日）

検証時はSpring Boot `4.1.2`、Flyway本体・MySQLモジュール・Mavenプラグイン `12.4.0`、Connector/J `9.7.0` を使用しました。現行のバージョンは [親POM](../../ha-pom/pom.xml) と [ha-dbのPOM](../../ha-db/pom.xml) を参照してください。

2026年11月22日、既存DBとは独立したMySQL `9.7.4` コンテナで `require_secure_transport=ON` とし、TLS接続、既存マイグレーション3本の初回適用、`validate`、再実行時の適用0件を確認しました。Mavenプラグインの `info`・`validate`・`migrate` も成功しています。RDS実環境のアップグレードと既存データの移行は別途検証が必要です。

検証時点の公式検証済み一覧はMySQL `9.4` までで、`9.7` は検証済みバージョンを超える旨の警告が出ました。既存SQLの `/` 区切り日時にも非推奨警告が出ましたが、上記検証では処理が成功しました。適用済みSQLのチェックサムを維持するため、検証には既存のマイグレーションを使用しました。[Flyway公式の検証済み一覧](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mysql)
