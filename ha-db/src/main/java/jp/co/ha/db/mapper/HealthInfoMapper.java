package jp.co.ha.db.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.custom.CompositeHealthInfo;
import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;

/**
 * 健康情報の検索・件数取得・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface HealthInfoMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(HealthInfo row);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(HealthInfo row);

    /**
     * 期間内の未削除の健康情報を健康情報IDの昇順でバッチ用に抽出する。
     *
     * @param from
     *     登録日時の下限（含む）
     * @param to
     *     登録日時の上限（含む）
     * @param offset
     *     読み飛ばす件数
     * @param pageSize
     *     一度に取得する最大件数
     * @return 指定ページの健康情報
     */
    List<HealthInfo> selectByHealthInfoRegDate(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("_skiprows") int offset, @Param("_pagesize") int pageSize);

    /**
     * 月次グラフ用に、期間内に登録のある日ごとに未削除の健康情報を数える。
     *
     * @param from
     *     登録日時の下限（含む）
     * @param to
     *     登録日時の上限（含む）
     * @return 登録日昇順の日別件数
     */
    List<CompositeMonthlyRegData> selectDailyHealthInfoCounts(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * 期間内の有効な健康情報を取得する。ユーザIDがnullなら全利用者を対象とする。
     *
     * @param seqUserId
     *     ユーザID
     * @param from
     *     開始日時（含む）
     * @param to
     *     終了日時（含む）
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<HealthInfo> findActiveInPeriod(
            @Param("seqUserId") Long seqUserId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("option") SelectOption option);

    /**
     * ユーザの期間内の有効な健康情報を数える。
     *
     * @param seqUserId
     *     ユーザID
     * @param from
     *     開始日時（含む）
     * @param to
     *     終了日時（含む）
     * @return 該当件数
     */
    long countActiveInPeriod(
            @Param("seqUserId") Long seqUserId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /**
     * 本人の有効な健康情報をIDで取得する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 検索結果の一覧
     */
    List<HealthInfo> findActiveByIdAndUser(
            @Param("seqHealthInfoId") Long seqHealthInfoId,
            @Param("seqUserId") Long seqUserId);

    /**
     * 指定されたIDで絞り込んで有効な健康情報を数える。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 該当件数
     */
    long countActive(@Param("seqHealthInfoId") Long seqHealthInfoId, @Param("seqUserId") Long seqUserId);

    /**
     * 本人の有効な健康情報を上限件数まで取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<HealthInfo> findActiveByUserId(
            @Param("seqUserId") Long seqUserId,
            @Param("option") SelectOption option);

    /**
     * 本人の有効な健康情報のうち最大IDの行を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 検索結果。該当しない場合はnull
     */
    HealthInfo findLatestActiveByUserId(@Param("seqUserId") Long seqUserId);

    /**
     * 指定IDより前の本人の有効な健康情報を取得する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<HealthInfo> findPreviousActiveByUserId(
            @Param("seqHealthInfoId") Long seqHealthInfoId,
            @Param("seqUserId") Long seqUserId,
            @Param("option") SelectOption option);

    /**
     * 健康情報とBMI範囲マスタの複合Entityを検索する
     *
     * @param key
     *     健康情報とBMI範囲マスタの複合Entityキー
     * @return 健康情報とBMI範囲マスタの複合Entity
     */
    CompositeHealthInfo findActiveDetail(CompositeHealthInfoKey key);

    /**
     * 未削除の一覧を関連情報とともに取得する。
     *
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<CompositeHealthInfo> findActiveDetails(@Param("option") SelectOption option);
}
