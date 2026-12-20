package jp.co.ha.business.healthinfo.service;

import java.util.List;
import java.util.Optional;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 本人の健康情報の照会、件数と出力対象の確認。
 *
 * @version 1.0.0
 */
public interface HealthHistoryService {

    /**
     * 前回の登録を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 最新の健康情報
     */
    Optional<HealthInfo> latest(Long seqUserId);

    /**
     * ユーザの健康情報ファイル設定を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 健康情報ファイル設定
     */
    HealthInfoFileSetting settings(Long seqUserId);

    /**
     * 健康情報IDと所有者のユーザIDを指定して健康情報を取得する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 該当する健康情報
     */
    CompositeHealthInfo detail(Long seqHealthInfoId, Long seqUserId);

    /**
     * 本人が登録した出力対象を検証する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 出力対象
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    List<HealthInfo> forDownload(Long seqHealthInfoId, Long seqUserId) throws BaseException;

    /**
     * 健康情報IDまたは健康情報作成日時の範囲で本人の健康情報を検索する。
     *
     * @param searchCriteria
     *     検索条件
     * @param seqUserId
     *     ユーザID
     * @param selectOption
     *     並び順と取得範囲
     * @return 照会結果
     */
    List<HealthInfo> find(HealthInfoReferenceDto searchCriteria, Long seqUserId, SelectOption selectOption);

    /**
     * 一覧と同じ健康情報ID・健康情報作成日時の条件で集計する。
     *
     * @param searchCriteria
     *     検索条件
     * @param seqUserId
     *     ユーザID
     * @return 本人の登録件数
     */
    long count(HealthInfoReferenceDto searchCriteria, Long seqUserId);
}
