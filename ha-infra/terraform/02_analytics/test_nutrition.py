"""合成した圧縮 CSV で4表の整合性、日別の一意性と列の復元を検証する。"""

import gzip
import unittest

from nutrition import load_daily


class NutritionTest(unittest.TestCase):
    def setUp(self):
        self.target = "20261222"
        self.prefix = "analysis/20261222/"
        self.files = {}
        self.rows = {
            "food_category": "category_code,category_name\n01,穀類\n",
            "food": (
                "food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks\n"
                '01039,001,01,"試験,食品",,100,,"注記\n""次行"""\n'
            ),
            "nutrient": "nutrient_code,nutrient_name,unit,display_scale,display_order\nFIB-,成分,g,1,1\n",
            "food_nutrition": (
                "food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used\n"
                "01039,FIB-,1.3000,ESTIMATED,(1.3),,0\n"
            ),
        }
        self.prepare()

    def prepare(self):
        for name, csv_text in self.rows.items():
            key = self.prefix + name + ".csv.gz"
            content = gzip.compress(csv_text.encode("utf-8"))
            self.files[key] = content

    def test_same_day_overwrites_the_same_keys(self):
        keys = set(self.files)
        self.rows["food"] = self.rows["food"].replace("試験", "訂正")
        self.prepare()
        self.assertEqual(set(self.files), keys)
        tables = load_daily(self.files.__getitem__, [self.target])
        self.assertEqual(
            tables[self.target]["food"][("01039",)]["food_name"], "訂正,食品"
        )

    def test_rejects_partial_overwrite_and_old_format(self):
        previous = self.files.copy()
        self.rows["food"] = self.rows["food"].replace("01039", "01040")
        self.prepare()
        previous[self.prefix + "food.csv.gz"] = self.files[self.prefix + "food.csv.gz"]
        with self.assertRaises(ValueError):
            load_daily(previous.__getitem__, [self.target])
        self.rows["food"] = "version_id," + self.rows["food"].replace(
            "01040,", "7,01039,"
        )
        self.prepare()
        with self.assertRaises(ValueError):
            load_daily(self.files.__getitem__, [self.target])

    def test_stops_on_csv_access_denied(self):
        reads = []

        def read(key):
            reads.append(key)
            raise PermissionError

        with self.assertRaises(PermissionError):
            load_daily(read, [self.target])
        self.assertEqual(reads, [self.prefix + "food_category.csv.gz"])

    def test_same_date_is_read_once(self):
        reads = []

        def read(key):
            reads.append(key)
            return self.files[key]

        days = load_daily(read, [self.target, self.target])
        expected = [self.prefix + name + ".csv.gz" for name in self.rows]
        self.assertCountEqual(reads, expected)
        self.assertEqual(list(days), [self.target])
        tables = days[self.target]
        self.assertEqual(tables["food"][("01039",)]["remarks"], '注記\n"次行"')
        amount = tables["food_nutrition"][("01039", "FIB-")]
        self.assertEqual(
            (amount["value_status"], amount["amount"]), ("ESTIMATED", "1.3000")
        )
        self.assertEqual(tables["nutrient"][("FIB-",)]["unit"], "g")

    def test_checks_each_day_of_unchanged_files(self):
        tomorrow = "20261223"
        with self.assertRaises(KeyError):
            load_daily(self.files.__getitem__, [self.target, tomorrow])
        self.prefix = "analysis/20261223/"
        self.prepare()
        days = load_daily(self.files.__getitem__, [self.target, tomorrow])
        self.assertEqual(list(days), [self.target, tomorrow])
        self.assertEqual(days[self.target], days[tomorrow])
        self.rows["food"] = self.rows["food"].replace("試験", "変更")
        self.prepare()
        days = load_daily(self.files.__getitem__, [self.target, tomorrow])
        self.assertNotEqual(days[self.target], days[tomorrow])

    def test_requires_complete_and_matching_files(self):
        for key in self.files:
            with self.subTest(key=key), self.assertRaises(KeyError):
                load_daily(
                    {k: v for k, v in self.files.items() if k != key}.__getitem__,
                    [self.target],
                )
        self.files[self.prefix + "food.csv.gz"] += b"extra"
        with self.assertRaises(gzip.BadGzipFile):
            load_daily(self.files.__getitem__, [self.target])

    def test_rejects_empty_tables_and_missing_amounts(self):
        original = self.files.copy()
        for name, text in self.rows.items():
            with self.subTest(name=name), self.assertRaises(ValueError):
                files = original.copy()
                files[self.prefix + name + ".csv.gz"] = gzip.compress(
                    (text.splitlines()[0] + "\n").encode()
                )
                load_daily(files.__getitem__, [self.target])

        self.rows["nutrient"] += "FE,鉄,mg,1,2\n"
        self.prepare()
        with self.assertRaises(ValueError):
            load_daily(self.files.__getitem__, [self.target])

    def test_rejects_invalid_identifiers_before_read(self):
        for target in ("20260229", "../", ("20261222", 7, 41), 20261222):
            with self.subTest(target=target), self.assertRaises(ValueError):
                load_daily(self.fail, [target])

    def test_rejects_unknown_category_duplicate_key_and_wrong_header(self):
        original = self.rows["food_category"]
        for change in (
            original.replace("01", "02"),
            original + "01,重複\n",
            original.replace("category_name", "unknown"),
        ):
            self.rows["food_category"] = change
            self.prepare()
            with self.assertRaises(ValueError):
                load_daily(self.files.__getitem__, [self.target])

    def test_rejects_wrong_column_count_or_unrelated_food(self):
        original = self.rows["food_nutrition"]
        for change in ("8,01039", "02000"):
            self.rows["food_nutrition"] = original.replace("01039", change)
            self.prepare()
            with self.assertRaises(ValueError):
                load_daily(self.files.__getitem__, [self.target])

    def test_rejects_unreferenced_category_and_invalid_nutrient(self):
        for name, change in (
            ("food_category", self.rows["food_category"] + "02,追加群\n"),
            ("nutrient", self.rows["nutrient"].replace(",g,", ",,")),
            ("nutrient", self.rows["nutrient"].replace(",1,1", ",1,0")),
        ):
            with self.subTest(change=change):
                self.prepare()
                self.files[self.prefix + name + ".csv.gz"] = gzip.compress(
                    change.encode("utf-8")
                )
                with self.assertRaises(ValueError):
                    load_daily(self.files.__getitem__, [self.target])
