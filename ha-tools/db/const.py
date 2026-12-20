"""
DB定義関連の定数定義モジュール
"""

from pathlib import Path

# 基底パス
BASE_PATH = Path(__file__).resolve().parents[2] / "ha-docs" / "db"

# DB定義書パス
EXCEL_PATH = str(BASE_PATH / "DB.xlsx")
# DB定義書のファイルサイズと ZIP 展開後の合計サイズの上限
MAX_EXCEL_BYTES = 1024 * 1024
MAX_EXCEL_UNCOMPRESSED_BYTES = 10 * 1024 * 1024

# DDL出力パス
DDL_OUTPUT_PATH = str(BASE_PATH / "ddl")
# DDLテンプレートファイル名
DDL_TEMPLATE_FILE = "ddl_template.sql.j2"
# DDLシート名
DDL_SHEET_NAME = "TABLE_LIST"

# Define SQL出力パス
DEF_OUTPUT_PATH = str(BASE_PATH / "others")
# Define SQLファイル名
DEF_FILE_NAME = "TABLE_DEFINE.sql"
# Define SQLテンプレートファイル名
DEF_TEMPLATE_FILE = "define_template.sql.j2"

# Drop SQL出力パス
DROP_OUTPUT_PATH = str(BASE_PATH / "others")
# Drop SQLファイル名
DROP_FILE_NAME = "DROP.sql"
# Drop SQLテンプレートファイル名
DROP_TEMPLATE_FILE = "drop_template.sql.j2"

# DML出力パス
DML_OUTPUT_PATH = str(BASE_PATH / "dml")
# DMLテンプレートファイル名
DML_TEMPLATE_FILE = "dml_template.sql.j2"

# テーブル名（論理）定義位置
LOGICAL_TABLE_NAME_POS = 0
# テーブル名（物理）定義位置
PHYSICAL_TABLE_NAME_POS = 1
# PKフラグ定義位置
PK_FLAG_POS = 2
# シーケンスフラグ定義位置
SEQUENCE_FLAG_POS = 3
# 暗号化フラグ定義位置
CRYPT_FLAG_POS = 4
# NotNullフラグ定義位置
NOTNULL_FLAG_POS = 5
# カラム名（論理）定義位置
LOGICAL_COLUMN_NAME_POS = 6
# カラム名（物理）定義位置
PHYSICAL_COLUMN_NAME_POS = 7
# データ型定義位置
DATA_TYPE_POS = 8
# サイズ定義位置
SIZE_POS = 9
# デフォルト値定義位置
DEFAULT_VALUE_POS = 10
