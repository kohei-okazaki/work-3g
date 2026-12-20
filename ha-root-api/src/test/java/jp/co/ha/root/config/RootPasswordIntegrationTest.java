package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.BeanIds;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.common.io.encodeanddecode.Sha256HashEncoder;
import jp.co.ha.root.Application;

/**
 * Flyway適用済みの専用MySQLと管理APIの認証チェーンでパスワードの登録・変更・照合を確認する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.datasource.url=jdbc:tc:mysql:9.7.4:///work3g_root_test",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=",
        "spring.datasource.password=",
        "spring.datasource.hikari.minimum-idle=1",
        "spring.flyway.enabled=true"
})
@ActiveProfiles("local")
@MockitoBean(types = SlackApiComponent.class, enforceOverride = true)
public class RootPasswordIntegrationTest {

    /** テストごとに生成した署名鍵を使い、外部への鍵取得要求を防止する。 */
    @MockitoBean
    private JwtSigningKeyProvider keys;

    /**
     * 72文字の登録、更新後の認証と旧形式・破損値の拒否を検証する。
     *
     * @param context
     *     実際の認証フィルターを含む管理APIのコンテキスト
     * @param jdbc
     *     保存値と副作用の確認に使うテストDB接続
     * @param encoder
     *     本番と共通のパスワード照合設定
     * @throws Exception
     *     APIの呼び出しまたはテストデータの準備に失敗した場合
     */
    @Test
    void registersEditsAndAuthenticates(@Autowired WebApplicationContext context,
            @Autowired JdbcTemplate jdbc, @Autowired PasswordEncoder encoder)
            throws Exception {
        when(keys.get()).thenReturn(JwtConfigTest.newSigningKey());
        var mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean(BeanIds.SPRING_SECURITY_FILTER_CHAIN,
                        Filter.class))
                .build();
        String password = "あ".repeat(71) + "B";
        String registration = """
                {"password":"%s","conf_password":"%s"}
                """;
        String tooLong = password + "x";
        mvc.perform(post("/api/root/user").contentType(MediaType.APPLICATION_JSON)
                .content(registration.formatted(tooLong, tooLong)))
                .andExpect(status().isBadRequest());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ROOT_USER_ROLE_MNG_MT",
                Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ROOT_LOGIN_INFO",
                Integer.class));

        mvc.perform(post("/api/root/user").contentType(MediaType.APPLICATION_JSON)
                .content(registration.formatted(password, password)))
                .andExpect(status().isOk());
        long seqLoginId = jdbc.queryForObject(
                "SELECT SEQ_ROOT_LOGIN_INFO_ID FROM ROOT_LOGIN_INFO", Long.class);
        String query = "SELECT PASSWORD FROM ROOT_LOGIN_INFO WHERE SEQ_ROOT_LOGIN_INFO_ID = ?";
        String original = jdbc.queryForObject(query, String.class, seqLoginId);
        assertTrue(original.startsWith("{pbkdf2-sha256}"));
        assertTrue(encoder.matches(password, original));
        assertEquals("9999-12-31", jdbc.queryForObject("SELECT PASSWORD_EXPIRE FROM ROOT_LOGIN_INFO", String.class));
        String jwt = login(mvc, seqLoginId, password, 200);
        assertNotNull(jwt);
        mvc.perform(get("/api/root/user/{id}", seqLoginId).header(HttpHeaders.AUTHORIZATION, jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0].value").value("01"));
        assertNull(login(mvc, seqLoginId, tooLong, 401));

        String edit = """
                {"roles":["00"],"password":"%s","current_password":"%s","password_expire":"2099/12/31"}
                """;
        mvc.perform(put("/api/root/user/{id}", seqLoginId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer malformed")
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isForbidden());
        for (String current : new String[] { "", "wrong" }) {
            mvc.perform(put("/api/root/user/{id}", seqLoginId).header(HttpHeaders.AUTHORIZATION, jwt)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(edit.formatted("Changed12-テスト用入力", current)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(put("/api/root/user/{id}", seqLoginId + 1).header(HttpHeaders.AUTHORIZATION, jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("password change requires own account"));
        for (String invalid : new String[] { tooLong, " ".repeat(73), "short", "password123456789" }) {
            mvc.perform(
                    put("/api/root/user/{id}", seqLoginId).header(HttpHeaders.AUTHORIZATION, jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(edit.formatted(invalid, password)))
                    .andExpect(status().isBadRequest());
        }
        assertTrue(original.equals(jdbc.queryForObject(query, String.class, seqLoginId)));
        assertEquals("01", jdbc.queryForObject("""
                SELECT R.ROLE FROM ROOT_USER_ROLE_DETAIL_MT D JOIN ROOT_ROLE_MT R
                ON D.SEQ_ROOT_ROLE_MT_ID = R.SEQ_ROOT_ROLE_MT_ID
                """, String.class));

        mvc.perform(put("/api/root/user/{id}", seqLoginId).header(HttpHeaders.AUTHORIZATION, jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isOk());
        assertTrue(encoder.matches("Changed12-テスト用入力",
                jdbc.queryForObject(query, String.class, seqLoginId)));
        assertNull(login(mvc, seqLoginId, password, 401));
        assertNotNull(login(mvc, seqLoginId, "Changed12-テスト用入力", 200));

        String legacy = new Sha256HashEncoder().encode("Changed12-テスト用入力", "");
        for (String invalid : new String[] { legacy, "{noop}Changed12-テスト用入力", "{unknown}value",
                "{bcrypt}broken", "{bcrypt}$2a$99$" + "a".repeat(53) }) {
            jdbc.update(
                    "UPDATE ROOT_LOGIN_INFO SET PASSWORD = ? WHERE SEQ_ROOT_LOGIN_INFO_ID = ?",
                    invalid, seqLoginId);
            assertNull(login(mvc, seqLoginId, "Changed12-テスト用入力", 401));
            assertTrue(invalid.equals(jdbc.queryForObject(query, String.class, seqLoginId)));
        }
    }

    /**
     * ログインAPIのステータスを検証し、JWTの発行有無を呼び出し元で確認できるようにする。
     *
     * @param mvc
     *     認証チェーンを適用したクライアント
     * @param seqLoginId
     *     テスト用管理者サイトユーザログイン情報ID
     * @param password
     *     照合するテスト入力
     * @param expected
     *     期待するHTTPステータス
     * @return 認証ヘッダー。未発行の場合はnull
     * @throws Exception
     *     APIの呼び出しに失敗した場合
     */
    private String login(MockMvc mvc, long seqLoginId, String password, int expected)
            throws Exception {
        return mvc.perform(post("/api/root/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"seq_login_id":%d,"password":"%s"}
                        """.formatted(seqLoginId, password)))
                .andExpect(status().is(expected)).andReturn().getResponse()
                .getHeader(HttpHeaders.AUTHORIZATION);
    }
}
