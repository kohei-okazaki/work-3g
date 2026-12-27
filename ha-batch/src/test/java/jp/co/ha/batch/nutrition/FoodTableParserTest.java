package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import jp.co.ha.batch.nutrition.FoodTableParser.Result;
import jp.co.ha.business.food.dto.FoodImportCheck;

/**
 * 合成した小さな本表を使い、外部接続なしで版の照合と変換を検証する。
 *
 * @version 1.0.0
 */
public class FoodTableParserTest {

    /** 2食品の全106明細に対する独立した期待件数 */
    private static final Map<String, Long> STATUSES = Map.of(
            "VALUE", 3L, "ESTIMATED", 1L, "ZERO", 98L, "ESTIMATED_ZERO", 1L,
            "TRACE", 1L, "ESTIMATED_TRACE", 1L, "UNMEASURED", 1L);

    /**
     * 同じ成分を別食品に使い、原文、数値誤差、単位、状態と除外行を確認する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void convertsWholeTableOnly() throws Exception {
        var result = parse(sheet -> sheet.createRow(14).createCell(64).setBlank());
        assertEquals(List.of(), result.errors());
        assertEquals(2, result.readCount());
        assertEquals(13, result.excludedCount());
        assertEquals(0, result.errorCount());
        var chunk = result.chunk();
        assertEquals(1, chunk.categories().size());
        assertEquals("穀類", chunk.categories().getFirst().categoryName());
        assertEquals(53, chunk.nutrients().size());
        assertEquals(106, chunk.values().size());
        assertEquals("μg", result.check().units().get("ID"));
        assertEquals("kcal", result.check().units().get("ENERC_KCAL"));
        var food = chunk.foods().getFirst();
        assertEquals(42L, food.versionId());
        assertEquals("01001", food.foodNo());
        assertEquals("01", food.categoryCode());
        assertEquals("0001-1", food.indexNo());
        assertEquals("食品Ａ　　生 ", food.foodName());
        assertEquals("食品A 生", food.searchName());
        assertEquals("生", food.cookingState());
        assertEquals(new BigDecimal("100"), food.baseWeightG());
        assertEquals("注記\n次行", food.remarks());
        assertNull(chunk.foods().getLast().cookingState());
        assertNull(chunk.foods().getLast().remarks());
        assertEquals(STATUSES, result.check().statusCounts());
        assertEquals(2, chunk.values().stream().filter(v -> v.energyUsed()).count());
        assertTrue(chunk.values().stream().anyMatch(v -> v.foodNo().equals("01002")
                && v.nutrientCode().equals("CHOAVLDF-") && v.energyUsed()));
        var fiber = chunk.values().stream().filter(v -> v.nutrientCode().equals("FIB-"))
                .findFirst().orElseThrow();
        assertEquals("(1.3)", fiber.rawValue());
        assertEquals("ESTIMATED", fiber.valueStatus());
        assertEquals(new BigDecimal("1.3"), fiber.amount());
        assertTrue(chunk.values().stream().anyMatch(v -> v.nutrientCode().equals("POLYL")
                && v.valueStatus().equals("UNMEASURED") && v.amount() == null));
        assertTrue(chunk.values().stream().anyMatch(v -> v.nutrientCode().equals("CHOCDF-")
                && new BigDecimal("64.9").equals(v.amount())));
    }

    /**
     * 合成版だけを承認し、同じ入力の本番定義での拒否も確認する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void rejectsUnapprovedOrCorruptBytesAndClosesInput() throws Exception {
        var parser = new FoodTableParser();
        var input = new TestInput(book(sheet -> cell(sheet, "B14").setCellValue("01003")));
        assertFalse(parser.parse(input, 42L).errors().isEmpty());
        assertTrue(input.closed);
        byte[] corrupt = { 'P', 'K', 3, 4, 1, 2, 3, 4 };
        var failed = read(corrupt, STATUSES);
        assertNull(failed.chunk());
        assertEquals(0, failed.errorCount());
        assertEquals(0, failed.errors().getFirst().row());
        assertFalse(read(new byte[0], STATUSES).errors().isEmpty());
        assertFalse(read(new byte[1_973_403], STATUSES).errors().isEmpty());
        var failedRead = parser.parse(new java.io.InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("入力元の内部情報");
            }
        }, 42L);
        assertEquals("入力", failedRead.errors().getFirst().field());
        assertFalse(failedRead.errors().toString().contains("内部情報"));
    }

    /**
     * シート欠落、単位、複数段の見出し、成分の重複、列ずれ、結合を区別する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void checksStructure() throws Exception {
        var missing = parse(sheet -> sheet.getWorkbook().removeSheetAt(0));
        assertEquals("表全体", missing.errors().getFirst().sheet());
        var missingGroup = parse(sheet -> sheet.getWorkbook().removeSheetAt(1));
        assertEquals("1穀類", missingGroup.errors().getFirst().sheet());
        assertNull(parse(sheet -> sheet.getWorkbook().setSheetName(1, "別表")).chunk());
        var wrongUnit = parse(sheet -> cell(sheet, "H11").setCellValue("mg"));
        assertLocation(wrongUnit, "H", 11);
        assertEquals("単位", wrongUnit.errors().getFirst().field());
        assertLocation(parse(sheet -> cell(sheet, "N5").setCellValue("単糖")), "N", 5);
        assertLocation(parse(sheet -> cell(sheet, "J12").setCellValue("PROTCAA")), "J", 12);
        assertLocation(parse(sheet -> cell(sheet, "F12").setCellValue("ENERGY")), "F", 12);
        assertLocation(parse(sheet -> cell(sheet, "BJ1").setBlank()), "BJ", 1);
        assertLocation(parse(sheet -> sheet.addMergedRegion(CellRangeAddress.valueOf("A13:B13"))), "A", 13);
        assertFalse(parse(sheet -> sheet.removeMergedRegion(0)).errors().isEmpty());
        assertLocation(parse(sheet -> cell(sheet, "R12").setCellValue("追加列")), "R", 12);
    }

    /**
     * 同じ行の複数の誤りは1行とし、別食品の同じ成分は重複に数えない。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void reportsInvalidRowsWithoutReturningPartialData() throws Exception {
        var result = parse(sheet -> {
            cell(sheet, "B14").setCellValue("01001");
            cell(sheet, "H13").setCellValue("不明な記号");
            cell(sheet, "S13").setBlank();
            cell(sheet, "AG13").setCellValue("ずれ");
        });
        assertNull(result.chunk());
        assertEquals(2, result.readCount());
        assertEquals(2, result.errorCount());
        assertEquals(12, result.excludedCount());
        assertLocation(result, "B", 14);
        assertLocation(result, "S", 13);
        assertLocation(result, "AG", 13);
        assertLocation(result, "H", 13);
        assertTrue(result.errors().stream().anyMatch(e -> "WATER".equals(e.field())
                && e.reason().contains("未知の記号")));
        assertFalse(result.errors().toString().contains("不明な記号"));
    }

    /**
     * 0件、途中の欠落、余分な行や列、群別と状態別の不一致を区別する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void rejectsUnexpectedRangeAndTotals() throws Exception {
        var empty = parse(sheet -> {
            sheet.removeRow(sheet.getRow(13));
            sheet.removeRow(sheet.getRow(12));
        });
        assertEquals(0, empty.readCount());
        assertEquals(0, empty.errorCount());
        assertEquals("食品件数", empty.errors().getFirst().field());
        assertLocation(parse(sheet -> sheet.removeRow(sheet.getRow(12))), "A", 13);
        assertLocation(parse(sheet -> sheet.createRow(12)), "A", 13);
        assertLocation(parse(sheet -> sheet.createRow(14).createCell(1).setCellValue("01003")), "B", 15);
        assertLocation(parse(sheet -> cell(sheet, "BK13").setCellValue(0)), "BK", 13);
        var shortTable = parse(sheet -> sheet.removeRow(sheet.getRow(13)));
        assertEquals("群別件数", shortTable.errors().getFirst().field());
        var mismatch = parse(sheet -> cell(sheet, "G13").setCellValue(0));
        assertEquals("成分件数", mismatch.errors().getFirst().field());
    }

    /**
     * 文字列キー、名称長、廃棄率と想定外の型を検証する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void checksRequiredFieldsAndCellTypes() throws Exception {
        var invalid = parse(sheet -> {
            cell(sheet, "A13").setCellValue("00");
            cell(sheet, "B13").setCellValue(1001);
            cell(sheet, "C13").setCellValue("1234-123456789012");
            cell(sheet, "D13").setCellValue("　");
            cell(sheet, "E13").setCellValue(101);
            cell(sheet, "F13").setCellFormula("1+1");
            cell(sheet, "G13").setCellErrorValue(FormulaError.DIV0.getCode());
            cell(sheet, "H13").setCellValue(true);
            cell(sheet, "BJ13").setCellValue("注".repeat(22000));
            cell(sheet, "A14").setBlank();
            cell(sheet, "B14").setCellValue("02001");
            cell(sheet, "C14").setCellValue("0001-");
            cell(sheet, "D14").setCellValue("品".repeat(257));
            cell(sheet, "E14").setCellValue(0.1);
        });
        for (var col : List.of("A", "B", "C", "D", "E", "F", "G", "H", "BJ")) {
            assertLocation(invalid, col, 13);
        }
        for (var col : List.of("A", "B", "C", "D", "E")) {
            assertLocation(invalid, col, 14);
        }
        assertLocation(parse(sheet -> cell(sheet, "E13").setBlank()), "E", 13);
        assertLocation(parse(sheet -> cell(sheet, "E13").setCellValue("0")), "E", 13);
        assertLocation(parse(sheet -> cell(sheet, "D13").setCellValue("㍍".repeat(150))), "D", 13);
    }

    /**
     * 成分ごとの桁を守り、数値セルだけに格納誤差の許容差を適用する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void checksDecimalPrecisionAndMarks() throws Exception {
        var valid = parse(sheet -> {
            cell(sheet, "E13").setCellValue(100);
            cell(sheet, "G13").setCellValue("99999999");
            ((XSSFCell) cell(sheet, "U13")).getCTCell().setV("64.900000001");
            ((XSSFCell) cell(sheet, "AX13")).getCTCell().setV("7.0000000000000007E-2");
        });
        assertTrue(valid.errors().isEmpty(), valid.errors()::toString);
        assertEquals(100, valid.chunk().foods().getFirst().refuseRate());
        assertTrue(valid.chunk().values().stream().anyMatch(v -> v.rawValue().equals("7.0000000000000007E-2")
                && new BigDecimal("0.07").equals(v.amount())));
        var invalid = parse(sheet -> {
            cell(sheet, "F13").setCellValue(100000000);
            cell(sheet, "G13").setCellValue("95.0");
            cell(sheet, "H13").setCellValue(-1);
            cell(sheet, "I13").setCellValue("1.3†");
            cell(sheet, "J13").setCellValue("*");
            cell(sheet, "K13").setCellValue("1E1");
            cell(sheet, "L13").setCellValue("0".repeat(65));
            cell(sheet, "R13").setCellValue("*");
            cell(sheet, "S13").setCellValue("(1.30)");
            cell(sheet, "U13").setCellValue(64.900000002);
            cell(sheet, "AH13").setCellValue("*");
            cell(sheet, "O14").setCellValue("?");
            cell(sheet, "R14").setCellValue("?");
        });
        for (var col : List.of("F", "G", "H", "I", "J", "K", "L", "R", "S", "U", "AH")) {
            assertLocation(invalid, col, 13);
        }
        assertTrue(invalid.errors().stream().anyMatch(e -> e.column().equals("F") && e.reason().contains("整数部")));
        assertTrue(invalid.errors().stream().anyMatch(e -> e.column().equals("H") && e.reason().contains("負値")));
        assertTrue(invalid.errors().stream().anyMatch(e -> e.column().equals("U") && e.reason().contains("許容値")));
        assertLocation(invalid, "O", 14);
        assertLocation(invalid, "R", 14);
        assertLocation(parse(sheet -> cell(sheet, "O13").setBlank()), "O", 13);
    }

    /**
     * 欠損を認める試験用定義に限って空欄を数値化せず保持する。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void distinguishesBlankFromZero() throws Exception {
        byte[] bytes = book(sheet -> cell(sheet, "G13").setCellValue(""));
        assertLocation(read(bytes, STATUSES), "G", 13);
        var statuses = new HashMap<>(STATUSES);
        statuses.put("VALUE", 2L);
        statuses.put("MISSING", 1L);
        var result = read(bytes, statuses);
        assertTrue(result.errors().isEmpty(), result.errors()::toString);
        var missing = result.chunk().values().stream().filter(v -> v.valueStatus().equals("MISSING"))
                .findFirst().orElseThrow();
        assertNull(missing.amount());
        assertNull(missing.rawValue());
    }

    /**
     * 付記付きの値とヨウ素の標準値なしは対象食品と対象列の組で認める。
     *
     * @throws Exception
     *     試験ブックを準備できない場合
     */
    @Test
    void convertsDaggerAndNoStandard() throws Exception {
        byte[] bytes = book(sheet -> {
            sheet.getWorkbook().setSheetName(1, "3砂糖及び甘味類");
            sheet.getWorkbook().createSheet("6野菜類");
            cell(sheet, "A13").setCellValue("03");
            cell(sheet, "B13").setCellValue("03032");
            cell(sheet, "O13").setBlank();
            cell(sheet, "N13").setCellValue("20.3†");
            cell(sheet, "P13").setCellValue("18.5†");
            cell(sheet, "S13").setCellValue("14.0†");
            cell(sheet, "A14").setCellValue("06");
            cell(sheet, "B14").setCellValue("06371");
            cell(sheet, "AH14").setCellValue("*");
        });
        var statuses = new HashMap<>(STATUSES);
        statuses.remove("ESTIMATED");
        statuses.put("VALUE", 6L);
        statuses.put("ZERO", 95L);
        statuses.put("NO_STANDARD", 1L);
        var expected = new FoodImportCheck(Map.of("03", 1L, "06", 1L), FoodTableLayout.EXPECTED.units(), statuses);
        var result = read(bytes, expected);
        assertTrue(result.errors().isEmpty(), result.errors()::toString);
        assertEquals(3, result.chunk().values().stream().filter(v -> "†".equals(v.noteMark())).count());
        assertTrue(result.chunk().values().stream().anyMatch(v -> "NO_STANDARD".equals(v.valueStatus())
                && v.amount() == null && "ID".equals(v.nutrientCode())));
    }

    /**
     * 異常の位置と安全に転記できる項目名・理由があることを確認する。
     *
     * @param result
     *     解析結果
     * @param column
     *     Excel 列名
     * @param row
     *     Excel 行番号
     */
    private void assertLocation(Result result, String column, int row) {
        assertNull(result.chunk());
        assertTrue(result.errors().stream().anyMatch(e -> e.sheet().equals("表全体")
                && e.row() == row && e.column().equals(column)
                && !e.field().isBlank() && !e.reason().isBlank()), result.errors()::toString);
    }

    /**
     * 一部のセルやシートを変更して解析する。
     *
     * @param edit
     *     本表への変更
     * @return 解析結果
     * @throws Exception
     *     入力を準備できない場合
     */
    private Result parse(Consumer<Sheet> edit) throws Exception {
        return read(book(edit), STATUSES);
    }

    /**
     * 試験用の承認情報を与え、正常・異常の両方で解放を検査する。
     *
     * @param bytes
     *     試験ブック
     * @param statuses
     *     期待する状態別件数
     * @return 解析結果
     * @throws Exception
     *     試験用のハッシュ値が取得できない場合
     */
    private Result read(byte[] bytes, Map<String, Long> statuses) throws Exception {
        var check = new FoodImportCheck(Map.of("01", 2L), FoodTableLayout.EXPECTED.units(), statuses);
        return read(bytes, check);
    }

    /**
     * 合成した試験ブックの内容を承認して解析する。
     *
     * @param bytes
     *     試験ブック
     * @param check
     *     群・単位・状態の期待値
     * @return 解析結果
     * @throws Exception
     *     ハッシュ値を求められない場合
     */
    private Result read(byte[] bytes, FoodImportCheck check) throws Exception {
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        var input = new TestInput(bytes);
        Result result = new FoodTableParser(hash, check).parse(input, 42L);
        assertTrue(input.closed);
        return result;
    }

    /**
     * 公式の列構成に架空の2食品を配置し、群別シートは再掲のため読ませない。
     *
     * @param edit
     *     保存前の変更
     * @return Excel のバイト列
     * @throws IOException
     *     保存に失敗した場合
     */
    private byte[] book(Consumer<Sheet> edit) throws IOException {
        try (var workbook = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("表全体");
            workbook.createSheet("1穀類").createRow(12).createCell(1).setCellValue("01001");
            for (int row = 0; row < 14; row++) {
                sheet.createRow(row);
            }
            FoodTableLayout.HEADINGS.forEach((range, label) -> {
                if (range.contains(":")) {
                    sheet.addMergedRegion(CellRangeAddress.valueOf(range));
                }
                cell(sheet, range.split(":")[0]).setCellValue(label);
            });
            cell(sheet, "F3").setCellValue("エネ\nル　ギー");
            for (var column : FoodTableLayout.NUTRIENTS) {
                cell(sheet, column.column() + "12").setCellValue(column.code() + " ");
                cell(sheet, column.column() + "13").setCellValue(0);
                cell(sheet, column.column() + "14").setCellValue(0);
            }
            for (int row = 13; row <= 14; row++) {
                cell(sheet, "A" + row).setCellValue("01");
                cell(sheet, "B" + row).setCellValue(row == 13 ? "01001" : "01002");
                cell(sheet, "C" + row).setCellValue("0001-" + (row - 12));
                cell(sheet, "D" + row).setCellValue(row == 13 ? "食品Ａ　　生 " : "食品Ａ 半生");
                cell(sheet, "E" + row).setCellValue(0);
            }
            cell(sheet, "G13").setCellValue("95");
            cell(sheet, "L13").setCellValue("(0)");
            cell(sheet, "O13").setCellValue("*");
            cell(sheet, "R14").setCellValue("*");
            cell(sheet, "S13").setCellValue("(1.3)");
            cell(sheet, "T13").setCellValue("-");
            cell(sheet, "U13").setCellValue(64.900000000000006);
            cell(sheet, "AQ13").setCellValue("Tr");
            cell(sheet, "AX13").setCellValue(0.07);
            cell(sheet, "S14").setCellValue("(Tr)");
            cell(sheet, "BJ13").setCellValue("注記\n次行");
            edit.accept(sheet);
            workbook.write(bytes);
            return bytes.toByteArray();
        }
    }

    /**
     * Excel の番地でセルを参照し、未作成なら追加する。
     *
     * @param sheet
     *     試験対象
     * @param address
     *     セル番地
     * @return 対象セル
     */
    private Cell cell(Sheet sheet, String address) {
        var location = new CellAddress(address);
        var row = sheet.getRow(location.getRow());
        return row.getCell(location.getColumn(), Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
    }

    /**
     * 呼び出し前後のストリームの状態を確認する。
     *
     * @version 1.0.0
     */
    public static class TestInput extends ByteArrayInputStream {

        /** 終了時に解放されたか */
        private boolean closed;

        /**
         * 入力を用意する。
         *
         * @param bytes
         *     ブックの内容
         */
        TestInput(byte[] bytes) {
            super(bytes);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
