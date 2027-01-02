package jp.co.ha.batch.base;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Set;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;
import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * 食品取込の手動実行と定期実行を識別する。取込元の指定は受け付けない。
 *
 * @version 1.0.0
 */
@Component
public final class NutritionImportJobParametersValidator implements JobParametersValidator {

    /** 手動実行の識別子と定期実行の予定時刻 */
    private static final Set<String> KEYS = Set.of("run.id", "scheduledTime");
    /** 定期実行を許可する環境の判定に使用する */
    private final Environment environment;
    /** 承認済み原本の取得先 */
    private final String bucket;

    /**
     * @param system
     *     実行環境
     * @param aws
     *     共通の接続設定
     */
    public NutritionImportJobParametersValidator(SystemProperties system, AwsProperties aws) {
        this.environment = system.environment();
        this.bucket = aws.backet();
    }

    @Override
    public void validate(JobParameters parameters) throws InvalidJobParametersException {
        if (bucket == null || bucket.isBlank()) {
            throw new InvalidJobParametersException("食品取込のバケットが未設定です");
        }
        validateLaunch(parameters, environment);
    }

    /**
     * ECS の再配送判定前にも、同一性を判定するパラメータだけを許可する。
     *
     * @param parameters
     *     起動引数
     * @param environment
     *     実行環境
     * @throws InvalidJobParametersException
     *     手動または定期実行の引数が不正な場合
     */
    static void validateLaunch(JobParameters parameters, Environment environment) throws InvalidJobParametersException {
        for (var parameter : parameters) {
            if (!KEYS.contains(parameter.name()) || !(parameter.value() instanceof String)
                    || !parameter.identifying()) {
                throw new InvalidJobParametersException("食品取込の識別パラメータが不正です");
            }
        }
        String runId = parameters.getString("run.id");
        String time = parameters.getString("scheduledTime");
        if (time == null) {
            if (runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}") || "scheduled".equals(runId)) {
                throw new InvalidJobParametersException("食品取込の手動実行 ID が不正です");
            }
            return;
        }
        if (environment != Environment.DEV || !"scheduled".equals(runId)) {
            throw new InvalidJobParametersException("食品取込の定期実行の指定が不正です");
        }
        try {
            OffsetDateTime.parse(time);
        } catch (DateTimeParseException _) {
            throw new InvalidJobParametersException("食品取込の予定時刻が不正です");
        }
    }
}
