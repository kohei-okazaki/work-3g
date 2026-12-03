package jp.co.ha.batch.analysis;

import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.db.entity.custom.CompositeUser;
import jp.co.ha.db.mapper.custom.CompositeUserMapper;

/**
 * 論理削除されていないユーザを、登録日の範囲を限定せずに読み込む。
 * 
 * @version 1.0.0
 */
@Component
@StepScope
public class DailyUserReader extends BaseDailyAnalysisMySQLReader<CompositeUser> {

    /**
     * 有効なユーザ情報をページ単位で取得するよう設定する。
     * 
     * @param sqlSessionFactory
     *     抽出SQLを実行するMyBatisセッションのファクトリー
     * @param targetDate
     *     処理対象日
     * @param batchProperties
     *     バッチプロパティファイル
     */
    public DailyUserReader(SqlSessionFactory sqlSessionFactory,
            @Value("#{jobParameters[d]}") String targetDate,
            BatchProperties batchProperties) {
        super(sqlSessionFactory, targetDate, batchProperties);
    }

    @Override
    public String getQueryId() {
        return CompositeUserMapper.class.getName() + ".selectAnalysisTarget";
    }

    @Override
    public int getPageSize(BatchProperties batchProperties) {
        return batchProperties.getDailyUserAnalysis().getExecPerpageCount();
    }

    @Override
    public boolean useRange() {
        // userはdelete_flag = falseとなる全レコードが対象のため。
        return false;
    }
}
