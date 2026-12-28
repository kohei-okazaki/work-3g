"""DB 定義書の読み込みと SQL 生成の回帰テスト。"""

import sys
import tempfile
import traceback
import unittest
from contextlib import chdir
from pathlib import Path
from unittest.mock import patch
from zipfile import ZIP_BZIP2, ZIP_DEFLATED, ZipExtFile, ZipFile

import openpyxl
from openpyxl.xml.constants import XLSM, XLSX

DB_DIR = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(DB_DIR))

import const  # noqa: E402
import main  # noqa: E402
import utils  # noqa: E402


class ExcelReaderTest(unittest.TestCase):
    def setUp(self):
        folder = Path(self.enterContext(tempfile.TemporaryDirectory()))
        self.path = folder / "DB.xlsx"
        self.output = folder / "sql"
        self.enterContext(chdir(DB_DIR))
        self.enterContext(
            patch.multiple(
                const,
                EXCEL_PATH=str(self.path),
                DDL_OUTPUT_PATH=str(self.output),
                DML_OUTPUT_PATH=str(self.output),
                DEF_OUTPUT_PATH=str(self.output),
                DROP_OUTPUT_PATH=str(self.output),
            )
        )
        book = openpyxl.Workbook()
        definitions = book.active
        definitions.title = const.DDL_SHEET_NAME
        definitions.append(["header"])
        definitions.append(
            ["Sample", "SAMPLE", "1", None, None, "1", "Id", "ID", "INT", None, None]
        )
        data = book.create_sheet("SAMPLE_DATA")
        data.append(["ID"])
        data.append([None])
        data.append([1])
        book.save(self.path)
        book.close()

    def replace_part(self, name, original, replacement):
        with ZipFile(self.path) as archive:
            parts = {part: archive.read(part) for part in archive.namelist()}
        self.assertIn(original, parts[name])
        parts[name] = parts[name].replace(original, replacement, 1)
        with ZipFile(self.path, "w", ZIP_DEFLATED) as archive:
            for part, content in parts.items():
                archive.writestr(part, content)

    def assert_rejected(self, message):
        with patch.object(openpyxl, "load_workbook") as load:
            with self.assertRaisesRegex(ValueError, message):
                utils.get_sheet_names(str(self.path))
            with self.assertRaisesRegex(ValueError, message):
                utils.read_rows(str(self.path), const.DDL_SHEET_NAME)
            load.assert_not_called()

    def test_generates_ddl_and_dml(self):
        main.execute()
        self.assertEqual(
            "-- Sample\nCREATE TABLE IF NOT EXISTS SAMPLE (\n"
            "  -- Id\n  ID INT NOT NULL PRIMARY KEY COMMENT 'Id'\n);",
            (self.output / "SAMPLE.sql").read_text(encoding="utf-8"),
        )
        self.assertEqual(
            "INSERT INTO SAMPLE_DATA (ID) VALUES (1);\n",
            (self.output / "SAMPLE_DATA.sql").read_text(encoding="utf-8"),
        )

    def test_accepts_size_limits_and_skips_header_and_empty_rows(self):
        with ZipFile(self.path) as archive:
            total = sum(part.file_size for part in archive.infolist())
        with patch.multiple(
            const,
            MAX_EXCEL_BYTES=self.path.stat().st_size,
            MAX_EXCEL_UNCOMPRESSED_BYTES=total,
        ):
            self.assertEqual(
                ["TABLE_LIST", "SAMPLE_DATA"], utils.get_sheet_names(str(self.path))
            )
            self.assertEqual(
                [(1,)],
                utils.read_rows(str(self.path), "SAMPLE_DATA", ignore_header=True),
            )

    def test_rejects_oversized_file_before_loading(self):
        with patch.object(const, "MAX_EXCEL_BYTES", self.path.stat().st_size - 1):
            self.assert_rejected("ファイルサイズ")

    def test_limits_total_size_across_zip_members(self):
        with ZipFile(self.path) as archive:
            total = sum(part.file_size for part in archive.infolist())
        with patch.object(const, "MAX_EXCEL_UNCOMPRESSED_BYTES", total - 1):
            self.assert_rejected("展開後")

    def test_rejects_other_extensions_even_for_valid_workbooks(self):
        self.path = self.path.rename(self.path.with_suffix(".xlsm"))
        self.assert_rejected(r"\.xlsx")

    def test_rejects_macro_workbook_disguised_as_xlsx(self):
        self.replace_part("[Content_Types].xml", XLSX.encode(), XLSM.encode())
        self.assert_rejected(r"\.xlsx")

    def test_rejects_embedded_vba_project(self):
        with ZipFile(self.path, "a") as archive:
            archive.writestr("xl/vbaProject.bin", b"sample")
        self.assert_rejected(r"\.xlsx")

    def test_rejects_corrupt_and_non_excel_archives(self):
        self.path.write_bytes(b"not a zip file")
        self.assert_rejected(r"\.xlsx")
        with ZipFile(self.path, "w") as archive:
            archive.writestr("sample.txt", b"sample")
        self.assert_rejected(r"\.xlsx")

    def test_rejects_unsupported_zip_compression(self):
        with ZipFile(self.path, "a") as archive:
            archive.writestr("sample.bin", b"sample", compress_type=ZIP_BZIP2)
        self.assert_rejected("圧縮形式")

    def test_rejects_short_read_of_zip_member(self):
        with patch.object(ZipExtFile, "read", return_value=b""):
            self.assert_rejected("サイズ")

    def test_rejects_entity_declarations(self):
        self.replace_part(
            "xl/workbook.xml",
            b"<workbook ",
            b'<!DOCTYPE workbook [<!ENTITY sample "test">]><workbook ',
        )
        self.assert_rejected("XML")

    def test_error_does_not_expose_xml_identifiers(self):
        self.replace_part(
            "xl/workbook.xml",
            b"<workbook ",
            b'<!DOCTYPE workbook SYSTEM "urn:sample:private"><workbook ',
        )
        with self.assertRaisesRegex(ValueError, "XML") as caught:
            utils.get_sheet_names(str(self.path))
        message = "".join(traceback.format_exception(caught.exception))
        self.assertNotIn("urn:sample:private", message)

    def test_malformed_later_sheet_does_not_overwrite_sql(self):
        self.replace_part("xl/worksheets/sheet2.xml", b"</worksheet>", b"")
        self.output.mkdir()
        original = self.output / "SAMPLE.sql"
        original.write_bytes(b"existing SQL")
        with self.assertRaisesRegex(ValueError, "XML"):
            main.execute()
        self.assertEqual([original], list(self.output.iterdir()))
        self.assertEqual(b"existing SQL", original.read_bytes())

    def test_closes_workbook_when_sheet_is_missing(self):
        with patch.object(openpyxl, "load_workbook") as load:
            with self.assertRaisesRegex(ValueError, "シートが存在しません"):
                utils.read_rows(str(self.path), "MISSING")
            load.return_value.close.assert_called_once_with()


class TableDefinitionTest(unittest.TestCase):
    def test_food_import_columns_match_ddl(self):
        db = DB_DIR.parents[1] / "ha-docs" / "db"
        rows = utils.read_rows(str(db / "DB.xlsx"), const.DDL_SHEET_NAME, True)
        columns = [(row[7], row[6]) for row in rows if row[1] == "FOOD_IMPORT_HISTORY"]
        ddl = (db / "ddl" / "FOOD_IMPORT_HISTORY.sql").read_text(encoding="utf-8")
        definitions = [
            (line.split()[0], line.split(" COMMENT '")[1].split("'")[0])
            for line in ddl.splitlines()
            if " COMMENT '" in line
        ]
        self.assertTrue(columns)
        self.assertEqual(definitions, columns)
