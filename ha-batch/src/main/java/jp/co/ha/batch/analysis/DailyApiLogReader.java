package jp.co.ha.batch.analysis;

import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.mapper.custom.PagingApiLogMapper;

/**
 * 対象期間のAPI通信ログを読み込む。
 * 
 * @version 1.0.0
 */
@Component
@StepScope
public class DailyApiLogReader extends BaseDailyAnalysisMySQLReader<ApiLog> {

    /**
     * 処理対象日のAPI通信ログをページ単位で取得するよう設定する。
     * 
     * @param sqlSessionFactory
     *     抽出SQLを実行するMyBatisセッションのファクトリー
     * @param targetDate
     *     処理対象日
     * @param batchProperties
     *     バッチプロパティファイル
     */
    public DailyApiLogReader(SqlSessionFactory sqlSessionFactory,
            @Value("#{jobParameters[d]}") String targetDate,
            BatchProperties batchProperties) {
        super(sqlSessionFactory, targetDate, batchProperties);
    }

    @Override
    public String getQueryId() {
        return PagingApiLogMapper.class.getName() + ".selectByRegDate";
    }

    @Override
    public int getPageSize(BatchProperties batchProperties) {
        return batchProperties.getDailyApiLogAnalysis().getExecPerpageCount();
    }

}
