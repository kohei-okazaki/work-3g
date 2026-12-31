package jp.co.ha.batch.base;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;
import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * 食品取込・出力と日次一括起動で処理対象日と実行識別子を検証する。
 *
 * @version 1.0.0
 */
@Component
public final class DailyJobParametersValidator implements JobParametersValidator {

    /** 版、取込ID、保存先は外部から指定させない */
    private static final Set<String> KEYS = Set.of("run.id", "d", "scheduledTime");
    /** 定時実行の許可判定に使う環境 */
    private final Environment environment;
    /** 取込と出力の共通バケット */
    private final String bucket;

    /**
     * @param system
     *     実行環境
     * @param aws
     *     共通の接続設定
     */
    public DailyJobParametersValidator(SystemProperties system, AwsProperties aws) {
        this.environment = system.environment();
        this.bucket = aws.backet();
    }

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        for (var parameter : parameters) {
            if (!KEYS.contains(parameter.name()) || !(parameter.value() instanceof String)
                    || !parameter.identifying()) {
                throw new InvalidJobParametersException("日次処理の識別パラメータが不正です");
            }
        }
        String date = parameters.getString("d");
        String time = parameters.getString("scheduledTime");
        String runId = parameters.getString("run.id");
        if (bucket == null || bucket.isBlank() || runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}")
                || (time == null ? date == null || !date.matches("[1-9][0-9]{7}")
                        : environment != Environment.DEV || date != null || !"scheduled".equals(runId))) {
            throw new InvalidJobParametersException("バケット、処理対象日または実行識別子が不正です");
        }
        try {
            targetDate(parameters);
        } catch (DateTimeException e) {
            throw new InvalidJobParametersException("処理対象日または予定時刻が不正です");
        }
    }

    /**
     * 定時実行では配送時刻によらず日本時間の予定日の前日を使う。
     *
     * @param parameters
     *     形式を確認した起動引数
     * @return 処理対象日
     */
    public static LocalDate targetDate(JobParameters parameters) {
        String time = parameters.getString("scheduledTime");
        return time == null ? LocalDate.parse(parameters.getString("d"), DateTimeFormatter.BASIC_ISO_DATE)
                : scheduledDate(time).minusDays(1);
    }

    /**
     * タイムゾーン付きの予定時刻を日本の暦日に変換する。
     *
     * @param time
     *     Scheduler の予定時刻
     * @return 日本時間の予定日
     * @throws DateTimeException
     *     オフセットがない、または日時が不正な場合
     */
    static LocalDate scheduledDate(String time) {
        return OffsetDateTime.parse(time).atZoneSameInstant(ZoneId.of("Asia/Tokyo")).toLocalDate();
    }
}
