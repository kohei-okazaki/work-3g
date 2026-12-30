package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.root.Application;

/**
 * Flyway適用済みの専用MySQLと管理APIの認証チェーンでパスワードの登録・変更・照合を確認する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.datasource.url=jdbc:tc:mysql:9.7.4.1-work3g.1:///work3g_root_test",
        "spring.datasource.driver-class-name=org.testcontainers.jdbc.ContainerDatabaseDriver",
        "spring.datasource.username=",
        "spring.datasource.password=",
        "spring.datasource.hikari.minimum-idle=1",
        "spring.flyway.enabled=true"
})
@ActiveProfiles("local")
@MockitoBean(types = SlackApiComponent.class, enforceOverride = true)
public class RootPasswordIntegrationTest {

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
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String password = "あ".repeat(71) + "B";
        String registration = """
                {"password":"%s","conf_password":"%s"}
                """;
        String tooLong = password + "x";
        mvc.perform(post("/api/root/user").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(registration.formatted(tooLong, tooLong)))
                .andExpect(status().isBadRequest());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ROOT_USER_ROLE_MNG_MT",
                Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ROOT_LOGIN_INFO",
                Integer.class));

        mvc.perform(post("/api/root/user").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(registration.formatted(password, password)))
                .andExpect(status().isOk());
        long seqLoginId = jdbc.queryForObject(
                "SELECT SEQ_ROOT_LOGIN_INFO_ID FROM ROOT_LOGIN_INFO", Long.class);
        String query = "SELECT PASSWORD FROM ROOT_LOGIN_INFO WHERE SEQ_ROOT_LOGIN_INFO_ID = ?";
        String original = jdbc.queryForObject(query, String.class, seqLoginId);
        assertTrue(original.startsWith("{pbkdf2-sha256}"));
        assertTrue(encoder.matches(password, original));
        assertEquals("9999-12-31", jdbc.queryForObject("SELECT PASSWORD_EXPIRE FROM ROOT_LOGIN_INFO", String.class));
        MockHttpSession session = login(mvc, seqLoginId, password, 200);
        assertNotNull(session);
        mvc.perform(get("/api/root/user/{id}", seqLoginId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0].value").value("01"));
        assertNull(login(mvc, seqLoginId, tooLong, 401));

        String edit = """
                {"roles":["01"],"password":"%s","current_password":"%s","password_expire":"2099/12/31"}
                """;
        mvc.perform(put("/api/root/user/{id}", seqLoginId)
                .with(csrf()).header(HttpHeaders.AUTHORIZATION, "Bearer malformed")
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/root/user/{id}", seqLoginId).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.replace("01", "00").formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/root/user/{id}", seqLoginId + 1).session(session))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/root/note").param("seq_login_id", String.valueOf(seqLoginId + 1))
                .session(session)).andExpect(status().isForbidden());
        mvc.perform(put("/api/root/dashboard_user/1").session(session).with(csrf()))
                .andExpect(status().isForbidden());
        // DB で権限が変われば、同じセッションでも次の要求から再判定する。
        jdbc.update("""
                UPDATE ROOT_USER_ROLE_DETAIL_MT SET SEQ_ROOT_ROLE_MT_ID =
                (SELECT SEQ_ROOT_ROLE_MT_ID FROM ROOT_ROLE_MT WHERE ROLE = '02')
                WHERE SEQ_ROOT_USER_ROLE_MNG_MT_ID =
                (SELECT SEQ_ROOT_USER_ROLE_MNG_MT_ID FROM ROOT_LOGIN_INFO WHERE SEQ_ROOT_LOGIN_INFO_ID = ?)
                """, seqLoginId);
        mvc.perform(get("/api/root/user/{id}", seqLoginId).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.roles[0].value").value("02"));
        mvc.perform(get("/api/root/top").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/root/note").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"seq_login_id":%d,"title":"テスト","detail":"本文"}
                        """.formatted(seqLoginId + 1))).andExpect(status().isForbidden());
        mvc.perform(put("/api/root/inquiry/1").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"status":"01","seq_login_id":%d}
                        """.formatted(seqLoginId + 1))).andExpect(status().isForbidden());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM ROOT_USER_NOTE_INFO", Integer.class));
        jdbc.update("""
                UPDATE ROOT_USER_ROLE_DETAIL_MT SET SEQ_ROOT_ROLE_MT_ID =
                (SELECT SEQ_ROOT_ROLE_MT_ID FROM ROOT_ROLE_MT WHERE ROLE = '00')
                WHERE SEQ_ROOT_USER_ROLE_MNG_MT_ID =
                (SELECT SEQ_ROOT_USER_ROLE_MNG_MT_ID FROM ROOT_LOGIN_INFO WHERE SEQ_ROOT_LOGIN_INFO_ID = ?)
                """, seqLoginId);
        mvc.perform(put("/api/root/user/{id}", seqLoginId).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"roles":["01"],"password_expire":"2099/12/31"}
                        """)).andExpect(status().isOk());
        for (String current : new String[] { "", "wrong" }) {
            mvc.perform(put("/api/root/user/{id}", seqLoginId).session(session).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(edit.formatted("Changed12-テスト用入力", current)))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(put("/api/root/user/{id}", seqLoginId + 1).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isForbidden());
        for (String invalid : new String[] { tooLong, " ".repeat(73), "short", "password123456789" }) {
            mvc.perform(
                    put("/api/root/user/{id}", seqLoginId).session(session).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(edit.formatted(invalid, password)))
                    .andExpect(status().isBadRequest());
        }
        assertTrue(original.equals(jdbc.queryForObject(query, String.class, seqLoginId)));
        assertEquals("01", jdbc.queryForObject("""
                SELECT R.ROLE FROM ROOT_USER_ROLE_DETAIL_MT D JOIN ROOT_ROLE_MT R
                ON D.SEQ_ROOT_ROLE_MT_ID = R.SEQ_ROOT_ROLE_MT_ID
                """, String.class));

        mvc.perform(put("/api/root/user/{id}", seqLoginId).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(edit.formatted("Changed12-テスト用入力", password)))
                .andExpect(status().isOk());
        assertTrue(encoder.matches("Changed12-テスト用入力",
                jdbc.queryForObject(query, String.class, seqLoginId)));
        mvc.perform(get("/api/root/session").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.seq_login_id").doesNotExist());
        assertTrue(session.isInvalid());
        assertNull(login(mvc, seqLoginId, password, 401));
        assertNotNull(login(mvc, seqLoginId, "Changed12-テスト用入力", 200));

        String legacy = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest("Changed12-テスト用入力".getBytes(StandardCharsets.UTF_8)));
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
     * ログインAPIのステータスを検証し、セッションの認証状態を呼び出し元で確認できるようにする。
     *
     * @param mvc
     *     認証チェーンを適用したクライアント
     * @param seqLoginId
     *     テスト用管理者サイトユーザログイン情報ID
     * @param password
     *     照合するテスト入力
     * @param expected
     *     期待するHTTPステータス
     * @return 認証済みセッション。失敗時はnull
     * @throws Exception
     *     APIの呼び出しに失敗した場合
     */
    private MockHttpSession login(MockMvc mvc, long seqLoginId, String password, int expected)
            throws Exception {
        var result = mvc.perform(post("/api/root/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"seq_login_id":%d,"password":"%s"}
                        """.formatted(seqLoginId, password)))
                .andExpect(status().is(expected)).andExpect(header().doesNotExist(HttpHeaders.AUTHORIZATION))
                .andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        if (expected == 401) {
            assertTrue(session == null || session.getAttribute("SPRING_SECURITY_CONTEXT") == null);
            return null;
        }
        return session;
    }
}
