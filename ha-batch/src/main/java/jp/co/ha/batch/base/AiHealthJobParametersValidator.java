package jp.co.ha.batch.base;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Set;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;
import org.springframework.stereotype.Component;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;

/**
 * 週間・月間の定期分析の対象期間と実行識別子を検証する。
 *
 * @version 1.0.0
 */
@Component
public class AiHealthJobParametersValidator implements JobParametersValidator {

    /** 対象期間や利用枠の上書きを許可しない。 */
    private static final Set<String> KEYS = Set.of("analysisType", "d", "scheduledTime", "run.id");
    /** 配送先のローカル時刻に依存しない業務日付 */
    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    /** 未来日を判定する業務時計 */
    private final Clock clock;

    /**
     * 共通業務と同じ時計を使う。
     *
     * @param clock
     *     判定時刻
     */
    public AiHealthJobParametersValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        for (var parameter : parameters) {
            if (!KEYS.contains(parameter.name()) || !(parameter.value() instanceof String) || !parameter.identifying()) {
                throw new InvalidJobParametersException("定期分析の識別パラメータが不正です");
            }
        }
        String type = parameters.getString("analysisType");
        String day = parameters.getString("d");
        String time = parameters.getString("scheduledTime");
        String runId = parameters.getString("run.id");
        if (type == null || runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}")
                || (day == null) == (time == null)
                || day != null && (!day.matches("[1-9][0-9]{7}") || "scheduled".equals(runId))) {
            throw new InvalidJobParametersException("分析区分、終了日、予定時刻または実行識別子が不正です");
        }
        try {
            LocalDate base = baseDate(parameters);
            if (time != null && OffsetDateTime.parse(time).toInstant().isAfter(clock.instant())
                    || base.isAfter(LocalDate.now(clock.withZone(TOKYO)))) {
                throw new InvalidJobParametersException("定期分析の基準日または予定時刻が未来です");
            }
            AiHealthAnalysisPeriod.ending(type, base.minusDays(1));
        } catch (DateTimeException | IllegalArgumentException _) {
            throw new InvalidJobParametersException("分析区分、終了日または予定時刻が範囲外です");
        }
    }

    /**
     * 配送日によらず、終了日の翌日または予定時刻の日本日付を共通業務の基準日とする。
     *
     * @param parameters
     *     検証対象のジョブ引数
     * @return 基準日
     */
    public static LocalDate baseDate(JobParameters parameters) {
        return DailyJobParametersValidator.targetDate(parameters).plusDays(1);
    }
}
