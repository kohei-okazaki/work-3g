# Python の更新結果と検証記録

[Phase 3 #1442](https://github.com/kohei-okazaki/work-3g/issues/1442) を 2026-12-30（JST）に `c4ed49d06` から実施した。[Phase 1 の調査](plan.md#python)から前提となる依存宣言に変更はなかった。[進捗](tasks.md)

## 採用版

| 対象 | 更新前 → 採用版 | 判断 |
| --- | --- | --- |
| [Track](../../../../ha_track/requirements.txt) | Python 3.14.11、Django 5.2.20 LTS、DRF 3.18.3 を維持 | Django の[最新安定版 6.1.4](https://www.djangoproject.com/download/) は2027年12月、最新 LTS の 5.2 は2028年4月までサポート。保守期間と既存の LTS 方針を優先し、[5.2 の対応上限](https://docs.djangoproject.com/en/6.1/faq/install/)である Python 3.14 を選んだ。[DRF の対応範囲](https://pypi.org/project/djangorestframework/3.18.3/)内。次期 LTS 正式版で再検討する |
| Track 実行用 | [boto3](https://pypi.org/project/boto3/1.45.10/) 1.43.114 → 1.45.10、[Gunicorn](https://pypi.org/project/gunicorn/27.0.1/) 26.2.0 → 27.0.1 | Linux の新規 venv で botocore 1.45.10、python-dateutil 4.0.0、s3transfer 0.19.5 を解決。間接依存は SDK の制約に従う |
| [計算 API](../../../../ha-calc-api/template.yaml) | python3.14 → python3.15 | [Lambda 対応表](https://docs.aws.amazon.com/lambda/latest/dg/lambda-python.html)で Amazon Linux 2023、廃止予定日 2029-06-30 を確認。3関数の共通パラメーターの既定値と許容値、Ruff の対象を更新。実行時の追加依存はない |
| 両 API の開発用 | [Coverage](https://pypi.org/project/coverage/7.18.1/) 7.13.5 → 7.18.1、[Ruff](https://pypi.org/project/ruff/0.17.8/) 0.17.1 → 0.17.8 | Track は py314、計算 API は py315。既存の検査規則・カバレッジ下限を維持 |
| [DB ツール](../../../../ha-tools/db/requirements.txt) | [Python](https://www.python.org/downloads/) 3.15.0 → 3.15.3 | PyPI で openpyxl 3.1.5、defusedxml 0.7.1、Jinja2 3.1.6、et_xmlfile 2.0.0、MarkupSafe 3.0.4 が最新安定版のため宣言を維持 |
| [登録 API 試験](../../../../ha-tools/ha-api-test/requirements.txt) | Python 3.15.0 → 3.15.3、[pytest](https://pypi.org/project/pytest/9.2.0/) 9.1.1 → 9.2.0 | requests 2.34.2 は最新。certifi の修正版下限を維持し、2026.11.20 を解決 |

[CloudFormation deploy](https://docs.aws.amazon.com/cli/latest/reference/cloudformation/deploy.html) は更新時に省略したパラメーターの既存値を使う。旧スタックに 3.14 が残るのを防ぐため、[手動](../../../../ha-calc-api/build.sh)・[CodeBuild](../../../../ha-calc-api/buildspec.yml)の両方で `FunctionRuntime=python3.15` を渡す。AWS への反映は行っていない。

## 回帰テスト

WSL2 の Linux x86_64 で対象別に新規 venv を4つ作成し、pip 26.3.1 で本体と開発用の requirements を導入した。すべて `pip check` に合格。以下は終了コード 0、失敗・スキップ0件。通常の検証は[品質検証手順](../../../verification.md)を参照。

- 更新前後で `bash ha-tools/scripts/verification/python.sh --all` を 3.14.11 で実行。更新後は非推奨警告をエラーにして採用版でもモジュールを個別指定した。両方の Ruff check・format、Django system check、Coverage の下限判定と XML 生成に合格。Track は33件・91%（下限88%）、計算 API は12件・98%（下限97%）。レポートは各モジュールの `coverage.xml`。
- Track の settings、URL、Middleware、Views、Serializer、署名と権限を確認。[DynamoDB Local](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/DynamoDBLocal.UsageNotes.html) 3.3.0 を外部通信のない一時コンテナで起動。[結合テスト](../../../../ha_track/api/dynamodb_integration.py)4件で複合キー、UTC・数値、同一キーの上書き、不正要素・署名なしの書込抑止を確認。再ビルドした Alpine イメージで Gunicorn の設定検査と HTTP 試験を行い、疎通と署名付き登録は200、署名なしは401、不正入力と[無効な転送指定](https://github.com/benoitc/gunicorn/releases/tag/27.0.0)は400。成功時のみ1件保存された。
- 計算 API は小数切り捨ての境界と指数表記の桁あふれを[テスト](../../../../ha-calc-api/tests/test_handlers.py)に追加。3.14.11 と 3.15.3 の直接実行で、身長8種・体重5種・性別3種・年齢4種を組み合わせ、3関数計1,440応答のステータス・ヘッダー・本文が一致した。関数ごとに未使用の項目も含む。テンプレートの3関数・統合形式2.0と両デプロイ引数を確認し、AWS CLI をスタブに置き換えて実行した。
- Windows でもツール別の新規 venv で導入・`pip check` を実施。DB は Windows と WSL2 で各21件成功。Windows の初回はサンドボックスの一時フォルダー権限で失敗し、書込可能な環境で再実行した。両版で同じ `DB.xlsx` を読み、別々の一時出力先で比較した DDL 32本、DML 6本、TABLE_DEFINE.sql、DROP.sql は40本すべてバイト単位で一致した。
- **保存済み SQL との既存差**。改行を揃えても [DB 資料](../../../db/)と再生成結果には更新前から DDL 20本、DML 2本、参照・削除 SQL 各1本の差がある。運動マスタの DML は複数行 INSERT の書式を揃えると一致する。保存済みの USER_RECOVERY_MAIL_REQUEST・USER_RECOVERY_THROTTLE の DDL は今回の生成対象に含まれない。保存済み SQL と Flyway は変更していない。定義書から一括反映する前に差を確認する。
- [登録 API 試験](../../../../ha-tools/ha-api-test/test_health_info_regist_api.py)は Windows の旧・新環境で各1件成功。専用 MySQL 9.7.4 に Flyway を適用し、架空の利用者に業務サービスで外部キーを発行した。ローカルの ha-api と Python 3.15.3 の計算関数で認証、所有者、採番、計算値、DB 保存を確認。通信ログ送信と Slack はモック。Java の起動・OpenAPI 契約テストは6件成功。
- Python 3.15.3 で Codex Hooks 46件、ECS 配布スクリプト15件、分析用読取11件、栄養バッチ起動7件、検査処理9件と `test.sh` が成功。HA Docs は単体61件、静的生成、配信物6件が成功。

## 脆弱性検査

[検査手順](../../../verification.md#脆弱性検査)に従い、`target/security/` に表の名前で JSON・JUnit XML を出力した。pip-audit は `audit-python.sh python` を 3.14.11 と 3.15.3、`audit-python.sh tools` を 3.15.3 で実行した。API 2本の各回の記録は `target/1442/py314/` と `target/1442/py315/` に退避した。

| 対象・レポート名 | ツール | Critical | High | Medium | Low | 不明 | 終了 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| ha_track、ha-calc-api、ha-tools-db、ha-tools-ha-api-test | pip-audit 2.10.1 | 0 | 0 | 0 | 0 | 0 | 各0 |
| ha-track:issue-1442（image） | Trivy 0.77.0 image | 0 | 0 | 0 | 0 | 0 | 0 |
| cloudformation | Trivy 0.77.0 config | 0 | 0 | 1 | 3 | 0 | 0 |
| 01_applications | 同上 | 0 | 0 | 6 | 14 | 0 | 0 |
| 02_analytics | 同上 | 0 | 0 | 0 | 1 | 0 | 0 |

[更新前の監査](plan.md#監査結果)と同じ件数。API Gateway のアクセスログ未設定（AWS-0001）と3関数の X-Ray 未設定（AWS-0066）は障害調査に影響する。入力値の記録防止、権限、費用の検討を伴うため、Terraform 側の既存指摘と合わせて [Phase 5](https://github.com/kohei-okazaki/work-3g/issues/1444) で再評価する。新規指摘・例外承認・例外期限なし。管理画面・Docs の High と他のイメージの再検査が残るため全体の配布は引き続き保留する。

## 調査の範囲

- GitHub で #1442 と #1444 の範囲、AWS Documentation で Lambda の正式ランタイムと DynamoDB Local のインメモリー設定、Docker で Track の Compose 定義を照合した。
- Context7 の Django は 5.2.18、boto3 は 1.45.1 の資料だった。DRF 3.18.3 の検索結果も旧版の告知を含むため、公式対応表・PyPI の対象版・新規 venv・結合試験で補った。
- Springdocs の Spring Boot 4.2.1 テスト資料取得は HTTP への転送が拒否されたため利用できなかった。[Spring Boot 4.2.0 の公式テスト資料](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html)で実サーバーによる検証方法を確認し、プロジェクトの 4.2.1 で起動と登録を検証した。

## Phase 5 への引継ぎ

- [CodeBuild](../../../../ha-infra/ci/buildspec-python-ci.yml) の 3.14 一括実行と [Actions](../../../../.github/workflows/security.yml) の API 監査を、Track 3.14 と計算 API 3.15 に分ける。ツールは 3.15。各実行系で依存導入、pip check、テスト、監査を行い、同名の検査結果の上書きを防ぐ。Track イメージは 3.14 系の最新パッチ、Alpine、Gunicorn 起動設定を再照合する。
- AWS 実環境の設定、マネージドランタイムのパッチ版、既存スタックの更新、API Gateway 経由の疎通、実 DynamoDB、リモート CI は未検証。承認を得た環境で反映する際に確認する。
