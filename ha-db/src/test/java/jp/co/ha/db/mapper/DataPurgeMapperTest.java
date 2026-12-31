package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * データパージの対象テーブルと削除条件を検証する。
 *
 * @version 1.0.0
 */
public class DataPurgeMapperTest {

    /**
     * 許可されたキーを固定のテーブル名に変換し、日時を束縛することを確認する。
     *
     * @param tableKey
     *     パージ対象を指定する論理キー
     * @param tableName
     *     SQLに現れるテーブル名
     */
    @ParameterizedTest
    @CsvSource({ "user, DASHBOARD_USER_INFO", "api_log, API_LOG" })
    void deletesOnlyInactiveRowsAtOrBeforeTheCutoff(String tableKey, String tableName) {
        Configuration configuration = new Configuration();
        Class<?> mapper = tableKey.equals("user") ? DashboardUserInfoMapper.class : ApiLogMapper.class;
        configuration.addMapper(mapper);
        var statement = configuration.getMappedStatement(mapper.getName() + ".deleteExpired");
        var sql = statement.getBoundSql(Map.of("updateDate", LocalDateTime.of(2026, 1, 1, 0, 0)));

        String expected = "DELETE FROM " + tableName + " WHERE DELETE_FLAG = TRUE AND UPDATE_DATE <= ?";
        if (tableKey.equals("user")) {
            for (String child : List.of("AI_HEALTH_ANALYSIS_CONSENT", "AI_HEALTH_ANALYSIS", "AI_HEALTH_ANALYSIS_USER_DAY")) {
                expected += " AND NOT EXISTS ( SELECT 1 FROM " + child
                        + " A WHERE A.SEQ_USER_ID = DASHBOARD_USER_INFO.SEQ_USER_ID )";
            }
        }
        assertEquals(expected, sql.getSql().replaceAll("\\s+", " ").trim());
        assertEquals(List.of("updateDate"), sql.getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList());
    }

}
