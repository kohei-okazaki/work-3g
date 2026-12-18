package jp.co.ha.batch.analysis;

import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.db.entity.custom.CustomJobData;
import jp.co.ha.db.mapper.BatchJobExecutionMapper;

/**
 * 対象期間のバッチ実行ログを読み込む。
 * 
 * @version 1.0.0
 */
@Component
@StepScope
public class DailyBatchLogReader extends BaseDailyAnalysisMySQLReader<CustomJobData> {

    /**
     * 処理対象日のバッチ実行ログをページ単位で取得するよう設定する。
     *
     * @param sqlSessionFactory
     *     抽出SQLを実行するMyBatisセッションのファクトリー
     * @param targetDate
     *     処理対象日
     * @param batchProperties
     *     バッチプロパティファイル
     */
    public DailyBatchLogReader(SqlSessionFactory sqlSessionFactory,
            @Value("#{jobParameters[d]}") String targetDate,
            BatchProperties batchProperties) {
        super(sqlSessionFactory, targetDate, batchProperties);
    }

    @Override
    public String getQueryId() {
        return BatchJobExecutionMapper.class.getName() + ".selectByCreateTime";
    }

    @Override
    public int getPageSize(BatchProperties batchProperties) {
        return batchProperties.getDailyBatchLogAnalysis().getExecPerpageCount();
    }
}
