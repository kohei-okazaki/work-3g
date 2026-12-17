package jp.co.ha.db.mapper.custom;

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

import jp.co.ha.db.entity.ApiLog;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.InquiryManagementExample;
import jp.co.ha.db.entity.custom.CompositeHealthInfo;
import jp.co.ha.db.entity.custom.CompositeHealthInfoKey;
import jp.co.ha.db.entity.custom.CompositeInquiry;
import jp.co.ha.db.entity.custom.CompositeMonthlyRegData;
import jp.co.ha.db.entity.custom.CompositeRootUserInfo;
import jp.co.ha.db.entity.custom.CompositeUser;
import jp.co.ha.db.entity.custom.CustomJobData;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;
import jp.co.ha.db.mapper.UserMapper;

/**
 * 結合・集計・バッチ抽出のステートメントと結果モデルの組を検証する。
 *
 * @version 1.0.0
 */
public class CustomMapperContractTest {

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
        bean.setValue(mapping.getProperty(), value);
        assertEquals(value, bean.getValue(property));

        var sql = select.getBoundSql(input);
        assertTrue(sql.getSql().contains(column), sql.getSql());
    }

    /**
     * 複数のIDを持つ詳細検索でユーザIDと健康情報IDが入れ替わらないことを確認する。
     */
    @Test
    void bindsBothPartsOfCompositeHealthInfoKey() {
        CompositeHealthInfoKey key = new CompositeHealthInfoKey();
        key.setSeqUserId(4L);
        key.setSeqHealthInfoId(17L);

        Configuration configuration = new Configuration();
        configuration.addMapper(CompositeHealthInfoMapper.class);
        var detail = configuration.getMappedStatement(
                CompositeHealthInfoMapper.class.getName() + ".selectByPrimaryKey");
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
        return Stream.of(
                arguments(CompositeHealthInfoMapper.class, "selectByPrimaryKey",
                        new CompositeHealthInfoKey(), new CompositeHealthInfo(),
                        "weight", "WEIGHT", new BigDecimal("65.0")),
                arguments(CompositeInquriyMapper.class, "selectAll",
                        new InquiryManagementExample(), new CompositeInquiry(),
                        "inquiryStatusName", "INQUIRY_STATUS_NAME", "受付済み"),
                arguments(UserMapper.class, "selectUserByRegDate", period,
                        new CompositeMonthlyRegData(),
                        "count", "COUNT", 3),
                arguments(CompositeRootUserInfoMapper.class, "selectBySeqRootLoginInfoId",
                        42L, new CompositeRootUserInfo(),
                        "role", "ROLE", "ADMIN"),
                arguments(CompositeUserMapper.class, "selectByPrimaryKey", 42L,
                        new CompositeUser(),
                        "goalWeight", "WEIGHT", new BigDecimal("60.0")),
                arguments(CustomJobMapper.class, "selectPageable", PageRequest.of(1, 10),
                        new CustomJobData(),
                        "jobInstanceId", "JOB_INSTANCE_ID", 42L),
                arguments(ApiLogMapper.class, "selectByRegDate", period, new ApiLog(),
                        "seqApiLogId", "SEQ_API_LOG_ID", 42L),
                arguments(HealthInfoMapper.class, "selectByHealthInfoRegDate", period,
                        new HealthInfo(),
                        "seqHealthInfoId", "SEQ_HEALTH_INFO_ID", 42L));
    }
}
