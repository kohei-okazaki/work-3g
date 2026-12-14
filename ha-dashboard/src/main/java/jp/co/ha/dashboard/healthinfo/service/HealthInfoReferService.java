package jp.co.ha.dashboard.healthinfo.service;

import java.util.List;

import org.springframework.data.domain.Pageable;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.io.file.csv.model.HealthInfoCsvDownloadModel;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報照会画面サービスインターフェース
 *
 * @version 1.0.0
 */
public interface HealthInfoReferService {

    /**
     * 健康情報 ID または登録日で絞り込み、利用者の健康情報の件数を取得する。
     *
     * @param dto
     *     健康情報照会DTO
     * @param seqUserId
     *     ユーザID
     * @return 検索条件に一致する健康情報の件数
     * @throws BaseException
     *     検索条件に該当する健康情報の件数を取得できない場合
     */
    long getCount(HealthInfoReferenceDto dto, Long seqUserId)
            throws BaseException;

    /**
     * 利用者の健康情報を検索し、登録日時を画面表示用の形式に整形する。
     *
     * @param dto
     *     健康情報照会DTO
     * @param seqUserId
     *     ユーザID
     * @param pageable
     *     対象ページの取得位置、件数、並び順を指定する条件
     * @return 照会画面に表示する健康情報のリスト
     * @throws BaseException
     *     指定条件で健康情報を検索できない場合
     */
    List<HealthInfoReferenceDto> getHealthInfoResponseList(HealthInfoReferenceDto dto,
            Long seqUserId, Pageable pageable) throws BaseException;

    /**
     * 結果照会CSVモデルリストに変換する
     *
     * @param seqUserId
     *     ユーザID
     * @param resultList
     *     健康情報照会レスポンスリスト
     * @return 検索結果を利用者別の CSV に出力するための行データのリスト
     */
    List<HealthInfoCsvDownloadModel> toModelList(Long seqUserId,
            List<HealthInfoReferenceDto> resultList);

    /**
     * 指定した健康情報ファイル設定からCSV設定情報を返す
     *
     * @param entity
     *     健康情報ファイル設定
     * @return CSV設定情報
     * @throws BaseException
     *     照会結果の CSV 出力設定を構築できない場合
     */
    CsvDownloadOptions getCsvDownloadOptions(HealthInfoFileSetting entity) throws BaseException;

}
