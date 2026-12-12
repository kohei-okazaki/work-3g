# Issue #1275 フェーズ3の実行方法

## Java

Java 25でリポジトリルートから実行する。CodeBuildでは従来どおり `TARGET_MODULE` とその依存モジュールを検証する。

`ha-dashboard` の起動・認証・CSRFテストと `ha-root` の[管理者認証テスト](../../../../ha-root/src/test/java/jp/co/ha/root/config/RootPasswordIntegrationTest.java)にはDockerを使用する。`-Dgroups=!integration` の実行時もDockerデーモンに接続できる環境が必要となる。[DashboardMySqlTest](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardMySqlTest.java) と管理者認証テストはTestcontainersでそれぞれ専用のMySQLを起動し、開発用Composeと共通のFlyway SQLを適用する。MySQLのバージョンを変更するときはComposeとテストのイメージを揃える。TOP表示用の架空データは [dashboard-top.sql](../../../../ha-dashboard/src/test/resources/fixtures/dashboard-top.sql) で投入し、MockMvcのテスト終了時にロールバックする。

```powershell
mvn -B -ntp -f ha-pom/pom.xml -pl ':ha-api,:ha-root,:ha-business,:ha-dashboard,:ha-batch' -am clean verify -P 'local,ci-quality' '-Dgroups=!integration'
```

各モジュールの `target/site/jacoco/index.html` と `target/site/jacoco/jacoco.xml` でカバレッジを確認できる。下限は対象モジュールの `pom.xml` に設定する。フェーズ2の結合テストは既存の手順で実行する。

`ci-quality` は既存のCheckstyle・SpotBugsのXMLを `ha-tools/config/java-static-analysis-baseline.tsv` と比較する。Checkstyleはモジュール・相対パス・ルール・前後の空白を除いた対象行、SpotBugsはモジュール・クラス・ルール・指摘のハッシュで照合する。既存指摘を解消したときは該当する行を基準ファイルから削除する。

```powershell
java ha-tools/ci/JavaQualityGate.java list ha-common ha-common/target jar
```

## Django・Lambda

リポジトリルートから、Python 3.14の同じ環境に依存を導入する。Windowsで既定のログ先に権限がなければ、`DJANGO_LOG_DIR` に書き込めるディレクトリーを設定する。

```powershell
python -m pip install -r ha_track/requirements.txt -r ha_track/requirements-dev.txt -r ha-calc-api/requirements-dev.txt
Set-Location ha_track
$env:APP_ENV = 'local'
python -m ruff check --no-fix --no-cache .
python -m ruff format --check --no-cache .
python manage.py check
python -m coverage run manage.py test -v 2
python -m coverage report
python -m coverage xml
Set-Location ../ha-calc-api
python -m ruff check --no-fix --no-cache .
python -m ruff format --check --no-cache .
python -m coverage run -m unittest discover -s tests -v
python -m coverage report
python -m coverage xml
```

各ディレクトリーの `coverage.xml` とCIログでサービス別の結果を確認できる。下限はそれぞれの `.coveragerc` で管理する。CodeBuildの既存Pythonジョブで両方を実行する。Djangoのレポートは既存のCodeBuildレポートグループに出力する。

## Vue／Nuxt

Node.js 24でリポジトリルートから実行する。

```powershell
npm --prefix ha-root/front ci
npm --prefix ha-root/front run lint
npm --prefix ha-root/front run typecheck
npm --prefix ha-root/front run test:coverage -- --reporter=default --reporter=junit --outputFile=reports/junit.xml
```

下限は `vitest.config.mjs` で管理する。レポートは `ha-root/front/coverage/` に出力する。ESLintの既存指摘を解消したときは `ha-root/front` から `npm exec -- eslint . --prune-suppressions` を実行し、解消分を基準ファイルから削除する。
