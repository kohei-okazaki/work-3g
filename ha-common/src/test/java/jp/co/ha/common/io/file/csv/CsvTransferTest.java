package jp.co.ha.common.io.file.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.StringJoiner;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.io.file.csv.CsvConfig.CsvConfigBuilder;
import jp.co.ha.common.io.file.csv.annotation.CsvDownloadModel;
import jp.co.ha.common.io.file.csv.model.BaseCsvModel;
import jp.co.ha.common.io.file.csv.reader.CsvReader;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;
import jp.co.ha.common.io.file.csv.writer.CsvWriter;
import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.StringUtil;

/**
 * CSVの列マッピング、列数の検証、見出し・末尾行・囲み文字の出力を検証する。
 *
 * @version 1.0.0
 */
public class CsvTransferTest {

    /**
     * UTF-8の複数行を入力順でBeanへ変換することを確認する。
     *
     * @throws BaseException
     *     検証用CSVを読み込めない場合
     */
    @Test
    void importsRowsFromMultipartCsv() throws BaseException {
        CsvUploadService<Row> upload = file -> new Reader().readMultipartFile(file, Charset.UTF_8);
        MockMultipartFile csv = new MockMultipartFile("file", "report.csv", "text/csv",
                "名前,計測値\n体重,70\n".getBytes(StandardCharsets.UTF_8));

        List<Row> rows = upload.upload(csv);
        assertEquals(List.of("名前", "体重"), rows.stream().map(Row::getLabel).toList());
        assertEquals(List.of("計測値", "70"), rows.stream().map(Row::getValue).toList());
    }

    /** 欠けた列を誤ってストレージに入れないよう、異なる列数を検出することを確認する。 */
    @Test
    void rejectsRecordsWithMissingColumns() {
        var error = assertThrows(BaseException.class, () -> new Reader().read("体重"));
        assertEquals(CommonErrorCode.FILE_UPLOAD_ERROR, error.getErrorCode());
    }

    /**
     * 構成とモデル注釈に応じてCSVのヘッダー、本文、フッターを整形することを確認する。
     *
     * @throws BaseException
     *     検証用CSVを書き出せない場合
     */
    @Test
    void writesConfiguredHeaderFooterAndEnclosure() throws BaseException {
        CsvConfig config = new CsvConfigBuilder("report.csv", ".")
                .hasHeader(true).hasFooter(true).hasEnclosure(true)
                .csvFileChar(CsvFileChar.of("'")).build();
        CsvDownloadService<Row> download = (printWriter, conf, rows) -> {
            try (Writer writer = new Writer(conf, printWriter)) {
                writer.execute(rows);
                writer.flush();
            }
        };
        Row row = new Row();
        row.setLabel("体重");
        row.setValue("70");

        StringWriter output = new StringWriter();
        download.download(new PrintWriter(output), config, List.of(row));
        assertEquals(String.join(StringUtil.NEW_LINE, "'項目','値'", "'体重','70'", "'以上',''"),
                output.toString());
        assertEquals(Charset.UTF_8, config.getCharset());
        assertEquals("report.csv", config.getFileName());
    }

    /**
     * 検証用CSVの列順とヘッダー、フッターを定義するモデル。
     *
     * @version 1.0.0
     */
    @CsvDownloadModel(headerNames = { "項目", "値" }, footerNames = { "以上", "" })
    public static class Row implements BaseCsvModel {
        /** 計測項目名を格納する第1列。 */
        private String label;
        /** 計測値を格納する第2列。 */
        private String value;

        /**
         * CSVのラベル列の値を取得する。
         *
         * @return CSV上の項目名
         */
        public String getLabel() {
            return label;
        }

        /**
         * CSVのラベル列に対応する値を設定する。
         *
         * @param label
         *     第1列から取り込む項目名
         */
        public void setLabel(String label) {
            this.label = label;
        }

        /**
         * CSVの値列に対応する数値を取得する。
         *
         * @return CSV上の計測値
         */
        public String getValue() {
            return value;
        }

        /**
         * 入出力するCSVの値列に対応する数値を設定する。
         *
         * @param value
         *     第2列から取り込む計測値
         */
        public void setValue(String value) {
            this.value = value;
        }
    }

    /**
     * CSVのリフレクションによるマッピングを行モデルへ適用する。
     *
     * @version 1.0.0
     */
    public static class Reader extends CsvReader<Row> {
    }

    /**
     * CSV行の書き出しを二列の検証用データへ適用する。
     *
     * @version 1.0.0
     */
    public static class Writer extends CsvWriter<Row> {

        /**
         * 検証用の出力先とCSV構成を設定する。
         *
         * @param config
         *     囲み文字や見出しの設定
         * @param writer
         *     出力先のライター
         */
        public Writer(CsvConfig config, PrintWriter writer) {
            super(config, writer);
        }

        @Override
        protected void writeData(StringJoiner output, Row row) {
            StringJoiner columns = new StringJoiner(StringUtil.COMMA);
            write(columns, row.getLabel());
            write(columns, row.getValue());
            output.add(columns.toString());
        }
    }
}
