package jp.co.ha.root.contents.user;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.cache.RootRoleMtCacheComponent;
import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.db.crud.create.RootLoginInfoCreateService;
import jp.co.ha.business.db.crud.create.impl.RootUserRoleDetailMtCreateServiceImpl;
import jp.co.ha.business.db.crud.create.impl.RootUserRoleMngMtCreateServiceImpl;
import jp.co.ha.business.db.crud.delete.impl.RootUserRoleDetailMtDeleteServiceImpl;
import jp.co.ha.business.db.crud.read.impl.RootLoginInfoSearchServiceImpl;
import jp.co.ha.business.db.crud.read.impl.RootRoleMtSearchServiceImpl;
import jp.co.ha.business.db.crud.update.impl.RootLoginInfoUpdateServiceImpl;
import jp.co.ha.common.db.EntityCrypter;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.config.DbConfig;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.user.controller.UserEditApiController;
import jp.co.ha.root.contents.user.controller.UserEntryApiController;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;
import jp.co.ha.root.type.RootRoleType;

/**
 * 管理者API、MyBatis、JDBCを通して、ログイン情報と権限の一括確定およびチェック例外時のロールバックを検証する。
 *
 * @version 1.0.0
 */
public class RootUserTransactionTest {

    /**
     * 権限の登録後にハッシュ化が失敗すると、それまでの書き込みが取り消されることを確認する。
     */
    @Test
    void rollsBackNewRoleRowsAfterCheckedException() {
        withDatabase((context, jdbc) -> {
            var failure = new SystemException(CommonErrorCode.UNEXPECTED_ERROR,
                    "test encoding failure");
            when(context.getBean(PasswordEncoder.class).encode("registration-example"))
                    .thenAnswer(invocation -> {
                        assertEquals(1, jdbc.queryForObject(
                                "SELECT COUNT(*) FROM ROOT_USER_ROLE_MNG_MT",
                                Integer.class));
                        assertEquals(1, jdbc.queryForObject(
                                "SELECT COUNT(*) FROM ROOT_USER_ROLE_DETAIL_MT",
                                Integer.class));
                        throw failure;
                    });

            var response = context.getBean(UserEntryApiController.class)
                    .entry(entryRequest());

            assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
            assertEquals("data regist error",
                    response.getBody().getErrorList().getFirst().getMessage());
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ROOT_USER_ROLE_MNG_MT", Integer.class));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM ROOT_USER_ROLE_DETAIL_MT", Integer.class));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ROOT_LOGIN_INFO",
                    Integer.class));
            verify(context.getBean(SlackApiComponent.class)).sendError(ContentType.ROOT,
                    failure);
        });
    }

    /**
     * 登録が確定し、編集時のチェック例外で元の権限が復元され、再試行で変更が確定することを確認する。
     */
    @Test
    void commitsRegistrationAndRestoresOriginalRoleWhenEditFails() {
        withDatabase((context, jdbc) -> {
            var encoder = context.getBean(PasswordEncoder.class);
            when(encoder.encode("registration-example")).thenReturn("original-hash");
            var registered = context.getBean(UserEntryApiController.class)
                    .entry(entryRequest());
            assertEquals(HttpStatus.OK, registered.getStatusCode());
            long id = registered.getBody().getSeqLoginId();
            assertEquals(List.of("01"), roles(jdbc, id));

            var request = new UserEditApiRequest();
            request.setRoles(List.of(RootRoleType.ADMIN));
            request.setPassword("updated-example");
            request.setPasswordExpire(LocalDate.now().plusMonths(6));
            request.setRemarks("updated");
            var failure = new SystemException(CommonErrorCode.UNEXPECTED_ERROR,
                    "test encoding failure");
            when(encoder.encode("updated-example")).thenAnswer(invocation -> {
                assertEquals(List.of("00"), roles(jdbc, id));
                throw failure;
            }).thenReturn("updated-hash");
            var editor = context.getBean(UserEditApiController.class);

            var rejected = editor.edit(id, request);

            assertEquals(HttpStatus.BAD_REQUEST, rejected.getStatusCode());
            assertEquals("data update error",
                    rejected.getBody().getErrorList().getFirst().getMessage());
            assertEquals(List.of("01"), roles(jdbc, id));
            assertNull(jdbc.queryForObject(
                    "SELECT REMARKS FROM ROOT_LOGIN_INFO WHERE SEQ_ROOT_LOGIN_INFO_ID = ?",
                    String.class, id));
            verify(context.getBean(SlackApiComponent.class)).sendError(ContentType.ROOT,
                    failure);

            assertEquals(HttpStatus.OK, editor.edit(id, request).getStatusCode());
            assertEquals(List.of("00"), roles(jdbc, id));
            assertEquals("updated", jdbc.queryForObject(
                    "SELECT REMARKS FROM ROOT_LOGIN_INFO WHERE SEQ_ROOT_LOGIN_INFO_ID = ?",
                    String.class, id));
        });
    }

    /**
     * 管理者の登録要求に必要なテストデータを生成する。
     *
     * @return パスワード照合を通過する登録要求
     */
    private UserEntryApiRequest entryRequest() {
        var request = new UserEntryApiRequest();
        request.setPassword("registration-example");
        request.setConfPassword("registration-example");
        return request;
    }

    /**
     * 登録された管理者に関連付けられた権限コードを参照する。
     *
     * @param jdbc
     *     管理者APIと同じデータソースを利用するJDBCテンプレート
     * @param id
     *     管理者のログインID
     * @return 関連付け済みの権限コード
     */
    private List<String> roles(JdbcTemplate jdbc, long id) {
        return jdbc.queryForList("""
                SELECT R.ROLE FROM ROOT_LOGIN_INFO L
                JOIN ROOT_USER_ROLE_DETAIL_MT D
                  ON D.SEQ_ROOT_USER_ROLE_MNG_MT_ID = L.SEQ_ROOT_USER_ROLE_MNG_MT_ID
                JOIN ROOT_ROLE_MT R ON R.SEQ_ROOT_ROLE_MT_ID = D.SEQ_ROOT_ROLE_MT_ID
                WHERE L.SEQ_ROOT_LOGIN_INFO_ID = ?
                """, String.class, id);
    }

    /**
     * テスト専用のDBで管理者APIとDBアクセスに使うサービスを起動する。
     *
     * @param assertions
     *     DB初期化後に行う操作と検証
     */
    private void withDatabase(DatabaseAssertions assertions) {
        var encoder = mock(PasswordEncoder.class);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DataSourceAutoConfiguration.class,
                        DataSourceTransactionManagerAutoConfiguration.class,
                        TransactionAutoConfiguration.class,
                        MybatisAutoConfiguration.class, CacheAutoConfiguration.class))
                .withUserConfiguration(DatabaseConfiguration.class)
                .withBean(PasswordEncoder.class, () -> encoder)
                .withBean(EntityCrypter.class, () -> mock(EntityCrypter.class))
                .withBean(SlackApiComponent.class, () -> mock(SlackApiComponent.class))
                .withPropertyValues(
                        "spring.datasource.url=jdbc:h2:mem:" + UUID.randomUUID()
                                + ";MODE=MySQL",
                        "front.url=https://example.test", "front.news.page=10",
                        "front.note.page=10",
                        "front.account.page=10", "front.api.page=10",
                        "front.healthinfo.page=10",
                        "front.inquiry.page=10", "front.job.page=10")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    var dataSource = context.getBean(DataSource.class);
                    new ResourceDatabasePopulator(
                            new ClassPathResource("root-user-transaction-schema.sql"))
                                    .execute(dataSource);
                    assertions.verify(context, new JdbcTemplate(dataSource));
                });
    }

    /**
     * DBを初期化した後に実行する検証を表す。
     *
     * @version 1.0.0
     */
    @FunctionalInterface
    public interface DatabaseAssertions {

        /**
         * 管理者APIへの要求とDB状態の検証を実行する。
         *
         * @param context
         *     管理者APIを取得するコンテキスト
         * @param jdbc
         *     変更結果を確認するJDBCテンプレート
         * @throws BaseException
         *     ハッシュ処理のモックを設定できなかった場合
         */
        void verify(ApplicationContext context, JdbcTemplate jdbc) throws BaseException;
    }

    /**
     * 管理者APIと、トランザクションに参加するMyBatisベースのCRUDサービスを登録する。
     *
     * @version 1.0.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAspectJAutoProxy(proxyTargetClass = true)
    @EnableConfigurationProperties(ApplicationProperties.class)
    @Import({ DbConfig.class, UserWriteTransaction.class, UserEntryApiController.class,
            UserEditApiController.class,
            RootUserRoleDetailMtCreateServiceImpl.class,
            RootUserRoleMngMtCreateServiceImpl.class,
            RootUserRoleDetailMtDeleteServiceImpl.class,
            RootLoginInfoSearchServiceImpl.class,
            RootRoleMtSearchServiceImpl.class, RootLoginInfoUpdateServiceImpl.class,
            RootRoleMtCacheComponent.class })
    public static class DatabaseConfiguration {

        /**
         * H2で未対応の採番SQL（@@IDENTITY）を使うログイン情報の登録を、JDBCの生成キー取得で代替する。
         *
         * @param dataSource
         *     MyBatisのサービスと同じトランザクションに参加するデータソース
         * @return ログイン情報を登録し、採番したログインIDを設定するサービス
         */
        @Bean
        RootLoginInfoCreateService rootLoginInfoCreateService(DataSource dataSource) {
            var insert = new SimpleJdbcInsert(dataSource).withTableName("ROOT_LOGIN_INFO")
                    .usingColumns("SEQ_ROOT_USER_ROLE_MNG_MT_ID", "PASSWORD",
                            "PASSWORD_EXPIRE",
                            "DELETE_FLAG", "REG_DATE", "UPDATE_DATE")
                    .usingGeneratedKeyColumns("SEQ_ROOT_LOGIN_INFO_ID");
            return entity -> {
                var now = DateTimeUtil.getSysDate();
                var key = insert.executeAndReturnKey(Map.of(
                        "SEQ_ROOT_USER_ROLE_MNG_MT_ID",
                        entity.getSeqRootUserRoleMngMtId(),
                        "PASSWORD", entity.getPassword(),
                        "PASSWORD_EXPIRE", entity.getPasswordExpire(),
                        "DELETE_FLAG", entity.getDeleteFlag(),
                        "REG_DATE", now,
                        "UPDATE_DATE", now));
                entity.setSeqRootLoginInfoId(key.longValue());
            };
        }
    }
}
