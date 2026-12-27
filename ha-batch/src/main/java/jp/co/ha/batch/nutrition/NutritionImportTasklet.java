package jp.co.ha.batch.nutrition;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import jp.co.ha.business.food.service.FoodImportService;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodImportHistory;
import tools.jackson.databind.json.JsonMapper;

/**
 * 取得と解析を取込履歴に結び付け、確定後の結果を起動元に返す。
 *
 * @version 1.0.0
 */
@Component
public class NutritionImportTasklet implements Tasklet {

    /** 入力や例外本文を含めず、照合用の ID と件数を記録する */
    private static final Logger logger = LoggerFactory.getLogger(NutritionImportTasklet.class);
    /** 食品行を読めなかった場合の件数 */
    private static final FoodImportCounts EMPTY = new FoodImportCounts(0, 0, 0, 0, 0, 0, 0);
    /** 取込履歴と公開の管理 */
    private final FoodImportService importService;
    /** 原本の取得元 */
    private final AwsS3Component s3;
    /** 履歴に記録する取得先バケット */
    private final String bucket;
    /** 確定した結果の保存先 */
    private final NutritionImportFiles files;
    /** 原本のチェックサムから取得する版情報 */
    private final Map<String, FoodTableRevision> revisions;
    /** 結果を UTF-8 に変換する */
    private final JsonMapper json;

    /**
     * 承認済みの原本だけを受け付けるため、起動時にチェックサムの重複も検査する。
     *
     * @param importService
     *     取込サービス
     * @param s3
     *     共通の S3 操作
     * @param aws
     *     実際の取得に使用する共通設定
     * @param files
     *     環境別の結果出力
     * @param revisions
     *     承認済みの版
     * @param json
     *     JSON 変換器
     */
    NutritionImportTasklet(FoodImportService importService, AwsS3Component s3, AwsProperties aws,
            NutritionImportFiles files, List<FoodTableRevision> revisions, JsonMapper json) {
        this.importService = importService;
        this.s3 = s3;
        this.bucket = aws.backet();
        this.files = files;
        this.revisions = revisions.stream().collect(Collectors.toUnmodifiableMap(
                FoodTableRevision::sha256, Function.identity()));
        this.json = json;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext context) {
        var execution = context.getStepContext().getStepExecution().getJobExecution();
        var parameters = execution.getJobParameters();
        var source = history(parameters, execution.getId());
        long importId = importService.start(source);
        execution.getExecutionContext().putLong("importId", importId);
        boolean processingFailed = false;
        try {
            importTable(source, importId);
        } catch (BaseException | RuntimeException e) {
            // 登録・公開の失敗は共通業務が記録済み。終了した試行は上書きしない。
            processingFailed = true;
            importService.fail(importId, EMPTY, "INPUT", "原本の取得または取込処理に失敗 " + e.getClass().getSimpleName());
        }

        var result = importService.findResult(importId);
        boolean published = "PUBLISHED".equals(result.importStatus());
        if (published) {
            execution.getExecutionContext().putLong("publishedVersionId", result.versionId());
        }
        execution.getExecutionContext().putString("status", result.importStatus());
        String summary = summary(result);
        logger.info(summary);
        // 公開後に結果を渡せなくても、公開済みの版と履歴には触れない。
        try {
            var receipt = new Receipt(result.requestId(), result.importStatus(), importId,
                    published ? result.versionId() : null, parameters.getString("targetDate"));
            files.write(result.requestId(), json.writeValueAsBytes(receipt));
        } catch (IOException | BaseException | RuntimeException e) {
            throw new IllegalStateException("結果の保存に失敗 " + e.getClass().getSimpleName() + " " + summary);
        }
        if (processingFailed || !published && !"DUPLICATE".equals(result.importStatus())) {
            throw new IllegalStateException("取込に失敗 " + summary);
        }
        return RepeatStatus.FINISHED;
    }

    /**
     * 外部取得の前に記録できる起動情報を抽出する。
     *
     * @param parameters
     *     検証済みの起動引数
     * @param executionId
     *     Spring Batch 実行 ID
     * @return 取込の開始情報
     */
    private FoodImportHistory history(JobParameters parameters, long executionId) {
        String key = Objects.requireNonNull(parameters.getString("objectKey"), "objectKey");
        String name = key.substring(key.lastIndexOf('/') + 1);
        String retry = parameters.getString("retryOf");
        return new FoodImportHistory(parameters.getString("requestId"), executionId,
                retry == null ? null : Long.valueOf(retry), parameters.getString("eventId"),
                bucket, key, name,
                LocalDate.parse(parameters.getString("targetDate"), DateTimeFormatter.BASIC_ISO_DATE));
    }

    /**
     * 原本の内容で版を特定し、重複・競合・遅着の場合は解析前に終了する。
     *
     * @param source
     *     履歴に記録した取得元
     * @param importId
     *     履歴の取込ID
     * @throws BaseException
     *     現行の原本を取得できない場合
     */
    private void importTable(FoodImportHistory source, long importId) throws BaseException {
        byte[] bytes = s3.getS3ObjectByKey(source.getObjectKey(), FoodTableParser.MAX_BYTES);
        if (bytes.length > FoodTableParser.MAX_BYTES) {
            importService.fail(importId, EMPTY, "INPUT", "原本のサイズ上限を超えています");
            return;
        }
        String checksum = FoodTableParser.digest(bytes);
        var revision = revisions.get(checksum);
        if (revision == null) {
            importService.rejectUnapproved(importId, checksum);
            return;
        }
        var prepared = importService.prepare(revision.version(importId), checksum);
        if (!"RUNNING".equals(prepared.importStatus())) {
            return;
        }
        var parser = new FoodTableParser(checksum, revision.check(), revision.updatedOn());
        var parsed = parser.parse(bytes, prepared.versionId());
        if (!parsed.errors().isEmpty()) {
            var error = parsed.errors().getFirst();
            var counts = new FoodImportCounts(parsed.readCount(), 0, 0, 0, parsed.errorCount(), 0,
                    parsed.excludedCount());
            String location = "%s!%s%d %s".formatted(error.sheet(), error.column(), error.row(), error.field());
            importService.fail(importId, counts, location, error.reason());
            return;
        }
        importService.stageAndPublish(importId, parsed.chunk(), parsed.check(), parsed.excludedCount());
    }

    /**
     * 結果の照合に必要な情報にログを限定する。
     *
     * @param result
     *     確定済み履歴
     * @return 実行、取込、版、工程と食品行の件数
     */
    private String summary(FoodImportResult result) {
        return ("jobExecutionId=%d requestId=%s importId=%d versionId=%s status=%s location=%s "
                + "read=%d insert=%d update=%d skip=%d error=%d removed=%d excluded=%d fileSkip=%d")
                .formatted(result.jobExecutionId(), result.requestId(), result.importId(), result.versionId(),
                        result.importStatus(), result.errorLocation(), result.readCount(), result.insertCount(),
                        result.updateCount(), result.skipCount(), result.errorCount(), result.removedCount(),
                        result.excludedCount(), result.fileSkipCount());
    }

    /**
     * JobSet が新規公開と重複を判別するための受渡し内容。
     *
     * @param requestId
     *     起動識別子
     * @param status
     *     取込結果
     * @param importId
     *     今回の取込ID
     * @param publishedVersionId
     *     今回新たに公開した版ID。それ以外は未指定
     * @param targetDate
     *     原本の配置日
     * @version 1.0.0
     */
    public record Receipt(String requestId, String status, long importId, Long publishedVersionId,
            String targetDate) {
    }
}
