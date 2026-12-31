package jp.co.ha.business.aihealth.dto;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 受付日または定期実行の予定日を一度だけ確定し、全分野で共有する期間を表す。
 *
 * @version 1.0.0
 */
public final class AiHealthAnalysisPeriod {

    /** 日付の境界を決めるタイムゾーン */
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    /** 週間または月間の日数 */
    private final int days;
    /** 当日分を含む最終日 */
    private final LocalDate end;

    /**
     * 前期間も食事・運動の登録可能日内に限定する。
     *
     * @param days
     *     対象日数
     * @param end
     *     末日
     * @throws IllegalArgumentException
     *     日数または日付が範囲外の場合
     */
    private AiHealthAnalysisPeriod(int days, LocalDate end) {
        if ((days != 7 && days != 30) || end.getYear() < 1001 || end.getYear() > 9999
                || end.minusDays(2L * days - 1).getYear() < 1001) {
            throw new IllegalArgumentException("分析期間が範囲外です。");
        }
        this.days = days;
        this.end = end;
    }

    /**
     * 手動分析は日本の受付日を末日とする。
     *
     * @param days
     *     7または30
     * @param clock
     *     受付時の時計
     * @return 受付当日までの期間
     * @throws IllegalArgumentException
     *     日数または日付が範囲外の場合
     */
    public static AiHealthAnalysisPeriod manual(int days, Clock clock) {
        return new AiHealthAnalysisPeriod(days, LocalDate.now(clock.withZone(TOKYO)));
    }

    /**
     * 定期分析では再実行でも当初の予定日を使う。
     *
     * @param days
     *     7または30
     * @param scheduledDate
     *     予定時刻の日本日付
     * @param clock
     *     実行時の時計
     * @return 予定日の前日までの期間
     * @throws IllegalArgumentException
     *     日数または予定日が範囲外の場合
     */
    public static AiHealthAnalysisPeriod scheduled(int days, LocalDate scheduledDate, Clock clock) {
        if (scheduledDate == null || scheduledDate.getYear() < 1001
                || scheduledDate.isAfter(LocalDate.now(clock.withZone(TOKYO)))) {
            throw new IllegalArgumentException("定期分析の予定日が範囲外です。");
        }
        return new AiHealthAnalysisPeriod(days, scheduledDate.minusDays(1));
    }

    /**
     * 対象と前期間で同じ日数を返す。
     *
     * @return 対象日数
     */
    public int days() {
        return days;
    }

    /**
     * 対象期間の初日を求める。
     *
     * @return 初日
     */
    public LocalDate start() {
        return end.minusDays(days - 1L);
    }

    /**
     * 確定済みの対象期間末日を返す。
     *
     * @return 末日
     */
    public LocalDate end() {
        return end;
    }

    /**
     * 直前の同日数の初日を求める。
     *
     * @return 前期間初日
     */
    public LocalDate previousStart() {
        return start().minusDays(days);
    }

    /**
     * 対象期間の直前を求める。
     *
     * @return 前期間末日
     */
    public LocalDate previousEnd() {
        return start().minusDays(1);
    }

    /**
     * 保存済みの分析と同じ対象期間・比較期間を復元する。
     *
     * @param periodType
     *     週間または月間
     * @param end
     *     保存済みの対象終了日
     * @return 照合する期間
     * @throws IllegalArgumentException
     *     分析区分または期間が不正な場合
     */
    public static AiHealthAnalysisPeriod ending(String periodType, LocalDate end) {
        return new AiHealthAnalysisPeriod(switch (periodType) {
        case "WEEKLY" -> 7;
        case "MONTHLY" -> 30;
        default -> throw new IllegalArgumentException("分析区分が不正です");
        }, end);
    }
}
