"""3.13 の完了ファイル単位で食品マスタを読み込む。月次の Glue テーブルとは分離する。"""

import csv
import gzip
import hashlib
import io
import json
import re
from collections.abc import Callable, Iterable
from datetime import date

# 列名と version_id に続く主キーの列数。番号・単位・特殊値は文字列のまま扱う。
TABLES = {
    "food_category": ("version_id,category_code,category_name", 1),
    "food": (
        "version_id,food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks",
        1,
    ),
    "nutrient": (
        "version_id,nutrient_code,nutrient_name,unit,display_scale,display_order",
        1,
    ),
    "food_nutrition": (
        "version_id,food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used",
        2,
    ),
}
Table = dict[tuple[str, ...], dict[str, str]]


def _table(name: str, content: bytes, entry: dict, version: int) -> Table:
    """gzip のまま照合し、引用符内改行を保持して論理行を数える。"""
    if hashlib.sha256(content).hexdigest() != entry["sha256"]:
        raise ValueError("圧縮ファイルのチェックサムが一致しません")
    header, key_size = TABLES[name]
    columns = header.split(",")
    rows = {}
    with gzip.open(io.BytesIO(content), "rt", encoding="utf-8", newline="") as stream:
        reader = csv.reader(stream, strict=True)
        if next(reader, None) != columns:
            raise ValueError("列定義が一致しません")
        for row in reader:
            if len(row) != len(columns) or row[0] != str(version):
                raise ValueError("列数または版が一致しません")
            key = tuple(row[1 : 1 + key_size])
            if not all(key) or key in rows:
                raise ValueError("主キーの欠落または重複です")
            rows[key] = dict(zip(columns, row, strict=True))
    if not rows or type(entry["rows"]) is not int or entry["rows"] != len(rows):
        raise ValueError("行数が一致しません")
    return rows


def load_releases(
    read: Callable[[str], bytes], targets: Iterable[tuple[str, int, int]]
) -> dict[int, dict[str, Table]]:
    """指定された配置日・公開版 ID・取込 ID を検証し、全表が揃った版を一度ずつ返す。"""
    versions = {}
    results = {}
    for day, version, import_id in targets:
        if not re.fullmatch(r"[1-9][0-9]{7}", day) or not all(
            type(value) is int and value > 0 for value in (version, import_id)
        ):
            raise ValueError("配置日または ID が不正です")
        date.fromisoformat(day)
        if version in versions:
            if versions[version] != (day, import_id):
                raise ValueError("同じ版に異なる取込が指定されました")
            continue
        prefix = f"analysis/{day}/foods/{version}/{import_id}/"
        manifest = json.loads(read(prefix + "_SUCCESS.json"))
        if (
            manifest["targetDate"] != day
            or type(manifest["publishedVersionId"]) is not int
            or manifest["publishedVersionId"] != version
            or type(manifest["importId"]) is not int
            or manifest["importId"] != import_id
        ):
            raise ValueError("完了ファイルの対象が一致しません")
        # 外部入力に含まれる任意のパスは開かない。
        files = {item["key"]: item for item in manifest["files"]}
        keys = {name: prefix + name + ".csv.gz" for name in TABLES}
        if len(manifest["files"]) != len(TABLES) or set(files) != set(keys.values()):
            raise ValueError("完了ファイルのキーが一致しません")
        tables = {
            name: _table(name, read(key), files[key], version)
            for name, key in keys.items()
        }
        foods, nutrients = tables["food"], tables["nutrient"]
        if any(
            (row["category_code"],) not in tables["food_category"]
            for row in foods.values()
        ):
            raise ValueError("食品分類がありません")
        amounts = tables["food_nutrition"]
        if len(amounts) != len(foods) * len(nutrients) or any(
            (food,) not in foods or (code,) not in nutrients for food, code in amounts
        ):
            raise ValueError("食品と成分の組み合わせが一致しません")
        versions[version] = (day, import_id)
        results[version] = tables
    return results
