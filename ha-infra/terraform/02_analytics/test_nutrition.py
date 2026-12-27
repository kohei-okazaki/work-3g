"""合成した CSV で完了判定、版別の一意性と列の復元を検証する。"""

import gzip
import hashlib
import json
import unittest

from nutrition import load_releases


class NutritionTest(unittest.TestCase):
    def setUp(self):
        self.target = ("20261222", 7, 41)
        self.prefix = "analysis/20261222/foods/7/41/"
        self.marker = self.prefix + "_SUCCESS.json"
        self.files = {}
        self.rows = {
            "food_category": "version_id,category_code,category_name\n7,01,穀類\n",
            "food": (
                "version_id,food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks\n"
                '7,01039,001,01,"試験,食品",,100,,"注記\n""次行"""\n'
            ),
            "nutrient": "version_id,nutrient_code,nutrient_name,unit,display_scale,display_order\n7,FIB-,成分,g,1,1\n",
            "food_nutrition": (
                "version_id,food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used\n"
                "7,01039,FIB-,1.3000,ESTIMATED,(1.3),,0\n"
            ),
        }
        self.prepare()

    def prepare(self):
        files = []
        for name, csv_text in self.rows.items():
            key = self.prefix + name + ".csv.gz"
            content = gzip.compress(csv_text.encode("utf-8"))
            self.files[key] = content
            files.append(
                dict(key=key, rows=1, sha256=hashlib.sha256(content).hexdigest())
            )
        manifest = dict(
            importId=41, publishedVersionId=7, targetDate="20261222", files=files
        )
        self.files[self.marker] = json.dumps(manifest).encode()

    def test_same_version_is_read_once(self):
        reads = []

        def read(key):
            reads.append(key)
            return self.files[key]

        versions = load_releases(read, [self.target, self.target])
        self.assertEqual(reads[0], self.marker)
        self.assertEqual(len(reads), 5)
        self.assertEqual(list(versions), [7])
        tables = versions[7]
        self.assertEqual(tables["food"][("01039",)]["remarks"], '注記\n"次行"')
        amount = tables["food_nutrition"][("01039", "FIB-")]
        self.assertEqual(
            (amount["value_status"], amount["amount"]), ("ESTIMATED", "1.3000")
        )
        self.assertEqual(tables["nutrient"][("FIB-",)]["unit"], "g")
        with self.assertRaises(ValueError):
            load_releases(read, [self.target, ("20261222", 7, 42)])

    def test_requires_complete_and_matching_files(self):
        for key in self.files:
            with self.subTest(key=key), self.assertRaises(KeyError):
                load_releases(
                    {k: v for k, v in self.files.items() if k != key}.__getitem__,
                    [self.target],
                )
        self.files[self.prefix + "food.csv.gz"] += b"extra"
        with self.assertRaises(ValueError):
            load_releases(self.files.__getitem__, [self.target])

    def test_rejects_inconsistent_manifest(self):
        original = self.files[self.marker]
        for change in ({"rows": 2}, {"key": "../food.csv.gz"}):
            manifest = json.loads(original)
            manifest["files"][0].update(change)
            self.files[self.marker] = json.dumps(manifest).encode()
            with self.assertRaises(ValueError):
                load_releases(self.files.__getitem__, [self.target])

    def test_rejects_invalid_identifiers_before_read(self):
        for target in (("20260229", 7, 41), ("../", 7, 41), ("20261222", 7, True)):
            with self.subTest(target=target), self.assertRaises(ValueError):
                load_releases(self.fail, [target])
        manifest = json.loads(self.files[self.marker])
        manifest["publishedVersionId"] = 8
        self.files[self.marker] = json.dumps(manifest).encode()
        with self.assertRaises(ValueError):
            load_releases(self.files.__getitem__, [self.target])

    def test_rejects_unknown_category_duplicate_key_and_wrong_header(self):
        original = self.rows["food_category"]
        for change in (
            original.replace("7,01", "7,02"),
            original + "7,01,重複\n",
            original.replace("category_name", "unknown"),
        ):
            self.rows["food_category"] = change
            self.prepare()
            with self.assertRaises(ValueError):
                load_releases(self.files.__getitem__, [self.target])

    def test_rejects_other_version_or_unrelated_food_even_with_matching_digest(self):
        original = self.rows["food_nutrition"]
        for change in ("8,01039", "7,02000"):
            self.rows["food_nutrition"] = original.replace("7,01039", change)
            self.prepare()
            with self.assertRaises(ValueError):
                load_releases(self.files.__getitem__, [self.target])
