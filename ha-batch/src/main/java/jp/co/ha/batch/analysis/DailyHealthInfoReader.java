package jp.co.ha.batch.analysis;

import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.custom.PagingHealthInfoMapper;

/**
 * 対象期間に登録された健康情報を読み込む。
 *
 * @version 1.0.0
 */
@Component
@StepScope
public class DailyHealthInfoReader extends BaseDailyAnalysisMySQLReader<HealthInfo> {

    /**
     * 処理対象日に登録された健康情報をページ単位で取得するよう設定する。
     *
     * @param sqlSessionFactory
     *     抽出SQLを実行するMyBatisセッションのファクトリー
     * @param targetDate
     *     処理対象日
     * @param batchProperties
     *     バッチプロパティファイル
     */
    public DailyHealthInfoReader(SqlSessionFactory sqlSessionFactory,
            @Value("#{jobParameters[d]}") String targetDate,
            BatchProperties batchProperties) {
        super(sqlSessionFactory, targetDate, batchProperties);
    }

    @Override
    public String getQueryId() {
        return PagingHealthInfoMapper.class.getName() + ".selectByHealthInfoRegDate";
    }

    @Override
    public int getPageSize(BatchProperties batchProperties) {
        return batchProperties.getDailyHealthInfoAnalysis().getExecPerpageCount();
    }
}
