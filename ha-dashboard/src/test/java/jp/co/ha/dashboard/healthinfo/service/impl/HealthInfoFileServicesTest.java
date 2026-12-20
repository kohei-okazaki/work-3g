package jp.co.ha.dashboard.healthinfo.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.View;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.io.file.excel.model.HealthInfoExcelComponent;
import jp.co.ha.business.io.file.excel.model.ReferenceExcelComponent;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;
import jp.co.ha.common.io.file.excel.ExcelConfig.ExcelConfigBuilder;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoDownloadCsv;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoDownloadExcel;
import jp.co.ha.dashboard.healthinfo.service.annotation.HealthInfoUploadCsv;
import jp.co.ha.dashboard.healthinfo.service.annotation.ReferenceDownloadCsv;
import jp.co.ha.dashboard.healthinfo.service.annotation.ReferenceDownloadExcel;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報のファイル形式と、画面ごとに対応するファイルサービスの選択を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoFileServicesTest {

    /** ダウンロードで形式変換を確認する固定の登録日時。 */
    private static final LocalDateTime REGISTERED_AT = LocalDateTime.of(2026, 5, 4, 3, 2, 1);

    /**
     * CSVアップロードが複数行を順番に読み込み、列数が不足する場合は失敗することを検証する。
     *
     * @throws BaseException
     *     有効なCSVを読み込めなかった場合
     */
    @Test
    void uploadsRowsInOrderAndRejectsIncompleteRows() throws BaseException {
        var service = new HealthInfoCsvUploadServiceImpl();
        var file = new MockMultipartFile("file", "health.csv", "text/csv",
                "19,171.5,63.2\n20,165.2,55.0\n".getBytes(StandardCharsets.UTF_8));

        List<HealthInfoCsvUploadModel> rows = service.upload(file);

        assertEquals(List.of("19", "20"), rows.stream().map(HealthInfoCsvUploadModel::getSeqUserId).toList());
        assertEquals("171.5", rows.getFirst().getHeight());
        assertEquals("55.0", rows.getLast().getWeight());
        var incomplete = new MockMultipartFile("file", "health.csv", "text/csv",
                "19,171.5\n".getBytes(StandardCharsets.UTF_8));
        BaseException error = assertThrows(BaseException.class, () -> service.upload(incomplete));
        assertEquals(CommonErrorCode.FILE_UPLOAD_ERROR, error.getErrorCode());
    }

    /**
     * 登録画面のCSVが指定された列順と日時形式で健康情報を出力することを検証する。
     *
     * @param directory
     *     CSV出力先の設定に渡す一時ディレクトリ
     * @throws BaseException
     *     CSV出力に失敗した場合
     */
    @Test
    void downloadsHealthInfoWithOrderedColumns(@TempDir Path directory) throws BaseException {
        var record = new HealthInfoCsvDownloadModel();
        record.setSeqUserId(19L);
        record.setHeight(new BigDecimal("171.5"));
        record.setWeight(new BigDecimal("63.2"));
        record.setBmi(new BigDecimal("21.5"));
        record.setStandardWeight(new BigDecimal("64.7"));
        record.setHealthInfoRegDate(REGISTERED_AT);
        var config = new CsvDownloadOptions(directory.resolve("health.csv"), false, false, false, false);
        var result = new StringWriter();

        new HealthInfoCsvDownloadServiceImpl().download(new PrintWriter(result), config, List.of(record));

        assertEquals("19,171.5,63.2,21.5,64.7,2026/05/04 03:02:01", result.toString());
    }

    /**
     * 照会画面のCSVがマスク設定を適用し、同じ内容を一時ファイルにも格納することを検証する。
     *
     * @param directory
     *     CSVの一時ファイルを格納するディレクトリ
     * @throws BaseException
     *     CSV出力に失敗した場合
     * @throws IOException
     *     一時ファイルを読み込めなかった場合
     */
    @Test
    void masksReferenceValuesInDownloadAndTemporaryFile(@TempDir Path directory)
            throws BaseException, IOException {
        var record = new HealthInfoCsvDownloadModel();
        record.setSeqUserId(19L);
        record.setHeight(new BigDecimal("171.5"));
        record.setWeight(new BigDecimal("63.2"));
        record.setBmi(new BigDecimal("21.5"));
        record.setStandardWeight(new BigDecimal("64.7"));
        record.setHealthInfoRegDate(REGISTERED_AT);
        var config = new CsvDownloadOptions(directory.resolve("reference.csv"), false, false, true, true);
        var result = new StringWriter();

        new HealthInfoReferCsvDownloadServiceImpl().download(new PrintWriter(result), config, List.of(record));

        assertEquals("\"19\",\"****\",\"****\",\"****\",\"****\",\"2026/05/04 03:02:01\"",
                result.toString());
        assertEquals(result + System.lineSeparator(), Files.readString(directory.resolve("reference.csv")));
    }

    /**
     * 引用符に囲まれた3列を解釈し、空の末尾項目や余分な列を拒否する。
     *
     * @throws BaseException
     *     正常な入力の読み込みに失敗した場合
     */
    @Test
    void readsQuotedValuesAndChecksAllColumns() throws BaseException {
        var service = new HealthInfoCsvUploadServiceImpl();
        var rows = service.read(new ByteArrayInputStream(
                "\"19\",\"171.50\",\"63.20\"\r\n".getBytes(StandardCharsets.UTF_8)));
        assertEquals("19", rows.getFirst().getSeqUserId());
        assertEquals("171.50", rows.getFirst().getHeight());
        assertEquals("63.20", rows.getFirst().getWeight());
        for (String text : List.of("19,171,", "19,171,63,", "19,171,\"63")) {
            var input = new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
            assertEquals(CommonErrorCode.FILE_UPLOAD_ERROR,
                    assertThrows(BaseException.class, () -> service.read(input)).getErrorCode());
        }
    }

    /**
     * 明細がない場合もヘッダーとフッターを独立して設定でき、保存用だけ末尾改行が付く。
     *
     * @param directory
     *     一時保存先
     * @throws Exception
     *     出力または検証用の読み込みに失敗した場合
     */
    @Test
    void writesEmptyReferenceWithIndependentFlags(@TempDir Path directory) throws Exception {
        var file = directory.resolve("user").resolve("empty.csv");
        var service = new HealthInfoReferCsvDownloadServiceImpl();
        String columns = "ユーザID,身長,体重,BMI,標準体重,健康情報作成日時";
        String newline = System.lineSeparator();
        for (boolean header : List.of(true, false)) {
            for (boolean footer : List.of(true, false)) {
                var options = new CsvDownloadOptions(file, header, footer, false, false);
                var result = new StringWriter();
                service.download(new PrintWriter(result), options, List.of());
                String expected = (header ? columns : "") + (header && footer ? newline : "")
                        + (footer ? columns : "");
                assertEquals(expected, result.toString());
                assertEquals(expected + newline, Files.readString(file));
            }
        }
    }

    /**
     * 応答の書き込みに失敗した場合は保存用ファイルを作成しない。
     *
     * @param directory
     *     一時保存先
     * @throws IOException
     *     テスト用の出力先を閉じられない場合
     */
    @Test
    void stopsBeforeSavingOnResponseFailure(@TempDir Path directory) throws IOException {
        var file = directory.resolve("broken.csv");
        var options = new CsvDownloadOptions(file, true, true, false, false);
        var closed = Writer.nullWriter();
        closed.close();
        var service = new HealthInfoReferCsvDownloadServiceImpl();
        var error = assertThrows(BaseException.class,
                () -> service.download(new PrintWriter(closed), options, List.of()));
        assertEquals(CommonErrorCode.FILE_WRITE_ERROR, error.getErrorCode());
        assertFalse(Files.exists(file));
    }

    /**
     * 登録画面の健康情報エンティティからExcelの値を生成することを検証する。
     *
     * @throws Exception
     *     Excel出力または出力ファイルの読み込みに失敗した場合
     */
    @Test
    void downloadsHealthInfoEntityAsWorkbook() throws Exception {
        var record = new HealthInfo();
        record.setHeight(new BigDecimal("171.5"));
        record.setWeight(new BigDecimal("63.2"));
        record.setBmi(new BigDecimal("21.5"));
        record.setStandardWeight(new BigDecimal("64.7"));
        record.setHealthInfoRegDate(REGISTERED_AT);
        var component = new HealthInfoExcelComponent();
        component.setHealthInfo(record);
        var view = new HealthInfoExcelDownloadServiceImpl()
                .download(component, new ExcelConfigBuilder("health.xlsx").build());

        try (Workbook workbook = render(view)) {
            var row = workbook.getSheet("健康情報").getRow(0);
            assertEquals("171.5", row.getCell(0).getStringCellValue());
            assertEquals("63.2", row.getCell(1).getStringCellValue());
            assertEquals("2026/05/04 03:02:01", row.getCell(4).getStringCellValue());
        }
    }

    /**
     * 照会画面の検索結果からExcelを作り、照会用の日時文字列を正しく変換することを検証する。
     *
     * @throws Exception
     *     Excel出力または出力ファイルの読み込みに失敗した場合
     */
    @Test
    void downloadsReferenceRowsAsWorkbook() throws Exception {
        var record = new HealthInfoReferenceDto();
        record.setHeight(new BigDecimal("171.5"));
        record.setWeight(new BigDecimal("63.2"));
        record.setBmi(new BigDecimal("21.5"));
        record.setStandardWeight(new BigDecimal("64.7"));
        record.setHealthInfoRegDate("2026/05/04 03:02:01");
        var component = new ReferenceExcelComponent();
        component.setResultList(List.of(record));
        var view = new HealthInfoReferExcelDownloadServiceImpl()
                .download(component, new ExcelConfigBuilder("reference.xlsx").build());

        try (Workbook workbook = render(view)) {
            var row = workbook.getSheet("健康情報").getRow(0);
            assertEquals("21.5", row.getCell(2).getStringCellValue());
            assertEquals("64.7", row.getCell(3).getStringCellValue());
            assertEquals("2026/05/04 03:02:01", row.getCell(4).getStringCellValue());
        }
    }

    /**
     * 各画面のサービス選択用アノテーションでSpringが対応する実装を注入することを検証する。
     */
    @Test
    void selectsFileServicesWithSpringQualifiers() {
        try (var context = new AnnotationConfigApplicationContext(QualifiedServices.class,
                HealthInfoCsvDownloadServiceImpl.class, HealthInfoReferCsvDownloadServiceImpl.class,
                HealthInfoCsvUploadServiceImpl.class, HealthInfoExcelDownloadServiceImpl.class,
                HealthInfoReferExcelDownloadServiceImpl.class)) {
            QualifiedServices services = context.getBean(QualifiedServices.class);
            assertInstanceOf(HealthInfoCsvDownloadServiceImpl.class, services.healthCsvDownloadService);
            assertInstanceOf(HealthInfoReferCsvDownloadServiceImpl.class, services.referenceCsvDownloadService);
            assertInstanceOf(HealthInfoCsvUploadServiceImpl.class, services.csvUploadService);
            assertInstanceOf(HealthInfoExcelDownloadServiceImpl.class, services.healthExcelDownloadService);
            assertInstanceOf(HealthInfoReferExcelDownloadServiceImpl.class, services.referenceExcelDownloadService);
        }
    }

    /**
     * 確認時と登録時のキーを揃え、利用者と用途で保存先を分離する。
     *
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    @Test
    void separatesRegistrationAndReferenceFiles() throws BaseException {
        var storage = mock(AwsS3Component.class);
        var service = new HealthFileStorageServiceImpl(storage);
        var upload = mock(MultipartFile.class);
        String name = service.stage(42L, upload);
        String key = "healthinfo-file-regist/42/" + name;
        assertTrue(name.endsWith(".csv"));
        assertEquals("healthinfo-file-regist/42", service.sessionKey(42L));
        verify(storage).putFile(key, upload);
        service.open(42L, name);
        verify(storage).getS3ObjectByKey(key);
        service.remove(42L, name);
        verify(storage).removeS3ObjectByKeys(key);
        File result = new File("report.csv");
        service.archive(43L, result);
        verify(storage).putFile("healthinfo-file-reference/43/report.csv", result);
        verifyNoMoreInteractions(storage);
    }

    /**
     * 登録と照会の画面が使用する依存関係の注入先を再現する。
     *
     * @version 1.0.0
     */
    public static class QualifiedServices {

        /** 健康情報登録画面のCSV出力。 */
        private final CsvDownloadService<?> healthCsvDownloadService;

        /** 健康情報照会画面のCSV出力。 */
        private final CsvDownloadService<?> referenceCsvDownloadService;

        /** 健康情報登録画面のCSV入力。 */
        private final CsvUploadService<?> csvUploadService;

        /** 健康情報登録画面のExcel出力。 */
        private final ExcelDownloadService<?> healthExcelDownloadService;

        /** 健康情報照会画面のExcel出力。 */
        private final ExcelDownloadService<?> referenceExcelDownloadService;

        /**
         * 検証対象の Bean を、指定した実装で初期化する。
         *
         * @param healthCsvDownloadService
         *     健康情報登録画面のCSV出力。
         * @param referenceCsvDownloadService
         *     健康情報照会画面のCSV出力。
         * @param csvUploadService
         *     健康情報登録画面のCSV入力。
         * @param healthExcelDownloadService
         *     健康情報登録画面のExcel出力。
         * @param referenceExcelDownloadService
         *     健康情報照会画面のExcel出力。
         */
        public QualifiedServices(@HealthInfoDownloadCsv CsvDownloadService<?> healthCsvDownloadService,
                @ReferenceDownloadCsv CsvDownloadService<?> referenceCsvDownloadService,
                @HealthInfoUploadCsv CsvUploadService<?> csvUploadService,
                @HealthInfoDownloadExcel ExcelDownloadService<?> healthExcelDownloadService,
                @ReferenceDownloadExcel ExcelDownloadService<?> referenceExcelDownloadService) {
            this.healthCsvDownloadService = healthCsvDownloadService;
            this.referenceCsvDownloadService = referenceCsvDownloadService;
            this.csvUploadService = csvUploadService;
            this.healthExcelDownloadService = healthExcelDownloadService;
            this.referenceExcelDownloadService = referenceExcelDownloadService;
        }
    }

    /**
     * HTTP応答のバイト列から出力したワークブックを開く。
     *
     * @param view
     *     Excelを返すビュー
     * @return 読み込んだワークブック
     * @throws Exception
     *     出力または読み込みに失敗した場合
     */
    private Workbook render(View view) throws Exception {
        var response = new MockHttpServletResponse();
        view.render(Map.of(), new MockHttpServletRequest(), response);
        return WorkbookFactory.create(new ByteArrayInputStream(response.getContentAsByteArray()));
    }
}
