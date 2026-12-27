package jp.co.ha.batch.nutrition;

import java.nio.file.InvalidPathException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Set;

import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersValidator;

/**
 * 実行 ID、配置日と取得元をジョブ開始前に検証する。
 *
 * @version 1.0.0
 */
public final class NutritionImportValidator implements JobParametersValidator {

    /** 版・訂正順・チェックサムは外部入力を受け付けない */
    private static final Set<String> KEYS = Set.of("run.id", "targetDate", "requestId", "filePath",
            "bucketName", "objectKey", "versionId", "eventId", "retryOf");
    /** 起動元の検査に使う環境別の入出力 */
    private final NutritionImportFiles files;

    /**
     * 実行環境ごとの許可条件を受け取る。
     *
     * @param files
     *     実行環境で許可する入出力
     */
    NutritionImportValidator(NutritionImportFiles files) {
        this.files = files;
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
        if (date == null || !date.matches("[1-9][0-9]{7}")
                || requestId == null || !requestId.matches("[a-zA-Z0-9_-]{1,128}")
                || runId == null || !runId.matches("[a-zA-Z0-9._-]{1,128}")) {
            throw new InvalidJobParametersException("配置日または実行識別子が不正です");
        }
        try {
            LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE);
            if (Long.parseLong(parameters.getString("retryOf", "1")) <= 0 || !files.accepts(parameters)) {
                throw new InvalidJobParametersException("取込元または再試行元が不正です");
            }
        } catch (DateTimeParseException | InvalidPathException | NumberFormatException e) {
            throw new InvalidJobParametersException("配置日、取込元または再試行元の形式が不正です");
        }
    }
}
