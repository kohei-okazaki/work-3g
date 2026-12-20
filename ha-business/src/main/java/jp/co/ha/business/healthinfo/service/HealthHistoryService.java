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
     * @param id
     *     利用者 ID
     * @return 最新の健康情報
     */
    Optional<HealthInfo> latest(Long id);

    /**
     * 利用者の出力設定を取得する。
     *
     * @param id
     *     利用者 ID
     * @return 出力設定
     */
    HealthInfoFileSetting settings(Long id);

    /**
     * 所有者を指定して健康情報を取得する。
     *
     * @param recordId
     *     健康情報 ID
     * @param id
     *     利用者 ID
     * @return 該当する健康情報
     */
    CompositeHealthInfo detail(Long recordId, Long id);

    /**
     * 本人が登録した出力対象を検証する。
     *
     * @param recordId
     *     健康情報 ID
     * @param id
     *     利用者 ID
     * @return 出力対象
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    List<HealthInfo> forDownload(Long recordId, Long id) throws BaseException;

    /**
     * ID または登録期間で本人の健康情報を検索する。
     *
     * @param dto
     *     検索条件
     * @param id
     *     利用者 ID
     * @param option
     *     並び順と取得範囲
     * @return 照会結果
     */
    List<HealthInfo> find(HealthInfoReferenceDto dto, Long id, SelectOption option);

    /**
     * 一覧と同じ ID・期間条件で集計する。
     *
     * @param dto
     *     検索条件
     * @param id
     *     利用者 ID
     * @return 本人の登録件数
     */
    long count(HealthInfoReferenceDto dto, Long id);
}
