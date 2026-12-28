"""3.13 の圧縮 CSV 4表から対象日の食品マスタを読み込む。月次の Glue テーブルとは分離する。"""

import csv
import gzip
import io
import re
from collections.abc import Callable, Iterable
from datetime import date

# 列名と先頭の主キーの列数。番号・単位・特殊値は文字列のまま扱う。
TABLES = {
    "food_category": ("category_code,category_name", 1),
    "food": (
        "food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks",
        1,
    ),
    "nutrient": (
        "nutrient_code,nutrient_name,unit,display_scale,display_order",
        1,
    ),
    "food_nutrition": (
        "food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used",
        2,
    ),
}
Table = dict[tuple[str, ...], dict[str, str]]


def _table(name: str, content: bytes) -> Table:
    """引用符内の改行を保持して各行の列構成・主キーを照合する。"""
    header, key_size = TABLES[name]
    columns = header.split(",")
    rows = {}
    with gzip.open(io.BytesIO(content), "rt", encoding="utf-8", newline="") as stream:
        reader = csv.reader(stream, strict=True)
        if next(reader, None) != columns:
            raise ValueError("列定義が一致しません")
        for row in reader:
            if len(row) != len(columns):
                raise ValueError("列数が一致しません")
            key = tuple(row[:key_size])
            if not all(field.strip() for field in key) or key in rows:
                raise ValueError("主キーの欠落または重複です")
            rows[key] = dict(zip(columns, row, strict=True))
    if not rows:
        raise ValueError("データ行がありません")
    return rows


def load_daily(
    read: Callable[[str], bytes], targets: Iterable[str]
) -> dict[str, dict[str, Table]]:
    """対象日単位で4表の件数、主キーと参照先を確認する。"""
    results = {}
    for day in targets:
        if not isinstance(day, str) or not re.fullmatch(r"[1-9][0-9]{7}", day):
            raise ValueError("処理対象日が不正です")
        date.fromisoformat(day)
        if day in results:
            continue
        prefix = f"analysis/{day}/"
        tables = {
            name: _table(name, read(prefix + name + ".csv.gz")) for name in TABLES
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
        if len({row["category_code"] for row in foods.values()}) != len(
            tables["food_category"]
        ):
            raise ValueError("食品に対応しない食品群があります")
        orders = set()
        for row in nutrients.values():
            order = row["display_order"]
            if (
                not row["unit"].strip()
                or not re.fullmatch(r"[1-9][0-9]*", order)
                or order in orders
            ):
                raise ValueError("成分の単位または表示順が不正です")
            orders.add(order)
        results[day] = tables
    return results
