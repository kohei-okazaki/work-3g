# ha-tools

## 概要
ローカル開発環境と開発・品質管理のためのツールを管理します。
 - [Docker Compose の起動・停止とローカルビルド](docker/README.md)
 - 健康管理アプリのDDLやDMLを指定のDB定義書から自動生成ツール
 - 健康管理アプリのAPI自動テストツール
 - [品質検証スクリプト](scripts/verification/)（[実行手順](../ha-docs/verification.md)）
 - [Codex Hooks の設定と検証記録](scripts/codex/README.md)
 - ローカル開発用の補助ツール・画像資料


## Pythonツールの実行環境
Python 3.15.3

ローカルにインストールした Python 3.15 を使って、ツールごとに venv 仮想環境を作成します。
ライブラリのインストールとツールの実行には、各仮想環境の Python を使用します。
venv は作成元の Python を利用するため、Python 3.15 のインストールが必要です。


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


## 作成ツール一覧
- DDL生成
- DML生成
- DROP.sql生成
- テーブル定義参照SQL生成


## ツール初期設定
以下のコマンドは Windows のコマンドプロンプトと PowerShell の両方で実行できます。
仮想環境の Python を直接指定するため、activate は不要です。

### DBツール(/db)
```bash
cd C:\app\git\work-3g\ha-tools\db
py -3.15 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -U pip
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

### API自動テスト(/ha-api-test)

専用のテスト利用者（ID 1）がDashboardで発行したキーを環境変数 `APP_API_KEY` に設定する。APIクライアントの同名変数もローカルで指定し、値を共有ファイルに保存しない。
```bash
cd C:\app\git\work-3g\ha-tools\ha-api-test
py -3.15 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -U pip
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

既存の `.venv` が別の Python バージョンで作成されている場合は、その仮想環境を削除してから上記の手順で作り直してください。
`.venv` は Git の管理対象外です。
## ツール利用方法

### 自動生成
入力定義書は [ha-docs/db/DB.xlsx](../ha-docs/db/DB.xlsx) とし、生成したSQLは同じ [ha-docs/db](../ha-docs/db/) 配下の`ddl`・`dml`・`others`へ出力する。

既存の仮想環境でも、初回は「DBツール」の手順で `requirements.txt` をインストールしてください。

```bash
cd C:\app\git\work-3g\ha-tools\db
.\.venv\Scripts\python.exe main.py
```

#### DB 定義書の読み込み条件

- 通常の `.xlsx` ブックを指定してください。拡張子とブックの種類を検査し、マクロ有効ブック、テンプレート、暗号化ファイルを拒否します。
- [サイズ上限](db/const.py)はファイル本体が 1 MiB、ZIP 内の全ファイルの展開後の合計が 10 MiB です。上限と同じサイズは読み込めます。
- [openpyxl の推奨](https://pypi.org/project/openpyxl/3.1.5/#security)に従い、`defusedxml` が無効な場合は処理を中止します。SQL の出力前に各シートを含む XML を検査し、DTD（文書型宣言）や不正な XML を拒否します。

DB ツールのテストは `ha-tools/db` で実行します。生成先には一時ディレクトリを使います。

```bash
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

### API自動テスト
専用のテスト DB を使う API を `http://localhost:8081` で起動してから実行します。実行ごとに健康情報を1件登録し、所有者、採番、身長・体重、BMI、標準体重を確認します。

```bash
cd C:\app\git\work-3g\ha-tools\ha-api-test
.\.venv\Scripts\python.exe -m pytest
```

## その他の開発補助ツール（other_tools）

| フォルダ | 内容 |
| --- | --- |
| [api](./other_tools/api/) | Google Chrome拡張機能のAPITesterテンプレート。 |
| [png](./other_tools/png/) | READMEで参照する健康情報登録フロー画像。 |

APITesterの計算APIリクエストはAPI Gatewayへ接続する。接続先はAPITesterの環境設定`CALC_API_GW_URL`で指定する。
