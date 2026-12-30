package jp.co.ha.common.web.filter;

import static org.junit.jupiter.api.Assertions.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * ALB と内部 HTTP の信頼境界を検証する。
 *
 * @version 1.0.0
 */
public class AlbRequestFilterTest {

    /** 外部から受け付けるホスト */
    private static final String HOST = "dashboard.example.test";
    /** ALB の専用ポートに適用する検証処理 */
    private final AlbRequestFilter filter = new AlbRequestFilter(HOST, new String[] { "10.0.1.0/24" }, 0,
            "/healthz");

    /**
     * URL とレート制限の接続元を復元し、後続で転送ヘッダーを再解釈させない。
     *
     * @throws Exception
     *     フィルターの実行に失敗した場合
     */
    @Test
    void usesOnlyTheAppendedAddress() throws Exception {
        var request = albRequest();
        request.addHeader("X-Forwarded-For", "192.0.2.44, 198.51.100.21");
        var chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        var result = (HttpServletRequest) chain.getRequest();
        assertTrue(AlbRequestFilter.isTrustedHttps(result));
        assertEquals(443, result.getServerPort());
        assertEquals("https://" + HOST + "/login", result.getRequestURL().toString());
        assertEquals("198.51.100.21", result.getRemoteAddr());
        assertNull(result.getHeader("X-Forwarded-Proto"));
        assertNull(result.getHeader("X-Forwarded-For"));
    }

    /**
     * 内部ポートと死活監視では両形式の転送ヘッダーを除去し、接続情報を変更しない。
     *
     * @param port
     *     受信ポート
     * @param path
     *     要求パス
     * @throws Exception
     *     フィルターの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "80,/login", "8081,/healthz" })
    void removesForwardedHeadersWithoutTrustingInternalRequests(int port, String path) throws Exception {
        var request = albRequest();
        request.setLocalPort(port);
        request.setRequestURI(path);
        request.addHeader("Forwarded", "proto=https");
        request.addHeader("X-Forwarded-Prefix", "/public");
        var chain = new MockFilterChain();
        var portFilter = new AlbRequestFilter(HOST, new String[] { "10.0.1.0/24" }, 8081, "/healthz");
        portFilter.doFilter(request, new MockHttpServletResponse(), chain);

        var result = (HttpServletRequest) chain.getRequest();
        assertFalse(AlbRequestFilter.isTrustedHttps(result));
        assertEquals("http", result.getScheme());
        assertEquals(request.getRemoteAddr(), result.getRemoteAddr());
        assertEquals(path, result.getRequestURI());
        assertNull(result.getHeader("Forwarded"));
        assertNull(result.getHeader("X-Forwarded-For"));
        assertNull(result.getHeader("X-Forwarded-Proto"));
        assertNull(result.getHeader("X-Forwarded-Port"));
        assertNull(result.getHeader("X-Forwarded-Prefix"));
    }

    /**
     * 信頼外のヘッダーと接続元をリダイレクトせず拒否する。
     *
     * @param name
     *     不正な値を設定する項目
     * @param value
     *     検証する入力
     * @throws Exception
     *     フィルターの実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "peer,10.0.2.1", "server,other.example.test", "Host,other.example.test",
            "Host,dashboard.example.test:80", "Forwarded,proto=http;host=other.example.test",
            "X-Forwarded-Host,other.example.test", "X-Forwarded-Proto,http", "X-Forwarded-Port,80",
            "X-Forwarded-Prefix,//other.example.test", "X-Forwarded-Ssl,on",
            "X-Forwarded-For,invalid", "X-Forwarded-For,", "duplicate,https" })
    void rejectsUntrustedOrigins(String name, String value) throws Exception {
        var request = albRequest();
        HttpServletRequest input = request;
        switch (name) {
        case "peer" -> request.setRemoteAddr(value);
        case "server" -> input = new HttpServletRequestWrapper(request) {
            @Override
            public String getServerName() {
                return value;
            }
        };
        case "duplicate" -> request.addHeader("X-Forwarded-Proto", value);
        default -> {
            request.removeHeader(name);
            if (value != null) {
                request.addHeader(name, value);
            }
        }
        }
        var chain = new MockFilterChain();
        var response = new MockHttpServletResponse();
        filter.doFilter(input, response, chain);
        assertEquals(400, response.getStatus());
        assertNull(response.getRedirectedUrl());
        assertNull(chain.getRequest());
    }

    /**
     * ALB の HTTPS リスナーが送る要求を作成する。
     *
     * @return TLS 終端後の HTTP 要求
     */
    private MockHttpServletRequest albRequest() {
        var request = new MockHttpServletRequest("GET", "/login");
        request.setRemoteAddr("10.0.1.5");
        request.setServerName(HOST);
        request.addHeader("Host", HOST + ":443");
        request.addHeader("X-Forwarded-Proto", "https");
        request.addHeader("X-Forwarded-Port", "443");
        request.addHeader("X-Forwarded-For", "192.0.2.4");
        return request;
    }
}
