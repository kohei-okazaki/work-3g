# Issue #1327 Python 依存関係の監査記録

2026年12月19日にコミット `3b152552f` の依存宣言と更新後の構成を比較した。[Issue #1327](https://github.com/kohei-okazaki/work-3g/issues/1327)

## パッケージ監査

Linux では Python 3.14.8 と 3.14.11 にモジュール別の仮想環境を作り、各環境に本番・開発用の requirements をインストールした。各環境で `python -m pip check` を実行し、`python -m pip freeze --all` で間接依存と pip を含む一覧を取得した。別環境の `pip-audit 2.10.1 --disable-pip --no-deps --aliases -r <一覧>` で解決済みの各版を PyPI の脆弱性情報と照合した。Windows の補助ツールは既存の Python 3.15.0 仮想環境でもインストール済み一覧を監査した。

| 対象 | 更新前の検出 | 更新後の検出 |
| --- | --- | --- |
| Track 本番・開発用 | Django 5.2.18 で11件 | Django 5.2.20 で0件。再ビルドした本番イメージ単体でも0件 |
| 計算 API 開発用 | 0件 | 0件 |
| DB ツール | 0件 | 0件 |
| API テストツール | 新規解決で0件。既存 Windows 環境の certifi 2026.7.22 で1件（同一 ID の重複を除く） | certifi 2026.11.20 で0件 |

全対象で `pip check` が成功した。両方の `requirements-dev.txt` の coverage 7.13.5、Ruff 0.17.1 に更新を要する指摘はなかった。

Track の11件は CVE-2026-111211、111362、114582、113593、115868、119642、124827、125673、127929、132092、132809。Issue にある CVE-2026-108147 は監査出力に含まれず、Django の告知で 5.2.19 の修正を確認した。[11月の告知](https://www.djangoproject.com/weblog/2026/nov/03/security-releases/)・[12月の告知](https://www.djangoproject.com/weblog/2026/dec/02/security-releases/)

API テストツールは requests の間接依存 certifi に勧告の推奨下限 2026.10.19 を指定した。既存環境で通常の `pip install -r requirements.txt` により更新され、requests が使う CA バンドルを SSL コンテキストに読み込めた。[CVE-2026-144304](https://github.com/advisories/GHSA-6q48-6c7w-9gw2)

## ランタイムとテスト

- Track の Docker イメージを `docker build --pull -t work3g/ha-track:issue1327 -f Dockerfile.ha-track .` でビルドし、Python 3.14.11 と Django 5.2.20 の起動を確認した。[Python 3.14.11](https://www.python.org/downloads/release/python-31411/)
- 計算 API の CloudFormation は3関数とも `FunctionRuntime` を参照し、許可値は `python3.14`。テンプレートに更新モードの上書きはなく、既定では AWS がパッチを適用する。デプロイ済み関数のランタイム版は未確認。[Lambda の更新方式](https://docs.aws.amazon.com/lambda/latest/dg/runtimes-update.html)
- `ha-tools/scripts/verification/python.sh --all` が成功。Ruff の解析と書式検査、Django システムチェック、Track 19件（カバレッジ88%）、計算 API 12件（98%）が通過した。DynamoDB Local に対する Track 結合テスト3件と Windows の DB ツールテスト5件も成功した。
- API テストツールの登録テスト1件は更新前後とも `localhost:8081` への接続拒否で失敗した。ローカルの ha-api と MySQL は停止していた。登録処理は計算 API とログ用 SQS も呼ぶため、これらに接続できるテスト環境で再検証が必要。
