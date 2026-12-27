package jp.co.ha.batch.nutrition;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import jp.co.ha.business.food.service.FoodExportService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * 取込履歴の排他を保持して分析ファイルを転送し、試行ごとの件数と結果を記録する。
 *
 * @version 1.0.0
 */
@Component
public class NutritionExportTasklet implements Tasklet {

    /** ファイルの内容や例外本文を出力しない実行記録 */
    private static final Logger logger = LoggerFactory.getLogger(NutritionExportTasklet.class);
    /** 公開済みの版を照合する業務処理 */
    private final FoodExportService exportService;
    /** 環境ごとの保存先 */
    private final NutritionExportFiles files;
    /** 完了ファイルの変換器 */
    private final JsonMapper json;

    /**
     * 分析連携に使う業務処理と出力先を受け取る。
     *
     * @param exportService
     *     出力元の照会
     * @param files
     *     環境別の出力先
     * @param json
     *     JSON 変換器
     */
    NutritionExportTasklet(FoodExportService exportService, NutritionExportFiles files, JsonMapper json) {
        this.exportService = exportService;
        this.files = files;
        this.json = json;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext context) {
        var execution = context.getStepContext().getStepExecution().getJobExecution();
        var parameters = execution.getJobParameters();
        long importId = Long.parseLong(parameters.getString("importId"));
        String version = parameters.getString("publishedVersionId");
        String date = parameters.getString("targetDate");
        var record = execution.getExecutionContext();
        record.putLong("importId", importId);
        String summary = "jobExecutionId=%d importId=%d".formatted(execution.getId(), importId);
        try {
            var data = exportService.load(importId, version == null ? null : Long.valueOf(version),
                    date == null ? null : LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE));
            long versionId = data.version().versionId();
            String prefix = "analysis/%s/foods/%d/%d/".formatted(
                    data.targetDate().format(DateTimeFormatter.BASIC_ISO_DATE), versionId, importId);
            var rows = data.rows();
            String counts = "category=%d food=%d nutrient=%d foodNutrition=%d".formatted(
                    rows.categories().size(), rows.foods().size(), rows.nutrients().size(), rows.values().size());
            record.putLong("publishedVersionId", versionId);
            record.putString("prefix", prefix);
            record.putString("counts", counts);
            summary += " versionId=" + versionId + " prefix=" + prefix + " " + counts;
            boolean completed = new NutritionExportWriter(files, prefix).publish(data, json);
            String status = completed ? "VERIFIED" : "EXPORTED";
            record.putString("status", status);
            logger.info(summary + " status=" + status);
            return RepeatStatus.FINISHED;
        } catch (IOException | RuntimeException e) {
            record.putString("status", "FAILED");
            throw new IllegalStateException(summary + " status=FAILED reason=" + e.getClass().getSimpleName());
        }
    }
}
