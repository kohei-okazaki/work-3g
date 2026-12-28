"""合成した圧縮 CSV で4表の整合性、版別の一意性と列の復元を検証する。"""

import gzip
import unittest

from nutrition import load_releases


class NutritionTest(unittest.TestCase):
    def setUp(self):
        self.target = ("20261222", 7, 41)
        self.prefix = "analysis/20261222/"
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

    def prepare(self, version=7):
        for name, csv_text in self.rows.items():
            key = self.prefix + name + ".csv.gz"
            csv_text = csv_text.replace("\n7,", f"\n{version},")
            content = gzip.compress(csv_text.encode("utf-8"))
            self.files[key] = content

    def test_same_day_overwrites_the_same_keys(self):
        keys = set(self.files)
        self.prepare(8)
        self.assertEqual(set(self.files), keys)
        tables = load_releases(self.files.__getitem__, [("20261222", 8, 42)])
        self.assertEqual(tables[8]["food"][("01039",)]["version_id"], "8")
        with self.assertRaises(ValueError):
            load_releases(self.files.__getitem__, [self.target])

    def test_rejects_partial_overwrite(self):
        previous = self.files.copy()
        self.prepare(8)
        previous[self.prefix + "food.csv.gz"] = self.files[self.prefix + "food.csv.gz"]
        for target in (self.target, ("20261222", 8, 42)):
            with self.subTest(target=target), self.assertRaises(ValueError):
                load_releases(previous.__getitem__, [target])

    def test_stops_on_csv_access_denied(self):
        reads = []

        def read(key):
            reads.append(key)
            raise PermissionError

        with self.assertRaises(PermissionError):
            load_releases(read, [self.target])
        self.assertEqual(reads, [self.prefix + "food_category.csv.gz"])

    def test_same_version_is_read_once(self):
        reads = []

        def read(key):
            reads.append(key)
            return self.files[key]

        versions = load_releases(read, [self.target, self.target])
        expected = [self.prefix + name + ".csv.gz" for name in self.rows]
        self.assertCountEqual(reads, expected)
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

    def test_checks_each_day_of_unchanged_release(self):
        tomorrow = ("20261223", 7, 41)
        with self.assertRaises(KeyError):
            load_releases(self.files.__getitem__, [self.target, tomorrow])
        self.prefix = "analysis/20261223/"
        self.prepare()
        versions = load_releases(self.files.__getitem__, [self.target, tomorrow])
        self.assertEqual(list(versions), [7])
        self.rows["food"] = self.rows["food"].replace("試験", "不一致")
        self.prepare()
        with self.assertRaises(ValueError):
            load_releases(self.files.__getitem__, [self.target, tomorrow])

    def test_requires_complete_and_matching_files(self):
        for key in self.files:
            with self.subTest(key=key), self.assertRaises(KeyError):
                load_releases(
                    {k: v for k, v in self.files.items() if k != key}.__getitem__,
                    [self.target],
                )
        self.files[self.prefix + "food.csv.gz"] += b"extra"
        with self.assertRaises(gzip.BadGzipFile):
            load_releases(self.files.__getitem__, [self.target])

    def test_rejects_empty_tables_and_missing_amounts(self):
        original = self.files.copy()
        for name, text in self.rows.items():
            with self.subTest(name=name), self.assertRaises(ValueError):
                files = original.copy()
                files[self.prefix + name + ".csv.gz"] = gzip.compress(
                    (text.splitlines()[0] + "\n").encode()
                )
                load_releases(files.__getitem__, [self.target])

        self.rows["nutrient"] += "7,FE,鉄,mg,1,2\n"
        self.prepare()
        with self.assertRaises(ValueError):
            load_releases(self.files.__getitem__, [self.target])

    def test_rejects_invalid_identifiers_before_read(self):
        for target in (("20260229", 7, 41), ("../", 7, 41), ("20261222", 7, True)):
            with self.subTest(target=target), self.assertRaises(ValueError):
                load_releases(self.fail, [target])
        with self.assertRaises(ValueError):
            load_releases(self.files.__getitem__, [("20261222", 8, 41)])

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

    def test_rejects_other_version_or_unrelated_food(self):
        original = self.rows["food_nutrition"]
        for change in ("8,01039", "7,02000"):
            self.rows["food_nutrition"] = original.replace("7,01039", change)
            self.prepare()
            with self.assertRaises(ValueError):
                load_releases(self.files.__getitem__, [self.target])
