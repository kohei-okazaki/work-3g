package jp.co.ha.business.io.file.excel.builder;

import static org.assertj.core.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jp.co.ha.business.io.file.excel.model.HealthInfoExcelModel;
import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;

/**
 * Excel出力を再読込し、ライブラリ更新後も出力内容を維持することを確認する。
 *
 * @version 1.0.0
 */
public class HealthInfoExcelBuilderTest {

    /** 健康情報シートの先頭行と末尾行に出力される列名の期待値。 */
    private static final String[] HEADERS = {
            "身長", "体重", "BMI", "標準体重", "健康情報登録日時"
    };

    /**
     * ヘッダー・データ・フッターがこの順に健康情報シートへ出力されることを確認する。
     *
     * @throws Exception
     *     Excelの出力、再読込、またはクローズに失敗した場合
     */
    @Test
    void downloadsWorkbookWithHeadersDataAndFooters() throws Exception {
        ExcelConfig config = new ExcelConfigBuilder("healthinfo.xlsx")
                .hasHeader(true).hasFooter(true).build();

        try (Workbook workbook = download(config, List.of(healthInfo()))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(1);
            assertThat(workbook.getSheetName(0)).isEqualTo("健康情報");
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getPhysicalNumberOfRows()).isEqualTo(3);
            assertRow(sheet, 0, HEADERS);
            assertRow(sheet, 1, "170.0", "65.0", "22.5", "63.6",
                    "2026/10/26 12:34:56");
            assertRow(sheet, 2, HEADERS);
        }
    }

    /**
     * 健康情報の数値をマスクしても登録日時の表示が維持されることを確認する。
     *
     * @throws Exception
     *     Excelの出力、再読込、またはクローズに失敗した場合
     */
    @Test
    void masksHealthValuesWithoutChangingRegistrationDate() throws Exception {
        ExcelConfig config = new ExcelConfigBuilder("healthinfo.xlsx")
                .useMask(true).build();

        try (Workbook workbook = download(config, List.of(healthInfo()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getPhysicalNumberOfRows()).isEqualTo(1);
            assertRow(sheet, 0, "****", "****", "****", "****",
                    "2026/10/26 12:34:56");
        }
    }

    /**
     * 対象データが空でもヘッダーのみの有効なExcelファイルを出力することを確認する。
     *
     * @throws Exception
     *     Excelの出力、再読込、またはクローズに失敗した場合
     */
    @Test
    void downloadsValidHeaderOnlyWorkbookWhenNoRecordsExist() throws Exception {
        ExcelConfig config = new ExcelConfigBuilder("healthinfo.xlsx")
                .hasHeader(true).build();

        try (Workbook workbook = download(config, List.of())) {
            Sheet sheet = workbook.getSheetAt(0);
            assertThat(sheet.getPhysicalNumberOfRows()).isEqualTo(1);
            assertRow(sheet, 0, HEADERS);
        }
    }

    /**
     * 健康情報Excelのダウンロード応答を検証し、内容を読み出す。
     *
     * @param config
     *     ヘッダー、フッター、マスクなどの出力設定
     * @param records
     *     Excelへ出力する健康情報
     * @return ダウンロード応答を再読込したワークブック
     * @throws Exception
     *     ダウンロード応答の生成またはワークブックの再読込に失敗した場合
     */
    private Workbook download(ExcelConfig config, List<HealthInfoExcelModel> records)
            throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new HealthInfoExcelBuilder(config, records).render(Map.of(),
                new MockHttpServletRequest(), response);

        assertThat(response.getContentType())
                .isEqualTo(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=sample.xlsx");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL))
                .isEqualTo("private, must-revalidate");
        assertThat(response.getHeader(HttpHeaders.PRAGMA)).isEqualTo("private");
        return WorkbookFactory.create(
                new ByteArrayInputStream(response.getContentAsByteArray()));
    }

    /**
     * セルの出力形式の検証に使用する健康情報を作る。
     *
     * @return 数値項目と登録日時を設定した健康情報
     */
    private HealthInfoExcelModel healthInfo() {
        HealthInfoExcelModel model = new HealthInfoExcelModel();
        model.setHeight("170.0");
        model.setWeight("65.0");
        model.setBmi("22.5");
        model.setStandardWeight("63.6");
        model.setHealthInfoRegDate(LocalDateTime.of(2026, 10, 26, 12, 34, 56));
        return model;
    }

    /**
     * 指定行の列数とセルの文字列が期待値と一致することを確認する。
     *
     * @param sheet
     *     検証対象のワークシート
     * @param row
     *     0始まりの行番号
     * @param expectedValues
     *     列順に指定した期待値
     */
    private void assertRow(Sheet sheet, int row, String... expectedValues) {
        assertThat(sheet.getRow(row).getPhysicalNumberOfCells())
                .isEqualTo(expectedValues.length);
        for (int column = 0; column < expectedValues.length; column++) {
            assertThat(sheet.getRow(row).getCell(column).getStringCellValue())
                    .isEqualTo(expectedValues[column]);
        }
    }
}
