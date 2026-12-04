package jp.co.ha.common.io.file.excel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.View;

import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;
import jp.co.ha.common.io.file.excel.annotation.ExcelDownloadModel;
import jp.co.ha.common.io.file.excel.builder.BaseExcelBuilder;
import jp.co.ha.common.io.file.excel.model.BaseExcelComponent;
import jp.co.ha.common.io.file.excel.model.BaseExcelModel;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;

/**
 * Excelの出力がHTTPのダウンロード応答とシート上の行を正しく生成することを検証する。
 *
 * @version 1.0.0
 */
public class ExcelTransferTest {

    /**
     * 見出し、本文、フッターが指定のシートに順に出力されることを確認する。
     *
     * @throws Exception
     *     検証用のExcel入出力に失敗した場合
     */
    @Test
    void rendersWorkbookWithConfiguredHeaderAndFooter() throws Exception {
        ExcelConfig config = new ExcelConfigBuilder("report.xlsx")
                .hasHeader(true).hasFooter(true).useMask(true).build();
        assertEquals("report.xlsx", config.getFileName());
        assertTrue(config.useMask());

        ExcelDownloadService<Report> service = (report, settings) -> new ReportView(settings, report.rows());
        View view = service.download(new Report(List.of(new ReportRow("体重"))), config);
        MockHttpServletResponse response = new MockHttpServletResponse();
        view.render(Map.of(), new MockHttpServletRequest(), response);
        assertTrue(response.getHeader("Content-Disposition").startsWith("attachment;"));
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                response.getContentType());

        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheet("計測");
            assertEquals("項目", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("体重", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("以上", sheet.getRow(2).getCell(0).getStringCellValue());
        }
    }

    /**
     * Excelの出力対象となる複数の行を集約する。
     *
     * @param rows
     *     出力順に保持する計測行
     * @version 1.0.0
     */
    public record Report(List<ReportRow> rows) implements BaseExcelComponent {
    }

    /**
     * シート名、ヘッダー、フッターと本文の列を持つ出力用モデル。
     *
     * @param label
     *     計測項目の名前
     * @version 1.0.0
     */
    @ExcelDownloadModel(sheetName = "計測", headerNames = "項目", footerNames = "以上")
    public record ReportRow(String label) implements BaseExcelModel {
    }

    /**
     * 共通のExcelビューから出力対象のセルへ本文を書き込む。
     *
     * @version 1.0.0
     */
    public static class ReportView extends BaseExcelBuilder<ReportRow> {

        /**
         * ダウンロード構成と計測行を使ってビューを構築する。
         *
         * @param config
         *     ヘッダー、フッターとダウンロード形式の構成
         * @param rows
         *     シートへ出力する計測行
         */
        public ReportView(ExcelConfig config, List<ReportRow> rows) {
            super(config, rows);
        }

        @Override
        protected void writeData(Sheet sheet) {
            int rowIndex = conf.hasHeader() ? 1 : 0;
            for (ReportRow row : modelList) {
                setText(getCell(sheet, rowIndex++, 0), row.label());
            }
        }
    }
}
