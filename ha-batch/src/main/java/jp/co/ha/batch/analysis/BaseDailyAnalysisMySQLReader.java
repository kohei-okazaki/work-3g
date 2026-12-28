package jp.co.ha.batch.analysis;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP;

import java.time.LocalDateTime;
import java.util.Map;

import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.batch.MyBatisPagingItemReader;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.StringUtil;

/**
 * 処理対象日と取得条件を共通化し、日次分析ジョブのデータをページ単位で読み込む。<br>
 * ※データ連携対象のデータ取得元がMySQLの場合、こちらのクラスを継承して実装すること。<br>
 *
 * @version 1.0.0
 * @param <T>
 *     データ連携対象型
 */
@Component
@StepScope
public abstract class BaseDailyAnalysisMySQLReader<T> extends MyBatisPagingItemReader<T> {

    /** 日次分析データの抽出条件を記録するロガー */
    protected final Logger logger = LoggerFactory.getLogger(this.getClass());

    /**
     * 対象日と取得条件を解決し、日次分析データのページ読み込みを設定する。
     *
     * @param sqlSessionFactory
     *     抽出SQLを実行するMyBatisセッションのファクトリー
     * @param targetDate
     *     処理対象年月日
     * @param batchProperties
     *     バッチプロパティファイル
     */
    public BaseDailyAnalysisMySQLReader(SqlSessionFactory sqlSessionFactory,
            @Value("#{jobParameters[d]}") String targetDate,
            BatchProperties batchProperties) {

        if (useRange()) {
            // 検索対象年月(YYYYMMDD)
            String date = StringUtil.isEmpty(targetDate)
                    ? DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                            YYYYMMDD_NOSEP)
                    : targetDate;
            logger.debug("targetDate=%s".formatted(date));

            int year = Integer.parseInt(date.substring(0, 4));
            int month = Integer.parseInt(date.substring(4, 6));
            int day = Integer.parseInt(date.substring(6));
            LocalDateTime from = LocalDateTime.of(year, month, day, 0, 0, 0);
            LocalDateTime to = LocalDateTime.of(year, month, day, 23, 59, 59);
            logger.debug("from=" + from + ", to=" + to);

            // 検索パラメータ指定
            setParameterValues(Map.of("from", from, "to", to));
        }

        // SqlSessionFactory設定
        setSqlSessionFactory(sqlSessionFactory);
        // 検索SQL指定
        setQueryId(getQueryId());
        // 1ページの取得件数
        setPageSize(getPageSize(batchProperties));
        // // 再実行用に状態保存（デフォルト true）
        setSaveState(true);
    }

    /**
     * クエリIDを返す
     *
     * @return クエリID
     */
    protected abstract String getQueryId();

    /**
     * 1ページあたりの件数を返す
     *
     * @param batchProperties
     *     バッチプロパティファイル
     * @return 対象ジョブでSQLを1回実行するときの最大取得件数
     */
    protected abstract int getPageSize(BatchProperties batchProperties);

    /**
     * 区間指定の検索を行うかどうか
     *
     * @return 区間指定の検索を行う場合、true。それ以外の場合、false
     */
    protected boolean useRange() {
        return true;
    }

}
