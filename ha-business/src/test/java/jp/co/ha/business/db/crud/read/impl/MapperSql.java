package jp.co.ha.business.db.crud.read.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.reflection.ParamNameResolver;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;

/**
 * サービスが呼び出したMapperのメソッドと実引数から検証用のSQLを取得する。
 *
 * @version 1.0.0
 */
public final class MapperSql {

    /** 検証用の静的メソッドだけを提供するため、インスタンス化を防ぐ。 */
    private MapperSql() {
    }

    /**
     * Mapperの呼び出しが1回であることを確認し、実際のXMLに引数を適用する。
     *
     * @param type
     *     Mapperの型
     * @param mapper
     *     呼び出しを記録したモック
     * @param <M>
     *     Mapperの型
     * @return 検索条件を反映したSQL
     */
    static <M> BoundSql capture(Class<M> type, M mapper) {
        var calls = mockingDetails(mapper).getInvocations();
        assertEquals(1, calls.size());
        var call = calls.iterator().next();
        var config = new Configuration();
        config.addMapper(type);
        var resolver = new ParamNameResolver(config, call.getMethod());
        return config.getMappedStatement(type.getName() + "." + call.getMethod().getName())
                .getBoundSql(resolver.getNamedParams(call.getArguments()));
    }

    /**
     * 固定SQLと動的SQLのバインド値をプレースホルダ順に返す。
     *
     * @param sql
     *     検証対象のSQL
     * @return バインド値
     */
    static List<Object> values(BoundSql sql) {
        var parameters = SystemMetaObject.forObject(sql.getParameterObject());
        return sql.getParameterMappings().stream()
                .map(mapping -> mapping.getProperty())
                .map(property -> sql.hasAdditionalParameter(property)
                        ? sql.getAdditionalParameter(property) : parameters.getValue(property))
                .toList();
    }
}
