package jp.co.ha.business.io.file.csv.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.file.transform.BeanWrapperFieldExtractor;
import org.springframework.batch.infrastructure.item.file.transform.DelimitedLineAggregator;

import jp.co.ha.business.io.file.csv.writer.MonthlyHealthInfoSummaryCsvWriter;
import jp.co.ha.common.io.file.csv.CsvConfig.CsvConfigBuilder;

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
                csv(record, "transactionId", "httpMethod", "url", "body", "requestDate", "httpStatus", "responseDate"));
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
                csv(record, "jobInstanceId", "jobName", "startDate", "endDate"));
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

        assertEquals("9,8,171.50,63.20,21.50,64.70,2026/05/04 03:02:01",
                csv(record, "seqHealthInfoId", "seqUserId", "height", "weight", "bmi",
                        "standardWeight", "healthInfoRegDate"));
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
                csv(record, "seqUserId", "genderType", "birthDate", "deleteFlag", "passwordExpire",
                        "remarks", "goalWeight", "regDate", "updateDate", "headerFlag", "footerFlag",
                        "maskFlag", "enclosureCharFlag"));
    }

    /**
     * 月次サマリーの末尾にBMI範囲ID、更新日時、作成日時が出力されることを検証する。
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
        var output = new StringWriter();
        var config = new CsvConfigBuilder("monthly.csv", ".").build();

        try (var writer = new MonthlyHealthInfoSummaryCsvWriter(config, new PrintWriter(output))) {
            writer.execute(List.of(record));
            writer.flush();
        }

        assertEquals("8,171.50,63.20,21.50,64.70,2026/05/04 03:02:01,3,2026/05/05 12:00:00,"
                + "2026/05/04 12:00:00", output.toString().strip());
    }

    /**
     * 日次バッチと同じプロパティ抽出と区切り文字でモデルを1行にする。
     *
     * @param <T>
     *     日次CSVモデルの型
     * @param record
     *     CSV行へ変換するモデル
     * @param columns
     *     日次バッチが指定するJavaBeanプロパティ名
     * @return 列の順序を固定したCSV行
     */
    private <T> String csv(T record, String... columns) {
        var extractor = new BeanWrapperFieldExtractor<T>();
        extractor.setNames(columns);
        var aggregator = new DelimitedLineAggregator<T>();
        aggregator.setFieldExtractor(extractor);
        return aggregator.aggregate(record);
    }
}
