package jp.co.ha.batch.datapurge;

import java.time.LocalDateTime;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.batch.base.BatchProperties.DataPurge;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * テーブルごとの保存年数から基準日を求め、更新日時が基準日以前の論理削除済みデータを削除する。
 * 
 * @version 1.0.0
 */
@StepScope
@Component
public class DataPurgeTasklet implements Tasklet {

    /** 削除対象テーブルと保存年数を記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(DataPurgeTasklet.class);
    /** 削除対象テーブルとテーブルごとの保存年数の設定 */
    private final BatchProperties batchProperties;
    /** 期限切れのユーザ情報を削除するマッパー */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 保存期限切れの通信ログを削除する。 */
    private final ApiLogMapper apiLogMapper;

    /**
     * 削除対象の設定と、期限切れデータを削除するマッパーを受け取る。
     *
     * @param batchProperties
     *     削除対象テーブルとテーブルごとの保存年数の設定
     * @param dashboardUserInfoMapper
     *     期限切れのユーザ情報を削除するマッパー
     * @param apiLogMapper
     *     期限切れの通信ログを削除するマッパー
     */
    DataPurgeTasklet(BatchProperties batchProperties,
            DashboardUserInfoMapper dashboardUserInfoMapper, ApiLogMapper apiLogMapper) {
        this.batchProperties = batchProperties;
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.apiLogMapper = apiLogMapper;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext)
            throws Exception {

        for (DataPurge data : batchProperties.getDataPurgeList()) {
            logger.debug("table_name=%s, expired=%s".formatted(data.getTableName(),
                    data.getExpired()));

            String tableKey = data.getTableName();
            LocalDateTime threshold = LocalDateTime.now()
                    .minusYears(data.getExpired());

            switch (tableKey) {
            case "user" -> dashboardUserInfoMapper.deleteExpired(threshold);
            case "api_log" -> apiLogMapper.deleteExpired(threshold);
            default -> throw new IllegalArgumentException("削除対象テーブルの指定が不正です");
            }

        }
        return RepeatStatus.FINISHED;
    }
}
