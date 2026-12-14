package jp.co.ha.common.io.file.csv.service;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_READING_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.FILE_UPLOAD_ERROR;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;

/**
 * ヘッダーなしのUTF-8 CSVを読み込み、各レコードを業務モデルに変換する。
 *
 * @param <T>
 *     CSVの各行を格納するモデルの型
 * @version 1.0.0
 */
public interface CsvUploadService<T> {

    /**
     * 画面から送信されたCSVを読み込む。
     *
     * @param uploadFile
     *     アップロードファイル
     * @return 読み込み順のモデル一覧
     * @throws BaseException
     *     ファイルの読み込みまたは変換に失敗した場合
     */
    default List<T> upload(MultipartFile uploadFile) throws BaseException {
        try {
            return read(uploadFile.getInputStream());
        } catch (IOException e) {
            throw new SystemException(FILE_READING_ERROR, "ファイルの読込に失敗しました。", e);
        }
    }

    /**
     * 空行も検査対象として読み込み、成否にかかわらず入力を閉じる。
     *
     * @param input
     *     CSVの入力ストリーム
     * @return 読み込み順のモデル一覧
     * @throws BaseException
     *     CSV形式や文字コードが不正な場合、または読み込みに失敗した場合
     */
    default List<T> read(InputStream input) throws BaseException {
        try (var reader = new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder());
                var parser = CSVFormat.RFC4180.parse(reader)) {
            List<T> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                rows.add(toModel(record));
            }
            return rows;
        } catch (UncheckedIOException e) {
            // イテレータは構文エラーとストリームの読み込み失敗をラップする。
            if (e.getCause() instanceof CSVException) {
                throw new SystemException(FILE_UPLOAD_ERROR, "CSV形式が不正です。", e);
            }
            throw new SystemException(FILE_READING_ERROR, "ファイルの読込に失敗しました。", e);
        } catch (IOException e) {
            throw new SystemException(FILE_READING_ERROR, "ファイルの読込に失敗しました。", e);
        }
    }

    /**
     * 業務固有の列順でレコードを変換する。
     *
     * @param record
     *     明細レコード
     * @return 変換したモデル
     * @throws BaseException
     *     列数や形式が不正な場合
     */
    T toModel(CSVRecord record) throws BaseException;
}
