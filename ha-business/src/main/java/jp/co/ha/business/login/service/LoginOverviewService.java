package jp.co.ha.business.login.service;

import java.math.BigDecimal;
import java.util.List;

import jp.co.ha.business.healthinfo.type.HealthInfoStatus;
import jp.co.ha.business.login.dto.AnalysisPeriod;
import jp.co.ha.business.login.dto.HealthAnalysis;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ログイン後の登録状況と目標の取得。
 *
 * @version 1.0.0
 */
public interface LoginOverviewService {

    /**
     * 直近二回の登録を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 新しい順の健康情報
     */
    List<HealthInfo> latest(Long seqUserId);

    /**
     * グラフ対象の直近十件を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return グラフの対象
     */
    List<HealthInfo> graph(Long seqUserId);

    /**
     * 有効な目標を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 利用者の目標。未設定ならnull
     */
    UserHealthGoal goal(Long seqUserId);

    /**
     * 本人の最新記録と表示期間の統計を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param period
     *     表示期間
     * @param latest
     *     本人の最新記録
     * @param goal
     *     現在の目標。未設定ならnull
     * @return 期間統計と比較結果
     */
    HealthAnalysis analyze(Long seqUserId, AnalysisPeriod period, HealthInfo latest, UserHealthGoal goal);

    /**
     * 本日の登録状況を判定する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 未登録の場合は true
     */
    boolean needsNotice(Long seqUserId);

    /**
     * 登録時と同じ体重増減区分を判定する。
     *
     * @param latest
     *     最新体重
     * @param previous
     *     前回体重
     * @return 増減区分
     */
    HealthInfoStatus status(BigDecimal latest, BigDecimal previous);

    /**
     * 入力精度を維持して体重差を求める。
     *
     * @param target
     *     比較対象
     * @param latest
     *     最新体重
     * @return 符号付き体重差
     */
    BigDecimal difference(BigDecimal target, BigDecimal latest);
}
