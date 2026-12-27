package jp.co.ha.batch.nutrition;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;
import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * 実行 ID、配置日と取得元をジョブ開始前に検証する。
 *
 * @version 1.0.0
 */
@Component
public final class NutritionImportValidator implements JobParametersValidator {

    /** 版・訂正順・チェックサムは外部入力を受け付けない */
    private static final Set<String> KEYS = Set.of("run.id", "targetDate", "requestId",
            "objectKey", "scheduledTime", "export", "retryOf");
    /** 定時起動を許可する実行環境 */
    private final Environment environment;
    /** 共通設定のバケット名 */
    private final String bucket;
    /** 承認済みの本表名 */
    private final Set<String> names;

    /**
     * 認証方式と同じ環境設定、許可バケットと原本名を固定する。
     *
     * @param system
     *     実行環境
     * @param aws
     *     共通の接続設定
     * @param revisions
     *     承認済みの原本定義
     */
    NutritionImportValidator(SystemProperties system, AwsProperties aws, List<FoodTableRevision> revisions) {
        this.environment = system.environment();
        this.bucket = aws.backet();
        this.names = revisions.stream().map(FoodTableRevision::fileName).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        for (var parameter : parameters) {
            if (!KEYS.contains(parameter.name()) || !(parameter.value() instanceof String)
                    || !parameter.identifying()) {
                throw new InvalidJobParametersException("栄養情報取込の識別パラメータが不正です");
            }
        }
        String date = parameters.getString("targetDate");
        String requestId = parameters.getString("requestId");
        String runId = parameters.getString("run.id");
        if (bucket == null || bucket.isBlank()
                || requestId == null || !requestId.matches("[a-zA-Z0-9_-]{1,128}")
                || runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}")) {
            throw new InvalidJobParametersException("配置日または実行識別子が不正です");
        }
        try {
            String time = parameters.getString("scheduledTime");
            if (time != null) {
                if (environment != Environment.DEV || names.isEmpty() || date != null
                        || parameters.getString("objectKey") != null || parameters.getString("retryOf") != null
                        || parameters.getString("export") != null) {
                    throw new InvalidJobParametersException("定時実行には予定時刻と識別子だけを指定してください");
                }
                scheduledDate(time);
                return;
            }
            if (date == null || !date.matches("[1-9][0-9]{7}")
                    || !"true".equals(parameters.getString("export", "true"))) {
                throw new InvalidJobParametersException("配置日または連携指定が不正です");
            }
            LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE);
            if (Long.parseLong(parameters.getString("retryOf", "1")) <= 0 || !acceptsSource(parameters, date)) {
                throw new InvalidJobParametersException("取込元または再試行元が不正です");
            }
        } catch (DateTimeParseException | NumberFormatException e) {
            throw new InvalidJobParametersException("配置日、取込元または再試行元の形式が不正です");
        }
    }

    /**
     * 配送遅延や日付境界に依存せず、予定時刻を日本時間に直した前日を返す。
     *
     * @param time
     *     Scheduler が渡す予定時刻
     * @return 対象の配置日
     */
    static LocalDate scheduledDate(String time) {
        return Instant.parse(time).atZone(ZoneId.of("Asia/Tokyo")).toLocalDate().minusDays(1);
    }

    /**
     * 手動実行は配置日直下の承認済み原本を要求する。
     *
     * @param parameters
     *     起動引数
     * @param date
     *     検証済みの配置日
     * @return 環境ごとの制約と共通の配置規則を満たす場合は true
     */
    private boolean acceptsSource(JobParameters parameters, String date) {
        String key = parameters.getString("objectKey");
        String prefix = "foods/import/" + date + "/";
        return key != null && key.startsWith(prefix) && names.contains(key.substring(prefix.length()));
    }
}
