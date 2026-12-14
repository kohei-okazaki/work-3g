package jp.co.ha.business.healthInfo.service.impl;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_WRITE_ERROR;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.io.file.csv.model.HealthInfoCsvDownloadModel;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.util.FileUtil;

/**
 * 健康情報照会のCSV応答を出力し、S3保存用のUTF-8ファイルを作成する。
 *
 * @version 1.0.0
 */
@Service("referenceDownloadCsv")
public class HealthInfoReferCsvDownloadServiceImpl extends HealthInfoCsvDownloadServiceImpl {

    @Override
    public void download(PrintWriter writer, CsvDownloadOptions options,
            List<HealthInfoCsvDownloadModel> rows) throws BaseException {
        super.download(writer, options, rows);
        var directory = options.file().getParent();
        if (directory != null && Files.notExists(directory)) {
            FileUtil.mkdir(directory.toString());
        }
        try (var file = Files.newBufferedWriter(options.file());
                var printer = options.format().print(file)) {
            write(printer, options, rows);
            printer.println();
        } catch (IOException e) {
            throw new BusinessException(FILE_WRITE_ERROR, "ファイルの書き込みに失敗しました", e);
        }
    }
}
