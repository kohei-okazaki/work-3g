package jp.co.ha.batch.datapurge;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.business.aihealth.service.AiHealthRetentionService;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 保存期限とパージ対象の振り分けを検証する。
 *
 * @version 1.0.0
 */
public class DataPurgeTaskletTest {

    /**
     * 設定した年数に応じた基準日を対象テーブルのMapperに渡す。
     *
     * @throws Exception
     *     データパージ処理の実行に失敗した場合
     */
    @Test
    void routesEachCutoffToItsTable() throws Exception {
        var users = mock(DashboardUserInfoMapper.class);
        var logs = mock(ApiLogMapper.class);
        var properties = new BatchProperties();
        properties.setDataPurgeList(List.of(rule("user", 2), rule("api_log", 1)));
        var retention = mock(AiHealthRetentionService.class);
        when(retention.purge()).thenReturn(1);
        var task = new DataPurgeTasklet(properties, users, retention, logs);
        LocalDateTime start = LocalDateTime.now();
        assertEquals(RepeatStatus.FINISHED, task.execute(null, null));
        LocalDateTime end = LocalDateTime.now();
        var order = inOrder(retention, users);
        order.verify(retention).purge();
        order.verify(users).deleteExpired(argThat(date ->
                !date.isBefore(start.minusYears(2)) && !date.isAfter(end.minusYears(2))));
        verify(logs).deleteExpired(argThat(date ->
                !date.isBefore(start.minusYears(1)) && !date.isAfter(end.minusYears(1))));
        verifyNoMoreInteractions(users, logs);
    }

    /**
     * 未定義のテーブル名ではSQLを実行しない。
     *
     * @param key
     *     未定義の論理キー
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "USER", "health_info", "user where 1=1" })
    void rejectsUnknownTable(String key) {
        var users = mock(DashboardUserInfoMapper.class);
        var logs = mock(ApiLogMapper.class);
        var properties = new BatchProperties();
        properties.setDataPurgeList(List.of(rule(key, 2)));
        var task = new DataPurgeTasklet(properties, users, mock(AiHealthRetentionService.class), logs);
        assertThrows(IllegalArgumentException.class, () -> task.execute(null, null));
        verifyNoInteractions(users, logs);
    }

    /**
     * テスト用に削除対象と保存期間を設定する。
     *
     * @param table
     *     削除対象のテーブルキー
     * @param years
     *     保存年数
     * @return データパージの設定
     */
    private BatchProperties.DataPurge rule(String table, int years) {
        var rule = new BatchProperties.DataPurge();
        rule.setTableName(table);
        rule.setExpired(years);
        return rule;
    }
}
