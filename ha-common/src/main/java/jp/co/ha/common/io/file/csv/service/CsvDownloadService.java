package jp.co.ha.common.io.file.csv.service;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_WRITE_ERROR;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.util.MimeTypeUtils;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;

/**
 * CSVダウンロードの応答設定と出力処理を共通化する。
 *
 * @param <T>
 *     CSVモデル
 * @version 1.0.0
 */
public interface CsvDownloadService<T> {

    /**
     * UTF-8の添付ファイルとしてCSVを返す。
     *
     * @param response
     *     ダウンロード応答
     * @param options
     *     ファイルと出力条件
     * @param rows
     *     出力順の明細
     * @throws BaseException
     *     応答への書き込みに失敗した場合
     */
    default void download(HttpServletResponse response, CsvDownloadOptions options,
            List<T> rows) throws BaseException {
        response.setContentType(MimeTypeUtils.APPLICATION_OCTET_STREAM_VALUE + ";charset="
                + StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                "attachment; filename=" + options.file().getFileName());
        try {
            download(response.getWriter(), options, rows);
        } catch (IOException e) {
            throw new SystemException(FILE_WRITE_ERROR, "ファイルの出力処理に失敗しました", e);
        }
    }

    /**
     * 利用者の指定に従いCSVを出力する。
     *
     * @param writer
     *     出力先
     * @param options
     *     ファイルと出力条件
     * @param rows
     *     出力順の明細
     * @throws BaseException
     *     出力に失敗した場合
     */
    void download(PrintWriter writer, CsvDownloadOptions options, List<T> rows)
            throws BaseException;
}
