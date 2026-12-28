package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.domain.PageRequest;

import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.HealthInfoPeriodCondition;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CompositeRootUserInfo;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.dto.CustomJobData;
import jp.co.ha.db.dto.RecentApiError;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.dto.RecentJobExecution;
import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 結合・集計・バッチ抽出のステートメントと結果モデルの組を検証する。
 *
 * @version 1.0.0
 */
public class CustomMapperContractTest {

    /** 日次分析の実行履歴はジョブ名と状態を区別し、取得しない起動引数は未設定とする。 */
    @Test
    void mapsDailyJobWithoutLaunchParameters() {
        var configuration = new Configuration();
        configuration.addMapper(BatchJobExecutionMapper.class);
        var statement = configuration.getMappedStatement(BatchJobExecutionMapper.class.getName() + ".selectByCreateTime");
        var result = statement.getResultMaps().getFirst();
        var start = LocalDateTime.of(2026, 1, 1, 0, 0);
        var daily = new CustomJobData(17L, start, start.plusMinutes(1), "COMPLETED", "daily");

        assertEquals(CustomJobData.class, result.getType());
        assertEquals(List.of("JOB_INSTANCE_ID", "START_TIME", "END_TIME", "STATUS", "JOB_NAME"),
                result.getConstructorResultMappings().stream().map(mapping -> mapping.getColumn()).toList());
        assertEquals(new CustomJobData(17L, start, start.plusMinutes(1), "COMPLETED", "daily", null, null), daily);
    }

    /**
     * 結合結果の列が意図した型とプロパティに設定されることを確認する。
     *
     * @param mapper
     *     検証対象のMapper
     * @param statement
     *     検証対象のステートメント
     * @param input
     *     ステートメントの入力値
     * @param result
     *     結果の型を確認するインスタンス
     * @param property
     *     結果から値を取得するプロパティ
     * @param column
     *     プロパティに対応する結果列
     * @param value
     *     設定した値の読み出しを検証するサンプル
     */
    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("resultMappings")
    void mapsSelectedColumnsToReadableProperties(Class<?> mapper, String statement,
            Object input, Object result, String property, String column, Object value) {
        Configuration configuration = new Configuration();
        configuration.addMapper(mapper);
        var select = configuration.getMappedStatement(mapper.getName() + "." + statement);
        var resultMap = select.getResultMaps().getFirst();
        assertEquals(result.getClass(), resultMap.getType());

        var mapping = resultMap.getResultMappings().stream()
                .filter(candidate -> property.equals(candidate.getProperty())).findFirst()
                .orElseThrow();
        assertEquals(column, mapping.getColumn());
        var bean = SystemMetaObject.forObject(result);
        if (result.getClass().isRecord()) {
            assertTrue(resultMap.getConstructorResultMappings().contains(mapping));
            assertEquals(result.getClass().getRecordComponents().length,
                    resultMap.getConstructorResultMappings().size());
        } else {
            bean.setValue(mapping.getProperty(), value);
        }
        assertEquals(value, bean.getValue(property));

        var sql = select.getBoundSql(input);
        assertTrue(sql.getSql().contains(column), sql.getSql());
    }

    /** 所有者と対象ID、および期間の端点を省略した不完全な条件は受け付けない。 */
    @Test
    void rejectsIncompleteKeysAndPeriods() {
        assertThrows(NullPointerException.class, () -> new CompositeHealthInfoKey(null, 1L));
        assertThrows(NullPointerException.class, () -> new CompositeHealthInfoKey(1L, null));
        var time = LocalDateTime.of(2026, 1, 1, 0, 0);
        assertThrows(NullPointerException.class, () -> new HealthInfoPeriodCondition(null, null, time));
        assertThrows(NullPointerException.class, () -> new HealthInfoPeriodCondition(null, time, null));
    }

    /**
     * 複数のIDを持つ詳細検索でユーザIDと健康情報IDが入れ替わらないことを確認する。
     */
    @Test
    void bindsBothPartsOfCompositeHealthInfoKey() {
        var key = new CompositeHealthInfoKey(17L, 4L);

        Configuration configuration = new Configuration();
        configuration.addMapper(HealthInfoMapper.class);
        var detail = configuration.getMappedStatement(
                HealthInfoMapper.class.getName() + ".findActiveDetail");
        var properties = detail.getBoundSql(key).getParameterMappings().stream()
                .map(ParameterMapping::getProperty).toList();
        assertEquals(List.of("seqUserId", "seqHealthInfoId"), properties);
        var keyBean = SystemMetaObject.forObject(key);
        assertEquals(List.of(4L, 17L),
                properties.stream().map(keyBean::getValue).toList());
    }

    /**
     * 結合、集計、バッチ抽出で利用する結果マッピングの代表列を列挙する。
     *
     * @return 代表クエリごとのマッピングに必要な値
     */
    private static Stream<Arguments> resultMappings() {
        LocalDateTime from = LocalDateTime.of(2026, 1, 1, 0, 0);
        var period = Map.of("from", from, "to", from.plusDays(1), "_skiprows", 0,
                "_pagesize", 10);
        var recent = Map.of("limit", 5);
        return Stream.of(
                arguments(ApiLogMapper.class, "findRecentErrors", recent,
                        new RecentApiError("fixture", "POST", 499, from),
                        "httpStatus", "HTTP_STATUS", 499),
                arguments(BatchJobExecutionMapper.class, "findRecentExecutions", recent,
                        new RecentJobExecution("fixture", "STARTED", from, null),
                        "endTime", "END_TIME", null),
                arguments(InquiryManagementMapper.class, "findRecentActive", recent,
                        new RecentInquiry(42L, "fixture", "00", "未対応", from),
                        "seqInquiryMngId", "SEQ_INQUIRY_MNG_ID", 42L),
                arguments(HealthInfoMapper.class, "findActiveDetail",
                        new CompositeHealthInfoKey(17L, 4L),
                        new CompositeHealthInfo(17L, 4L, null, new BigDecimal("65.0"),
                                null, null, null, null, null, null, null, null, null, null),
                        "weight", "WEIGHT", new BigDecimal("65.0")),
                arguments(InquiryManagementMapper.class, "findActiveDetails",
                        Map.of("option", new SelectOptionBuilder().build()),
                        new CompositeInquiry(1L, 2L, null, null, "受付済み", null, null, null, null, null, null),
                        "inquiryStatusName", "INQUIRY_STATUS_NAME", "受付済み"),
                arguments(DashboardUserInfoMapper.class, "selectUserByRegDate", period,
                        new CompositeMonthlyRegData(3, from.toLocalDate()),
                        "count", "COUNT", 3),
                arguments(RootLoginInfoMapper.class, "findActiveWithRoles",
                        42L, new CompositeRootUserInfo(42L, null, null, false, null, null,
                                null, "ADMIN", null, null, null),
                        "role", "ROLE", "ADMIN"),
                arguments(DashboardUserInfoMapper.class, "findActiveDetail", 42L,
                        new CompositeUser(),
                        "goalWeight", "WEIGHT", new BigDecimal("60.0")),
                arguments(BatchJobExecutionMapper.class, "selectPageable", PageRequest.of(1, 10),
                        new CustomJobData(42L, from, null, null, null, null, null),
                        "jobInstanceId", "JOB_INSTANCE_ID", 42L),
                arguments(ApiLogMapper.class, "selectByRegDate", period, new ApiLog(),
                        "seqApiLogId", "SEQ_API_LOG_ID", 42L),
                arguments(HealthInfoMapper.class, "selectByHealthInfoRegDate", period,
                        new HealthInfo(),
                        "seqHealthInfoId", "SEQ_HEALTH_INFO_ID", 42L));
    }
}
