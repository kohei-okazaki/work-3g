package jp.co.ha.batch.nutrition;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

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

/**
 * 取得と解析を取込履歴に結び付け、全件検証後にマスタを入れ替える。
 *
 * @version 1.0.0
 */
@Component
public class NutritionImportTasklet implements Tasklet {

    /** 入力や例外本文を含めず、照合用の ID と件数を記録する */
    private static final Logger logger = LoggerFactory.getLogger(NutritionImportTasklet.class);
    /** 食品行を読めなかった場合の件数 */
    private static final FoodImportCounts EMPTY = new FoodImportCounts(0, 0, 0, 0);
    /** 取込履歴と洗い替えの管理 */
    private final FoodImportService importService;
    /** 原本の取得元 */
    private final AwsS3Component s3;
    /** 履歴に記録する取得先バケット */
    private final String bucket;
    /** 最新の承認済み原本と照合する原表情報 */
    private final FoodTableRevision revision;

    /**
     * 取得先と検証に同じ承認済み原本の定義を使う。
     *
     * @param importService
     *     取込サービス
     * @param s3
     *     共通の S3 操作
     * @param aws
     *     実際の取得に使用する共通設定
     * @param revisions
     *     承認済みの原本
     */
    NutritionImportTasklet(FoodImportService importService, AwsS3Component s3, AwsProperties aws,
            List<FoodTableRevision> revisions) {
        this.importService = importService;
        this.s3 = s3;
        this.bucket = aws.backet();
        this.revision = revisions.stream().max(Comparator.comparing(FoodTableRevision::updatedOn)
                .thenComparingInt(FoodTableRevision::correctionNo)).orElseThrow();
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext context) throws BaseException {
        var execution = context.getStepContext().getStepExecution().getJobExecution();
        String requestId = UUID.randomUUID().toString();
        String key = "foods/import/" + revision.fileName();
        var source = new FoodImportHistory(requestId, execution.getId(), null, null, bucket, key, revision.fileName());
        String identifiers = "jobExecutionId=%d requestId=%s".formatted(execution.getId(), requestId);
        logger.info("食品原本の配置確認 " + identifiers);
        if (s3.findObjectETag(source.getObjectKey()) == null) {
            execution.getExecutionContext().putString("status", "NO_INPUT");
            throw new IllegalStateException("食品原本が未配置です " + identifiers + " status=NO_INPUT");
        }
        long importId = importService.start(source);
        execution.getExecutionContext().putLong("importId", importId);
        boolean processingFailed = false;
        try {
            importTable(source, importId);
        } catch (BaseException | RuntimeException e) {
            // マスタ入替の失敗は共通業務が記録済み。終了した試行は上書きしない。
            processingFailed = true;
            importService.fail(importId, EMPTY, "INPUT", "原本の取得または取込処理に失敗 " + e.getClass().getSimpleName());
        }

        var result = importService.findResult(importId);
        execution.getExecutionContext().putString("status", result.importStatus());
        String summary = summary(result);
        logger.info(summary);
        if (processingFailed || !"SUCCESS".equals(result.importStatus())) {
            throw new IllegalStateException("取込に失敗 " + summary);
        }
        return RepeatStatus.FINISHED;
    }

    /**
     * 承認済み原本を照合し、競合・遅着の場合は解析前に終了する。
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
        boolean approved = revision.sha256().equals(checksum);
        importService.recordChecksum(importId, checksum, approved ? revision.source() : null);
        if (!approved) {
            importService.fail(importId, EMPTY, "SHA-256", "承認済みの原本と一致しません");
            return;
        }
        var parser = new FoodTableParser(checksum, revision.check(), revision.updatedOn());
        var parsed = parser.parse(bytes);
        if (!parsed.errors().isEmpty()) {
            var error = parsed.errors().getFirst();
            var counts = new FoodImportCounts(parsed.readCount(), 0, parsed.errorCount(),
                    parsed.excludedCount());
            String location = "%s!%s%d %s".formatted(error.sheet(), error.column(), error.row(), error.field());
            importService.fail(importId, counts, location, error.reason());
            return;
        }
        importService.replace(importId, revision.source(), parsed.chunk(), revision.check(), parsed.excludedCount());
    }

    /**
     * 結果の照合に必要な情報にログを限定する。
     *
     * @param result
     *     確定済み履歴
     * @return 実行、取込、工程と食品行の件数
     */
    private String summary(FoodImportResult result) {
        return ("jobExecutionId=%d requestId=%s importId=%d status=%s location=%s "
                + "read=%d insert=%d error=%d excluded=%d")
                .formatted(result.jobExecutionId(), result.requestId(), result.importId(),
                        result.importStatus(), result.errorLocation(), result.readCount(), result.insertCount(),
                        result.errorCount(),
                        result.excludedCount());
    }
}
