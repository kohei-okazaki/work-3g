package jp.co.ha.business.db.crud.read.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Stream;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.cache.BmiRangeMtCacheComponent;
import jp.co.ha.business.cache.RootRoleMtCacheComponent;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.mapper.ApiLogMapper;
import jp.co.ha.db.mapper.BmiRangeMtMapper;
import jp.co.ha.db.mapper.InquiryStatusMtMapper;
import jp.co.ha.db.mapper.InquiryTypeMtMapper;
import jp.co.ha.db.mapper.NewsInfoMapper;
import jp.co.ha.db.mapper.RootLoginInfoMapper;
import jp.co.ha.db.mapper.RootRoleMtMapper;
import jp.co.ha.db.mapper.RootUserNoteInfoMapper;
import jp.co.ha.db.mapper.UserMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 実サービスからMapperへ渡された条件をSQLへ展開し、有効条件と既存の検索範囲を検証する。
 *
 * @version 1.0.0
 */
public class ActiveRecordSearchServiceTest {

    /** 検索条件の時刻境界を検証するために固定したシステム日時。 */
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 1, 2, 12, 0);

    /**
     * 検索サービスごとの呼び出しとSQLの期待値をまとめたテストケース。
     *
     * @param name
     *     テストの表示名
     * @param mapper
     *     呼び出しを捕捉するMapper型
     * @param createService
     *     指定したMapperを使ってサービスを組み立てる関数
     * @param <M>
     *     検索に使うMapperの型
     * @param statement
     *     呼び出すMapperのステートメント名
     * @param search
     *     サービスで実行する検索処理
     * @param values
     *     SQLにバインドされる値の期待値
     * @param sqlFragment
     *     SQLに含まれるべき断片
     * @version 1.0.0
     */
    private record SearchCase<M>(String name, Class<M> mapper, Function<M, ?> createService,
            String statement, Function<Object, Object> search,
            List<Object> values, String sqlFragment) {
        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * 各検索・件数取得処理のSQLが、有効行の絞り込みと個別の検索条件を両方含むことを確認する。
     *
     * @param test
     *     発行するSQLとバインド値の期待値を含むテストケース
     * @param <M>
     *     検索に使うMapperの型
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("searches")
    <M> void everySearchUsesActiveRecordsAndPreservesItsOtherConditions(SearchCase<M> test) {
        AtomicReference<Object> parameter = new AtomicReference<>();
        M mapper = mock(test.mapper(), invocation -> {
            if (invocation.getMethod().getName().equals(test.statement())) {
                parameter.set(invocation.getArgument(0));
                return test.statement().equals("countByExample") ? 0L : List.of();
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });
        Object service = test.createService().apply(mapper);

        try (MockedStatic<DateTimeUtil> clock = mockStatic(DateTimeUtil.class)) {
            clock.when(DateTimeUtil::getSysDate).thenReturn(NOW);
            Object result = test.search().apply(service);
            if (result instanceof Optional<?> optional) {
                assertTrue(optional.isEmpty(), "No valid row must produce an empty result");
            }
        }

        assertNotNull(parameter.get(), "The expected mapper search must be called");
        Configuration configuration = new Configuration();
        configuration.addMapper(test.mapper());
        BoundSql boundSql = configuration
                .getMappedStatement(test.mapper().getName() + "." + test.statement())
                .getBoundSql(parameter.get());
        String sql = boundSql.getSql().replaceAll("\\s+", " ").trim()
                .toUpperCase(Locale.ROOT);
        List<Object> values = boundSql.getParameterMappings().stream()
                .map(ParameterMapping::getValue).toList();
        assertAll(
                () -> assertTrue(sql.contains(test.sqlFragment()), sql),
                () -> assertTrue(sql.contains("DELETE_FLAG = ?"), sql),
                () -> assertEquals(test.values(), values));
    }

    /**
     * 有効行の指定に加えて既存の抽出条件を確認する検索ケースを用意する。
     *
     * @return ID検索、一覧取得、件数取得などを網羅するテストケース
     */
    static Stream<SearchCase<?>> searches() {
        return Stream.of(
                query("user by ID", UserMapper.class,
                        mapper -> new UserSearchServiceImpl(null, mapper, null, null),
                        s -> ((UserSearchServiceImpl) s).findById(42L),
                        List.of(42L, false), "WHERE ( SEQ_USER_ID = ? AND DELETE_FLAG = ? )"),
                count("user count by ID", UserMapper.class,
                        mapper -> new UserSearchServiceImpl(null, mapper, null, null),
                        s -> ((UserSearchServiceImpl) s).countBySeqUserId(42L),
                        List.of(42L, false), "WHERE ( SEQ_USER_ID = ? AND DELETE_FLAG = ? )"),
                count("user total", UserMapper.class,
                        mapper -> new UserSearchServiceImpl(null, mapper, null, null),
                        s -> ((UserSearchServiceImpl) s).countBySeqUserId(null),
                        List.of(false), "WHERE ( DELETE_FLAG = ? )"),
                query("administrator login", RootLoginInfoMapper.class,
                        mapper -> new RootLoginInfoSearchServiceImpl(mapper, null),
                        s -> ((RootLoginInfoSearchServiceImpl) s).findById(42L),
                        List.of(42L, false), "WHERE ( SEQ_ROOT_LOGIN_INFO_ID = ? AND DELETE_FLAG = ? )"),
                query("note by ID", RootUserNoteInfoMapper.class,
                        RootUserNoteInfoSearchServiceImpl::new,
                        s -> ((RootUserNoteInfoSearchServiceImpl) s).findById(42L),
                        List.of(42L, false), "WHERE ( SEQ_ROOT_USER_NOTE_INFO_ID = ? AND DELETE_FLAG = ? )"),
                count("note owner count", RootUserNoteInfoMapper.class,
                        RootUserNoteInfoSearchServiceImpl::new,
                        s -> ((RootUserNoteInfoSearchServiceImpl) s).countBySeqLoginId(42L),
                        List.of(42L, false), "WHERE ( SEQ_ROOT_LOGIN_INFO_ID = ? AND DELETE_FLAG = ? )"),
                count("note total", RootUserNoteInfoMapper.class,
                        RootUserNoteInfoSearchServiceImpl::new,
                        s -> ((RootUserNoteInfoSearchServiceImpl) s).countBySeqLoginId(null),
                        List.of(false), "WHERE ( DELETE_FLAG = ? )"),
                query("news by ID", NewsInfoMapper.class,
                        NewsInfoSearchServiceImpl::new,
                        s -> ((NewsInfoSearchServiceImpl) s).findById(42L),
                        List.of(42L, false), "WHERE ( SEQ_NEWS_INFO_ID = ? AND DELETE_FLAG = ? )"),
                query("inquiry type order", InquiryTypeMtMapper.class,
                        InquiryTypeMtSearchServiceImpl::new,
                        s -> ((InquiryTypeMtSearchServiceImpl) s).findAll(option("DISP_ORDER", false)),
                        List.of(false), "WHERE ( DELETE_FLAG = ? ) ORDER BY DISP_ORDER DESC"),
                query("inquiry status order", InquiryStatusMtMapper.class,
                        InquiryStatusMtSearchServiceImpl::new,
                        s -> ((InquiryStatusMtSearchServiceImpl) s).findAll(option("INQUIRY_STATUS", false)),
                        List.of(false), "WHERE ( DELETE_FLAG = ? ) ORDER BY INQUIRY_STATUS DESC"),
                query("API log page", ApiLogMapper.class,
                        ApiLogSearchServiceImpl::new,
                        s -> ((ApiLogSearchServiceImpl) s).findAll(option("SEQ_API_LOG_ID", true)),
                        List.of(false, 10L, 5), "WHERE ( DELETE_FLAG = ? ) ORDER BY SEQ_API_LOG_ID DESC LIMIT ?, ?"),
                count("API log ID count", ApiLogMapper.class,
                        ApiLogSearchServiceImpl::new,
                        s -> ((ApiLogSearchServiceImpl) s).countBySeqApiLogId(42L),
                        List.of(42L, false), "WHERE ( SEQ_API_LOG_ID = ? AND DELETE_FLAG = ? )"),
                count("API log total", ApiLogMapper.class,
                        ApiLogSearchServiceImpl::new,
                        s -> ((ApiLogSearchServiceImpl) s).countBySeqApiLogId(null),
                        List.of(false), "WHERE ( DELETE_FLAG = ? )"),
                query("BMI range cache", BmiRangeMtMapper.class,
                        mapper -> new BmiRangeMtSearchServiceImpl(mapper, new BmiRangeMtCacheComponent()),
                        s -> ((BmiRangeMtSearchServiceImpl) s).findAll(),
                        List.of(false), "WHERE ( DELETE_FLAG = ? )"),
                query("role cache", RootRoleMtMapper.class,
                        mapper -> new RootRoleMtSearchServiceImpl(mapper, new RootRoleMtCacheComponent()),
                        s -> ((RootRoleMtSearchServiceImpl) s).findAll(),
                        List.of(false), "WHERE ( DELETE_FLAG = ? )"),
                query("requested roles", RootRoleMtMapper.class,
                        mapper -> new RootRoleMtSearchServiceImpl(mapper, new RootRoleMtCacheComponent()),
                        s -> ((RootRoleMtSearchServiceImpl) s).findByRoles(List.of("00")),
                        List.of(false), "WHERE ( DELETE_FLAG = ? )"),
                query("recovery token validity", UserRecoveryTokenMapper.class,
                        UserRecoveryTokenSearchServiceImpl::new,
                        s -> ((UserRecoveryTokenSearchServiceImpl) s)
                                .findBySeqUserIdAndTokenAndValidTokenCreateDate(42L, "token"),
                        List.of(42L, "token", NOW.minusHours(1), false),
                        "WHERE ( SEQ_USER_ID = ? AND TOKEN = ? AND TOKEN_CREATE_DATE > ? AND DELETE_FLAG = ? )"));
    }

    /**
     * 主キーが未指定なら検索条件を広げず、Mapperを呼び出さずに空の結果を返すことを確認する。
     *
     * @param test
     *     主キー検索サービスとMapperを指定するテストケース
     * @param <M>
     *     検索に使うMapperの型
     */
    @ParameterizedTest
    @MethodSource("primarySearches")
    <M> void nullPrimaryIdReturnsEmptyWithoutBroadeningTheQuery(SearchCase<M> test) {
        M mapper = mock(test.mapper());
        Object service = test.createService().apply(mapper);

        Optional<?> result = ReflectionTestUtils.invokeMethod(service, "findById", (Object) null);

        assertTrue(result.isEmpty());
        verifyNoInteractions(mapper);
    }

    /**
     * 検索ケースから主キーが未指定のときの挙動を検証するケースを選ぶ。
     *
     * @return ユーザ、管理者ログイン、メモ、お知らせの主キー検索ケース
     */
    static Stream<SearchCase<?>> primarySearches() {
        return searches().filter(test -> List.of("user by ID", "administrator login", "note by ID", "news by ID")
                .contains(test.name()));
    }

    /**
     * 一覧や明細の取得時に発行するSQLを検証するケースを作る。
     *
     * @param name
     *     テストの表示名
     * @param mapper
     *     呼び出しを捕捉するMapper型
     * @param createService
     *     指定したMapperを使ってサービスを組み立てる関数
     * @param <M>
     *     検索に使うMapperの型
     * @param search
     *     検証対象のサービスに対して実行する検索
     * @param values
     *     バインド値の期待値
     * @param sql
     *     SQLに含まれるべき検索条件
     * @return レコード取得用の検証ケース
     */
    private static <M> SearchCase<M> query(String name, Class<M> mapper, Function<M, ?> createService,
            Function<Object, Object> search, List<Object> values, String sql) {
        return new SearchCase<>(name, mapper, createService, "selectByExample", search, values, sql);
    }

    /**
     * 件数取得時に発行するSQLを検証するケースを作る。
     *
     * @param name
     *     テストの表示名
     * @param mapper
     *     呼び出しを捕捉するMapper型
     * @param createService
     *     指定したMapperを使ってサービスを組み立てる関数
     * @param <M>
     *     検索に使うMapperの型
     * @param search
     *     検証対象のサービスに対して実行する件数取得
     * @param values
     *     バインド値の期待値
     * @param sql
     *     SQLに含まれるべき検索条件
     * @return 件数取得用の検証ケース
     */
    private static <M> SearchCase<M> count(String name, Class<M> mapper, Function<M, ?> createService,
            Function<Object, Object> search, List<Object> values, String sql) {
        return new SearchCase<>(name, mapper, createService, "countByExample", search, values, sql);
    }

    /**
     * SQLの並び順とページングの動作を確認するための検索オプションを作る。
     *
     * @param column
     *     降順に並べる列名
     * @param page
     *     固定のページ指定を付けるか
     * @return 検証対象の検索に渡すオプション
     */
    private static SelectOption option(String column, boolean page) {
        SelectOptionBuilder builder = new SelectOptionBuilder().orderBy(column, SortType.DESC);
        if (page) {
            builder.pageable(PageRequest.of(2, 5));
        }
        return builder.build();
    }
}
