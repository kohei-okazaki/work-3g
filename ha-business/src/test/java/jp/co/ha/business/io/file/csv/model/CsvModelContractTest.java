package jp.co.ha.business.io.file.csv.model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.math.BigDecimal;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.junit.jupiter.api.Test;

/**
 * 日次・月次バッチが出力するCSVの列名、順序、数値精度を検証する。
 *
 * @version 1.0.0
 */
public class CsvModelContractTest {

    /**
     * 日次API通信ログをバッチの出力仕様と同じ列名で読み出せることを検証する。
     */
    @Test
    void exposesDailyApiLogColumnsToBatchWriter() {
        var record = new DailyApiLogCsvModel();
        record.setTransactionId("tx-9");
        record.setHttpMethod("POST");
        record.setUrl("https://example.test/");
        record.setBody("body-data");
        record.setRequestDate("2026/05/04 03:02:01");
        record.setHttpStatus("200");
        record.setResponseDate("2026/05/04 03:02:02");

        assertEquals("tx-9,POST,https://example.test/,body-data,2026/05/04 03:02:01,200,2026/05/04 03:02:02",
                record.toCsvLine());
    }

    /**
     * 日次バッチログでは大きい実行IDも欠損せず、時刻とともに出力できることを検証する。
     */
    @Test
    void preservesLongJobIdAndExecutionTimes() {
        var record = new DailyBatchLogCsvModel();
        record.setJobInstanceId(4_294_967_296L);
        record.setJobName("dailyExport");
        record.setStartDate("2026/05/04 03:02:01");
        record.setEndDate("2026/05/04 03:02:02");

        assertEquals("4294967296,dailyExport,2026/05/04 03:02:01,2026/05/04 03:02:02",
                record.toCsvLine());
    }

    /**
     * 日次健康情報の小数の桁と登録日時が列抽出で維持されることを検証する。
     */
    @Test
    void preservesDecimalScaleAndRegistrationTime() {
        var record = new DailyHealthInfoCsvModel();
        record.setSeqHealthInfoId(9L);
        record.setSeqUserId(8L);
        record.setHeight(new BigDecimal("171.50"));
        record.setWeight(new BigDecimal("63.20"));
        record.setBmi(new BigDecimal("21.50"));
        record.setStandardWeight(new BigDecimal("64.70"));
        record.setHealthInfoRegDate("2026/05/04 03:02:01");

        assertEquals("9,8,171.50,63.20,21.50,64.70,2026/05/04 03:02:01,,,",
                record.toCsvLine());
    }

    /**
     * 日次ユーザ出力で削除フラグと各ファイル設定を別々の列に取り出せることを検証する。
     */
    @Test
    void preservesIndependentUserExportFlags() {
        var record = new DailyUserCsvModel();
        record.setSeqUserId(8L);
        record.setGenderType(1);
        record.setBirthDate("1989/05/04");
        record.setDeleteFlag(false);
        record.setPasswordExpire("2026/11/04");
        record.setRemarks("note");
        record.setGoalWeight(new BigDecimal("62.50"));
        record.setRegDate("2026/05/01 12:00:00");
        record.setUpdateDate("2026/05/04 12:00:00");
        record.setHeaderFlag(true);
        record.setFooterFlag(false);
        record.setMaskFlag(true);
        record.setEnclosureCharFlag(false);

        assertEquals("8,1,1989/05/04,false,2026/11/04,note,62.50,2026/05/01 12:00:00,2026/05/04 12:00:00,"
                + "true,false,true,false",
                record.toCsvLine());
    }

    /**
     * 月次サマリーの従来列の後に体組成3列が出力されることを検証する。
     */
    @Test
    void writesMonthlyColumnsInImportOrder() {
        var record = new MonthlyHealthInfoSummaryModel();
        record.setSeqUserId(8L);
        record.setHeight(new BigDecimal("171.50"));
        record.setWeight(new BigDecimal("63.20"));
        record.setBmi(new BigDecimal("21.50"));
        record.setStandardWeight(new BigDecimal("64.70"));
        record.setHealthInfoRegDate("2026/05/04 03:02:01");
        record.setSeqBmiRangeMtId(3L);
        record.setUpdateDate("2026/05/05 12:00:00");
        record.setRegDate("2026/05/04 12:00:00");
        record.setBodyFatPercentage(new BigDecimal("12.345"));
        record.setMuscleMass(new BigDecimal("30"));
        record.setWaistCircumference(new BigDecimal("80.2"));
        assertEquals("8,171.50,63.20,21.50,64.70,2026/05/04 03:02:01,3,2026/05/04 12:00:00,"
                + "2026/05/05 12:00:00,12.345,30,80.2", record.toCsvLine());
    }

    /**
     * API本文や備考中のカンマ・引用符・改行を保持し、後続列がずれないことを検証する。
     *
     * @throws IOException
     *     CSVの再読込に失敗した場合
     */
    @Test
    void roundTripsFreeText() throws IOException {
        var log = new DailyApiLogCsvModel();
        String body = "{\"a\":1,\r\n\"b\":2}";
        log.setBody(body);
        log.setHttpStatus("200");
        try (var parser = CSVParser.parse(log.toCsvLine(), CSVFormat.RFC4180)) {
            var rows = parser.getRecords();
            assertEquals(1, rows.size());
            assertEquals(7, rows.getFirst().size());
            assertEquals(body, rows.getFirst().get(3));
            assertEquals("200", rows.getFirst().get(5));
        }
        var user = new DailyUserCsvModel();
        user.setRemarks("備考,\"引用\"\n続き");
        try (var parser = CSVParser.parse(user.toCsvLine(), CSVFormat.RFC4180)) {
            var rows = parser.getRecords();
            assertEquals(1, rows.size());
            assertEquals(13, rows.getFirst().size());
            assertEquals(user.getRemarks(), rows.getFirst().get(5));
        }
    }
}
