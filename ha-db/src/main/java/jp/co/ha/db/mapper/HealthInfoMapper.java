package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.HealthInfoCountCondition;
import jp.co.ha.db.condition.HealthInfoPeriodCondition;
import jp.co.ha.db.dto.AiHealthMeasurement;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.DailyMeasurement;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報の検索・件数取得・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface HealthInfoMapper {

    /**
     * 連続する前期間と分析期間の日別最終値を、腹囲と更新情報を含めて取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param from
     *     前期間の初日
     * @param until
     *     分析期間の末日の翌日（含まない）
     * @return 測定日時昇順の有効な日別記録
     */
    List<AiHealthMeasurement> findAnalysisMeasurements(@Param("seqUserId") long seqUserId,
            @Param("from") LocalDate from, @Param("until") LocalDate until);

    /**
     * 本人の分析用期間と週月比較用期間に含まれる各日の最終記録を取得する。
     *
     * @param seqUserId
     *     所有者ID
     * @param start
     *     分析用期間の初日
     * @param end
     *     分析用期間の末日の翌日
     * @param comparisonStart
     *     比較用期間の初日
     * @param comparisonEnd
     *     比較用期間の末日の翌日
     * @return 測定日昇順の有効な記録
     */
    List<DailyMeasurement> findDailyMeasurements(@Param("seqUserId") Long seqUserId,
            @Param("start") LocalDate start, @Param("end") LocalDate end,
            @Param("comparisonStart") LocalDate comparisonStart, @Param("comparisonEnd") LocalDate comparisonEnd);

    /**
     * 全列を指定して登録し、DBが採番した主キーをrowのseqHealthInfoIdに書き戻す。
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
     *     健康情報作成日時の下限（含む）
     * @param to
     *     健康情報作成日時の上限（含む）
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
     *     健康情報作成日時の下限（含む）
     * @param to
     *     健康情報作成日時の上限（含む）
     * @return 登録日昇順の日別件数
     */
    List<CompositeMonthlyRegData> selectDailyHealthInfoCounts(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * 登録日時を基準に全利用者の未削除の健康情報を数える。
     *
     * @param from
     *     登録日時の下限（含む）
     * @param toExclusive
     *     登録日時の上限（含まない）
     * @return 登録件数
     */
    long countActiveRegisteredBetween(@Param("from") LocalDateTime from,
            @Param("toExclusive") LocalDateTime toExclusive);

    /**
     * 期間内の有効な健康情報を取得する。ユーザIDがnullなら全利用者を対象とする。
     *
     * @param period
     *     ユーザIDと健康情報作成日時の範囲
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<HealthInfo> findActiveInPeriod(@Param("period") HealthInfoPeriodCondition period,
            @Param("option") SelectOption option);

    /**
     * 期間内の有効な健康情報をユーザ指定で数える。
     *
     * @param period
     *     ユーザIDと健康情報作成日時の範囲
     * @return 該当件数。ユーザIDが未指定の場合は0件
     */
    long countActiveInPeriod(HealthInfoPeriodCondition period);

    /**
     * 本人の有効な健康情報を健康情報IDで取得する。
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
     * 指定されたユーザIDと健康情報IDで絞り込んで有効な健康情報を数える。
     *
     * @param condition
     *     件数取得に用いるユーザIDと健康情報ID
     * @return 該当件数
     */
    long countActive(HealthInfoCountCondition condition);

    /**
     * 本人の有効な健康情報を上限件数まで取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<HealthInfo> findActiveBySeqUserId(
            @Param("seqUserId") Long seqUserId,
            @Param("option") SelectOption option);

    /**
     * 本人の有効な健康情報のうち健康情報IDが最大の行を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 検索結果。該当しない場合はnull
     */
    HealthInfo findLatestActiveBySeqUserId(@Param("seqUserId") Long seqUserId);

    /**
     * 指定した健康情報IDより前の本人の有効な健康情報を取得する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<HealthInfo> findPreviousActiveBySeqUserId(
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

    /**
     * 本人の測定日と所有者を更新前に固定する。
     *
     * @param row
     *     部分更新のキーと所有者
     * @return 更新前の分析対象。対象外ならnull
     */
    HealthInfo lockMeasurement(HealthInfo row);
}
