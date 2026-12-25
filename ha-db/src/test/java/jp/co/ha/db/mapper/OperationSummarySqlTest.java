package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.mapping.ResultMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;

/**
 * 運用概要の集計基準、取得列、バインド値と結果型を実際の Mapper XML と照合する。
 *
 * @version 1.0.0
 */
public class OperationSummarySqlTest {

    /** 期間の上限を含めず、登録・送信・終了の各日時で対象行を絞り込む。 */
    @Test
    void usesHalfOpenIntervalsAndCountsAllRequestStatuses() {
        var from = LocalDateTime.of(2026, 12, 31, 0, 0);
        var to = from.plusDays(1);
        var period = Map.of("from", from, "toExclusive", to);
        var values = List.of(from, to);
        assertQuery(HealthInfoMapper.class, "countActiveRegisteredBetween", period, values,
                "SELECT COUNT(*) FROM HEALTH_INFO WHERE DELETE_FLAG = FALSE AND REG_DATE >= ? AND REG_DATE < ?",
                Long.class);
        assertQuery(ApiLogMapper.class, "countActiveErrorsBetween", period, values,
                "SELECT COUNT(*) FROM API_LOG WHERE DELETE_FLAG = FALSE AND HTTP_STATUS BETWEEN 400 AND 599 "
                        + "AND REQUEST_DATE >= ? AND REQUEST_DATE < ?", Long.class);
        assertQuery(BatchJobExecutionMapper.class, "countFailedBetween", period, values,
                "SELECT COUNT(*) FROM BATCH_JOB_EXECUTION WHERE STATUS = 'FAILED' AND END_TIME >= ? AND END_TIME < ?",
                Long.class);
        assertQuery(ApiLogMapper.class, "selectDailyRequestCounts", period, values,
                "SELECT COUNT(*) AS COUNT, DATE(REQUEST_DATE) AS DATE FROM API_LOG WHERE DELETE_FLAG = FALSE "
                        + "AND REQUEST_DATE >= ? AND REQUEST_DATE < ? GROUP BY DATE(REQUEST_DATE) ORDER BY DATE(REQUEST_DATE)",
                CompositeMonthlyRegData.class, "COUNT", "DATE");
    }

    /** 最新情報は概要に必要な列だけを取得し、同時刻は ID で順序を固定して件数を制限する。 */
    @Test
    void limitsProjectionsWithoutBodiesOrJobParameters() {
        var input = Map.of("limit", 5);
        var values = List.of(5);
        assertQuery(ApiLogMapper.class, "findRecentErrors", input, values,
                "SELECT API_NAME, HTTP_METHOD, HTTP_STATUS, REQUEST_DATE FROM API_LOG "
                        + "WHERE DELETE_FLAG = FALSE AND HTTP_STATUS BETWEEN 400 AND 599 "
                        + "ORDER BY REQUEST_DATE DESC, SEQ_API_LOG_ID DESC LIMIT ?",
                RecentApiError.class, "API_NAME", "HTTP_METHOD", "HTTP_STATUS", "REQUEST_DATE");
        assertQuery(BatchJobExecutionMapper.class, "findRecentExecutions", input, values,
                "SELECT BJI.JOB_NAME, BJE.STATUS, BJE.START_TIME, BJE.END_TIME FROM BATCH_JOB_EXECUTION BJE "
                        + "INNER JOIN BATCH_JOB_INSTANCE BJI ON BJE.JOB_INSTANCE_ID = BJI.JOB_INSTANCE_ID "
                        + "ORDER BY BJE.START_TIME DESC, BJE.JOB_EXECUTION_ID DESC LIMIT ?",
                RecentJobExecution.class, "JOB_NAME", "STATUS", "START_TIME", "END_TIME");
        assertQuery(InquiryManagementMapper.class, "findRecentActive", input, values,
                "SELECT IM.SEQ_INQUIRY_MNG_ID, IM.TITLE, IM.INQUIRY_STATUS, SM.NAME AS INQUIRY_STATUS_NAME, IM.REG_DATE "
                        + "FROM INQUIRY_MANAGEMENT IM LEFT JOIN INQUIRY_STATUS_MT SM "
                        + "ON IM.INQUIRY_STATUS = SM.INQUIRY_STATUS AND SM.DELETE_FLAG = FALSE "
                        + "WHERE IM.DELETE_FLAG = FALSE ORDER BY IM.REG_DATE DESC, IM.SEQ_INQUIRY_MNG_ID DESC LIMIT ?",
                RecentInquiry.class, "SEQ_INQUIRY_MNG_ID", "TITLE", "INQUIRY_STATUS", "INQUIRY_STATUS_NAME", "REG_DATE");
    }

    /** 問い合わせの自由入力欄が文字列化でログに露出しないことを確認する。 */
    @Test
    void masksInquiryTitle() {
        var inquiry = new RecentInquiry(1L, "fixture", "00", null, LocalDateTime.of(2026, 1, 1, 0, 0));
        assertFalse(inquiry.toString().contains(inquiry.title()));
    }

    /**
     * バインド順、SQL とコンストラクタの列対応を確認する。
     *
     * @param mapper
     *     Mapper 型
     * @param id
     *     SQL ID
     * @param input
     *     入力パラメータ
     * @param values
     *     SQL に渡す順の値
     * @param sql
     *     期待する検索文
     * @param result
     *     結果型
     * @param columns
     *     コンストラクタの引数順に指定する列
     */
    private void assertQuery(Class<?> mapper, String id, Map<String, ?> input, List<?> values,
            String sql, Class<?> result, String... columns) {
        var configuration = new Configuration();
        configuration.addMapper(mapper);
        var statement = configuration.getMappedStatement(mapper.getName() + "." + id);
        var bound = statement.getBoundSql(input);
        assertEquals(sql, bound.getSql().replaceAll("\\s+", " ").trim());
        assertEquals(values, bound.getParameterMappings().stream().map(m -> input.get(m.getProperty())).toList());
        var mapping = statement.getResultMaps().getFirst();
        assertEquals(result, mapping.getType());
        assertEquals(List.of(columns), mapping.getConstructorResultMappings().stream()
                .map(ResultMapping::getColumn).toList());
    }
}
