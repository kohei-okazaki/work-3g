package jp.co.ha.business.login.dto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * 両端の暦日を含む健康情報の分析期間。
 *
 * @param start
 *     初日
 * @param end
 *     末日
 * @version 1.0.0
 */
public record AnalysisPeriod(LocalDate start, LocalDate end) {

    /**
     * 画面の期間指定から分析期間を決定する。
     *
     * @param preset
     *     日数、year、customのいずれか。省略時は30日
     * @param from
     *     任意期間の開始日
     * @param to
     *     任意期間の終了日
     * @param today
     *     当日
     * @return 分析期間
     * @throws IllegalArgumentException
     *     選択肢または期間が対象外の場合
     * @throws java.time.format.DateTimeParseException
     *     日付の形式が不正な場合
     */
    public static AnalysisPeriod resolve(String preset, String from, String to, LocalDate today) {
        AnalysisPeriod period = switch (preset) {
        case "7", "30", "90" -> new AnalysisPeriod(today.minusDays(Integer.parseInt(preset) - 1L), today);
        case "year" -> new AnalysisPeriod(today.minusYears(1).plusDays(1), today);
        case "custom" -> new AnalysisPeriod(LocalDate.parse(from == null ? "" : from),
                LocalDate.parse(to == null ? "" : to));
        case null -> new AnalysisPeriod(today.minusDays(29), today);
        default -> throw new IllegalArgumentException("対象外の期間です。");
        };
        if (period.start.getYear() < 1001 || period.end.isAfter(today)
                || period.days() < 1 || period.days() > 366) {
            throw new IllegalArgumentException("分析期間が範囲外です。");
        }
        return period;
    }

    /**
     * 登録率の分母となる暦日数を返す。
     *
     * @return 期間の日数
     */
    public long days() {
        return ChronoUnit.DAYS.between(start, end) + 1;
    }

    /**
     * 前期間と初日の移動平均の双方に必要な取得開始日を返す。
     *
     * @return 検索の初日
     */
    public LocalDate queryStart() {
        return start.minusDays(Math.max(days(), 29));
    }
}
