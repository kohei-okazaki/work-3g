package jp.co.ha.dashboard.aihealth.form;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

/**
 * 画面で確認した分析条件。本人のIDは受け取らない。
 *
 * @param days
 *     分析日数
 * @param end
 *     日本時間の対象末日
 * @param generation
 *     同意世代
 * @param confirmed
 *     分析実行を確認した場合はtrue
 * @version 1.0.0
 */
public record AiHealthRunForm(Integer days, @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
        Long generation, Boolean confirmed) {

    /**
     * 期間の改変や未確認の要求を拒否する。
     *
     * @return 実行に必要な項目がそろっていればtrue
     */
    public boolean valid() {
        return days != null && (days == 7 || days == 30) && end != null && generation != null
                && Boolean.TRUE.equals(confirmed);
    }
}
