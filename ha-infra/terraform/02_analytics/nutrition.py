"""3.13 の圧縮 CSV 4表から指定した版の食品マスタを読み込む。月次の Glue テーブルとは分離する。"""

import csv
import gzip
import io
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


def _table(name: str, content: bytes, version: int) -> Table:
    """引用符内の改行を保持して各行の列構成・版・主キーを照合する。"""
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
    if not rows:
        raise ValueError("データ行がありません")
    return rows


def load_releases(
    read: Callable[[str], bytes], targets: Iterable[tuple[str, int, int]]
) -> dict[int, dict[str, Table]]:
    """指定した版の4表だけを返す。取込 ID は同じ版の重複指定の照合に使う。"""
    imports = {}
    checked = set()
    results = {}
    for day, version, import_id in targets:
        if not re.fullmatch(r"[1-9][0-9]{7}", day) or not all(
            type(value) is int and value > 0 for value in (version, import_id)
        ):
            raise ValueError("処理対象日または ID が不正です")
        date.fromisoformat(day)
        if imports.setdefault(version, import_id) != import_id:
            raise ValueError("同じ版に異なる取込が指定されました")
        if (day, version) in checked:
            continue
        prefix = f"analysis/{day}/"
        tables = {
            name: _table(name, read(prefix + name + ".csv.gz"), version)
            for name in TABLES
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
        if results.setdefault(version, tables) != tables:
            raise ValueError("同じ版の日別ファイルの内容が一致しません")
        checked.add((day, version))
    return results
