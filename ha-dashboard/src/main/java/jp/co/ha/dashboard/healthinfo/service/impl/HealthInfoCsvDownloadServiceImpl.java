package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_WRITE_ERROR;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.log.MaskExecutor;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;

/**
 * 登録・照会で共通の健康情報CSVを利用者の設定に従って出力する。
 *
 * @version 1.0.0
 */
@Service("healthInfoDownloadCsv")
public class HealthInfoCsvDownloadServiceImpl
        implements CsvDownloadService<HealthInfoCsvDownloadModel> {

    /** ヘッダーとフッターに表示する列名 */
    private static final List<String> COLUMNS = List.of("ユーザID", "身長", "体重", "BMI",
            "標準体重", "健康情報作成日時");

    @Override
    public void download(PrintWriter writer, CsvDownloadOptions options,
            List<HealthInfoCsvDownloadModel> rows) throws BaseException {
        try (CSVPrinter printer = options.format().print(writer)) {
            write(printer, options, rows);
            // 応答を閉じる前にフラッシュし、PrintWriterが保持する書き込みエラーを確認する。
            if (writer.checkError()) {
                throw new SystemException(FILE_WRITE_ERROR, "CSVの出力に失敗しました。");
            }
        } catch (IOException e) {
            throw new SystemException(FILE_WRITE_ERROR, "CSVの出力に失敗しました。", e);
        }
    }

    /**
     * HTTP応答に合わせてレコード間だけに改行を出力する。
     *
     * @param printer
     *     呼び出し元が管理するCSV出力先
     * @param options
     *     ファイルと出力条件
     * @param rows
     *     出力順の健康情報
     * @throws IOException
     *     書き込みに失敗した場合
     */
    protected void write(CSVPrinter printer, CsvDownloadOptions options,
            List<HealthInfoCsvDownloadModel> rows) throws IOException {
        boolean extended = rows.stream().anyMatch(row -> row.getBodyFatPercentage() != null
                || row.getMuscleMass() != null || row.getWaistCircumference() != null);
        var columns = new java.util.ArrayList<>(COLUMNS);
        if (extended) {
            columns.addAll(List.of("体脂肪率", "筋肉量", "腹囲", "体脂肪量", "除脂肪体重"));
        }
        boolean hasRecord = false;
        if (options.hasHeader()) {
            for (String column : columns) {
                printer.print(column);
            }
            hasRecord = true;
        }
        boolean mask = options.useMask();
        for (var row : rows) {
            if (hasRecord) {
                printer.println();
            }
            printer.print(row.getSeqUserId());
            printer.print(mask ? MaskExecutor.MASK : row.getHeight());
            printer.print(mask ? MaskExecutor.MASK : row.getWeight());
            printer.print(mask ? MaskExecutor.MASK : row.getBmi());
            printer.print(mask ? MaskExecutor.MASK : row.getStandardWeight());
            printer.print(DateTimeUtil.toString(row.getHealthInfoRegDate(), YYYYMMDDHHMMSS));
            if (extended) {
                printer.print(mask ? MaskExecutor.MASK : row.getBodyFatPercentage());
                printer.print(mask ? MaskExecutor.MASK : row.getMuscleMass());
                printer.print(mask ? MaskExecutor.MASK : row.getWaistCircumference());
                printer.print(mask ? MaskExecutor.MASK : row.getBodyFatMass());
                printer.print(mask ? MaskExecutor.MASK : row.getLeanBodyMass());
            }
            hasRecord = true;
        }
        if (options.hasFooter()) {
            if (hasRecord) {
                printer.println();
            }
            for (String column : columns) {
                printer.print(column);
            }
        }
    }
}
