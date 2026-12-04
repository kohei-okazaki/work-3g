package jp.co.ha.common.io.file.csv.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.model.BaseCsvModel;

/**
 * アップロードされたCSVファイルを読み取り、行ごとのモデルに変換する。
 *
 * @param <T>
 *     CSVの各行を格納するモデルの型
 * @version 1.0.0
 */
public interface CsvUploadService<T extends BaseCsvModel> {

    /**
     * アップロードファイルを解析し、CSVモデルリストを返す
     *
     * @param uploadFile
     *     読み取るCSVのアップロードファイル
     * @return CSVの各行を変換したモデルの一覧
     * @throws BaseException
     *     ファイルを読み込めないか、行をモデルへ変換できない場合
     */
    List<T> upload(MultipartFile uploadFile) throws BaseException;

}
