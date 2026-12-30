# ha-tools

## 概要
ローカル開発環境と開発・品質管理のためのツールを管理します。
 - [Docker Compose の起動・停止とローカルビルド](docker/README.md)
 - [Amazon Bedrock のスタブ・実通信の切り替えと動作確認](bedrock/README.md)
 - 健康管理アプリのDDLやDMLを指定のDB定義書から自動生成ツール
 - 健康管理アプリのAPI自動テストツール
 - [品質検証スクリプト](scripts/verification/)（[実行手順](../ha-docs/verification.md)）
 - [Codex Hooks の設定と検証記録](scripts/codex/README.md)
 - ローカル開発用の補助ツール・画像資料


## Pythonツールの実行環境
[開発環境の移行手順](../ha-docs/content/04_plans/1439/migration.md) に沿って Python 3.15.3 を準備します。DB ツールと API 試験は別々の venv を使います。[DB 用](db/requirements.txt) と [API 試験用](ha-api-test/requirements.txt) の依存はそれぞれの Python から導入します。


## 利用ライブラリ
| ライブラリ | バージョン | 用途 |
|---|---|---|
| openpyxl | 3.1.5 | Excelファイルの読み込み |
| defusedxml | 0.7.1 | Excel 内の XML の検査と実体展開の防止 |
| Jinja2 | 3.1.6 | SQLテンプレートの処理 |
| et_xmlfile | 2.0.0 | openpyxlの依存ライブラリ |
| MarkupSafe | 3.0.4 | Jinja2の依存ライブラリ |
| pytest | 9.2.0 | API自動テスト |
| requests | 2.34.2 | APIへのHTTPリクエスト |
| certifi | 2026.10.19 以上 | API 試験用 CA バンドル |


## 作成ツール一覧
- DDL生成
- DML生成
- DROP.sql生成
- テーブル定義参照SQL生成


## ツール初期設定
次の PowerShell 例はそれぞれリポジトリルートから実行します。先に `py -3.15 -V` で 3.15.3 を確認してください。既存の `.venv` は残し、別の保存先を選んだら以後の実行例でも読み替えます。

### DBツール(/db)
```powershell
Set-Location ha-tools/db
py -3.15 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m pip check
```

### API自動テスト(/ha-api-test)

専用のテスト利用者（ID 1）がDashboardで発行したキーを環境変数 `APP_API_KEY` に設定する。APIクライアントの同名変数もローカルで指定し、値を共有ファイルに保存しない。
```powershell
Set-Location ha-tools/ha-api-test
py -3.15 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m pip check
```

### WSL2 の Bash

リポジトリルートから、ツールごとに新しい環境を作成します。Windows で作成した venv は共有しません。

```bash
(
  set -e
  for tool in db ha-api-test; do
    env_dir="target/venv-$tool"
    PYENV_VERSION=3.15.3 pyenv exec python -m venv "$env_dir"
    "$env_dir/bin/python" -m pip install -r "ha-tools/$tool/requirements.txt"
    "$env_dir/bin/python" -m pip check
  done
)
```

## ツール利用方法

### 自動生成
入力定義書は [ha-docs/db/DB.xlsx](../ha-docs/db/DB.xlsx) とし、生成したSQLは同じ [ha-docs/db](../ha-docs/db/) 配下の`ddl`・`dml`・`others`へ出力する。

既存の仮想環境でも、初回は「DBツール」の手順で `requirements.txt` をインストールしてください。

```powershell
Set-Location ha-tools/db
.\.venv\Scripts\python.exe main.py
```

#### DB 定義書の読み込み条件

- 通常の `.xlsx` ブックを指定してください。拡張子とブックの種類を検査し、マクロ有効ブック、テンプレート、暗号化ファイルを拒否します。
- [サイズ上限](db/const.py)はファイル本体が 1 MiB、ZIP 内の全ファイルの展開後の合計が 10 MiB です。上限と同じサイズは読み込めます。
- [openpyxl の推奨](https://pypi.org/project/openpyxl/3.1.5/#security)に従い、`defusedxml` が無効な場合は処理を中止します。SQL の出力前に各シートを含む XML を検査し、DTD（文書型宣言）や不正な XML を拒否します。

DB ツールのテストは `ha-tools/db` で実行します。生成先には一時ディレクトリを使います。

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

### API自動テスト
専用のテスト DB を使う API を `http://localhost:8081` で起動してから実行します。実行ごとに健康情報を1件登録し、所有者、採番、身長・体重、BMI、標準体重を確認します。

```powershell
Set-Location ha-tools/ha-api-test
.\.venv\Scripts\python.exe -m pytest
```

## その他の開発補助ツール（other_tools）

| フォルダ | 内容 |
| --- | --- |
| [api](./other_tools/api/) | Google Chrome拡張機能のAPITesterテンプレート。 |
| [png](./other_tools/png/) | READMEで参照する健康情報登録フロー画像。 |

APITesterの計算APIリクエストはAPI Gatewayへ接続する。接続先はAPITesterの環境設定`CALC_API_GW_URL`で指定する。
