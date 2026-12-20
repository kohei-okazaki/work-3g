from jinja2 import Environment, FileSystemLoader

from excel_reader import open_workbook

"""
自動生成共通モジュール
"""


def get_template(template_file_name: str):
    """指定された Jinja2 テンプレートを取得する。

    Args:
        template_file_name: templates ディレクトリ内のテンプレートファイル名。

    Returns:
        読み込んだ Jinja2 の Template オブジェクト。
    """

    # Jinja2環境設定
    env = Environment(loader=FileSystemLoader("templates"), autoescape=False)

    # テンプレートファイルを取得
    return env.get_template(template_file_name)


def get_sheet_names(excel_path: str) -> list[str]:
    """Excel ファイルからシート名の一覧を取得する。

    Args:
        excel_path: 読み込む Excel ファイルのパス。

    Returns:
        ブック内の順序で並んだシート名のリスト。

    Raises:
        ValueError: 定義書の形式またはサイズが読み込み条件を満たさない場合。
        RuntimeError: openpyxl の defusedxml が無効な場合。
    """

    with open_workbook(excel_path) as workbook:
        return workbook.sheetnames


def read_rows(
    excel_path: str,
    sheet_name: str,
    ignore_header: bool = False,
) -> list[tuple[object, ...]]:
    """指定された Excel シートから空行を除いて行データを読み込む。

    Args:
        excel_path: 読み込む Excel ファイルのパス。
        sheet_name: 読み込むシートの名前。
        ignore_header: True の場合は先頭行を除外する。既定値は False。

    Returns:
        各行のセル値をタプルとして格納したリスト。

    Raises:
        ValueError: 定義書が読み込み条件を満たさないか、指定されたシートが存在しない場合。
        RuntimeError: openpyxl の defusedxml が無効な場合。
    """

    with open_workbook(excel_path) as workbook:
        if sheet_name not in workbook.sheetnames:
            raise ValueError("{}シートが存在しません".format(sheet_name))

        worksheet = workbook[sheet_name]
        min_row = 2 if ignore_header else 1
        return [
            row
            for row in worksheet.iter_rows(min_row=min_row, values_only=True)
            if any(cell is not None for cell in row)
        ]
