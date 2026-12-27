package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Consumer;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellAddress;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;

/**
 * 原本解析とジョブの試験で共用する合成ブックを作成する。
 *
 * @version 1.0.0
 */
public final class FoodTableFixture {

    /** 2食品の全106明細に対する独立した期待件数 */
    static final Map<String, Long> STATUSES = Map.of(
            "VALUE", 3L, "ESTIMATED", 1L, "ZERO", 98L, "ESTIMATED_ZERO", 1L,
            "TRACE", 1L, "ESTIMATED_TRACE", 1L, "UNMEASURED", 1L);

    /** 試験データの生成に使用する。 */
    private FoodTableFixture() {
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
    static byte[] book(Consumer<Sheet> edit) throws IOException {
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
    static Cell cell(Sheet sheet, String address) {
        var location = new CellAddress(address);
        var row = sheet.getRow(location.getRow());
        return row.getCell(location.getColumn(), Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
    }

    /**
     * 共通 S3 部品の代わりにキーごとの内容を保持し、新規作成と修復の条件を検証する。
     *
     * @param objects
     *     試験ごとのオブジェクト
     * @return 分析ファイルの保存先
     * @throws BaseException
     *     モックの設定に失敗した場合
     */
    static NutritionExportFiles exportFiles(Map<String, byte[]> objects) throws BaseException {
        var s3 = mock(AwsS3Component.class);
        when(s3.findObjectETag(anyString())).thenAnswer(call -> {
            byte[] stored = objects.get(call.getArgument(0));
            return stored == null ? null : FoodTableParser.digest(stored);
        });
        when(s3.matchesObject(anyString(), any())).thenAnswer(call ->
                Arrays.equals(objects.get(call.getArgument(0)), call.getArgument(1, byte[].class)));
        doAnswer(call -> {
            String key = call.getArgument(0);
            byte[] stored = objects.get(key);
            assertEquals(stored == null ? null : FoodTableParser.digest(stored), call.getArgument(3, String.class));
            assertTrue(key.endsWith(".csv.gz"));
            assertEquals("application/gzip", call.getArgument(2, String.class));
            objects.put(key, call.getArgument(1));
            return null;
        }).when(s3).putObjectConditionally(anyString(), any(), anyString(), nullable(String.class));
        return new NutritionExportFiles(s3);
    }
}
