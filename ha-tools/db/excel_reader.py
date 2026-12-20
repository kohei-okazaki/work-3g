"""SQL 生成に使う DB 定義書を検証し、読み取り専用で開く。"""

from collections.abc import Iterator
from contextlib import closing, contextmanager
from io import BytesIO
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZIP_STORED, BadZipFile, ZipFile
from zlib import error as ZlibError

import openpyxl
from defusedxml import ElementTree
from defusedxml.common import DefusedXmlException
from openpyxl.xml.constants import (
    ARC_CONTENT_TYPES,
    ARC_ROOT_RELS,
    ARC_WORKBOOK,
    ARC_WORKBOOK_RELS,
    CONTYPES_NS,
    VBA,
    XLSM,
    XLSX,
    XLTM,
    XLTX,
)

import const


def _check_manifest(content: bytes) -> None:
    """拡張子だけを変更したマクロ有効ブックやテンプレートも拒否する。"""
    manifest = ElementTree.fromstring(content, forbid_dtd=True)
    workbook = manifest.find(f"{{{CONTYPES_NS}}}Override[@PartName='/{ARC_WORKBOOK}']")
    if (
        workbook is None
        or workbook.get("ContentType") != XLSX
        or any(part.get("ContentType") in (XLSM, XLTM, XLTX, VBA) for part in manifest)
    ):
        raise ValueError("DB 定義書には通常の .xlsx ブックを指定してください")


def _copy_checked_parts(archive: ZipFile, checked: ZipFile) -> None:
    """展開サイズと XML を検査し、検査済みの内容だけをメモリ上の ZIP に移す。"""
    parts = archive.infolist()
    if sum(part.file_size for part in parts) > const.MAX_EXCEL_UNCOMPRESSED_BYTES:
        raise ValueError("DB 定義書の展開後の合計サイズが上限を超えています")

    names = set(archive.namelist())
    required = {ARC_CONTENT_TYPES, ARC_ROOT_RELS, ARC_WORKBOOK, ARC_WORKBOOK_RELS}
    if (
        len(names) != len(parts)
        or not required <= names
        or any(name.lower() == "xl/vbaproject.bin" for name in names)
    ):
        raise ValueError("DB 定義書の .xlsx ファイル構成が不正です")

    for part in parts:
        if part.flag_bits & 1 or part.compress_type not in (ZIP_STORED, ZIP_DEFLATED):
            raise ValueError("暗号化または未対応の圧縮形式の .xlsx は読み込めません")

        # openpyxl にはサイズを制限して読み出した内容だけを非圧縮で渡す。
        with archive.open(part) as source:
            content = source.read(part.file_size + 1)
        if len(content) != part.file_size:
            raise ValueError("DB 定義書の .xlsx 内のサイズが不正です")

        if part.filename == ARC_CONTENT_TYPES:
            _check_manifest(content)
        elif part.filename.lower().endswith((".xml", ".rels")):
            # read_only で遅延読み込みされるシートも、SQL 出力前に検査する。
            for _, element in ElementTree.iterparse(BytesIO(content), forbid_dtd=True):
                element.clear()
        checked.writestr(part.filename, content)


@contextmanager
def open_workbook(excel_path: str) -> Iterator[openpyxl.Workbook]:
    """DB 定義書を検証して開き、行の読み込み中に例外が発生しても閉じる。"""
    if not openpyxl.DEFUSEDXML:
        raise RuntimeError("openpyxl の defusedxml が無効です")

    path = Path(excel_path)
    if path.suffix.lower() != ".xlsx":
        raise ValueError("DB 定義書の拡張子は .xlsx にしてください")
    with path.open("rb") as source:
        content = source.read(const.MAX_EXCEL_BYTES + 1)
    if len(content) > const.MAX_EXCEL_BYTES:
        raise ValueError("DB 定義書のファイルサイズが上限を超えています")

    with BytesIO() as checked:
        try:
            with ZipFile(BytesIO(content)) as archive, ZipFile(checked, "w") as output:
                _copy_checked_parts(archive, output)
            checked.seek(0)
            workbook = openpyxl.load_workbook(
                checked, data_only=True, read_only=True, keep_links=False
            )
        # 元の例外に含まれる XML の識別子や ZIP 内の名前を端末に出力しない。
        except (DefusedXmlException, ElementTree.ParseError):
            raise ValueError("DB 定義書の XML が不正です") from None
        except (BadZipFile, ZlibError, EOFError, LookupError, OSError):
            raise ValueError("DB 定義書が有効な .xlsx ファイルではありません") from None

        with closing(workbook):
            yield workbook
