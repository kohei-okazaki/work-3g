package jp.co.ha.common.web.filter;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.web.filter.ForwardedHeaderFilter;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * ALB 専用の受信ポートで HTTPS 終端を検証し、Spring Security より前に外部 URL を復元する。<br>
 * 同一サブネットの他タスクを排除するため、専用ポートの受信元 SG は ALB に限定する。
 *
 * @version 1.0.0
 */
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AlbRequestFilter extends OncePerRequestFilter {

    /** ALB が接続元を末尾に追加するヘッダー */
    private static final String CLIENTS = "X-Forwarded-For";
    /** 検証済みの HTTPS 終端を示すリクエスト属性 */
    private static final String VERIFIED = AlbRequestFilter.class.getName() + ".verified";
    /** 公開ホスト名 */
    private final String host;
    /** ALB の配置先 */
    private final List<IpAddressMatcher> subnets;
    /** ALB 専用ポート。内部通信用の待受がない場合は全ポートを検証する。 */
    private final int albPort;
    /** ALB が直接監視するパス */
    private final String healthPath;
    /** ALB が付与し、検証を通過した X-Forwarded-* だけを解釈する。 */
    private final ForwardedHeaderFilter forwardedFilter = new ForwardedHeaderFilter(false);
    /** 内部通信では転送ヘッダーを除去するだけにする。 */
    private final ForwardedHeaderFilter internalFilter = new ForwardedHeaderFilter(false);

    /**
     * ALB の受信条件を設定する。
     *
     * @param host
     *     公開ホスト名
     * @param subnets
     *     ALB のサブネット CIDR
     * @param albPort
     *     ALB 専用ポート。全ポートで検証する場合は 0
     * @param healthPath
     *     ヘルスチェックのパス
     */
    public AlbRequestFilter(String host, String[] subnets, int albPort,
            String healthPath) {
        this.host = host;
        this.subnets = Arrays.stream(subnets).map(IpAddressMatcher::new).toList();
        this.albPort = albPort;
        this.healthPath = healthPath;
        internalFilter.setRemoveOnly(true);
    }

    /**
     * Spring Security が HSTS を返せる要求か判定する。
     *
     * @param request
     *     検証対象
     * @return 検証済みの HTTPS 要求の場合は true
     */
    public static boolean isTrustedHttps(HttpServletRequest request) {
        return request.isSecure() && Boolean.TRUE.equals(request.getAttribute(VERIFIED));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        if ((albPort != 0 && request.getLocalPort() != albPort)
                || ("GET".equals(request.getMethod())
                        && healthPath.equals(request.getRequestURI()))) {
            internalFilter.doFilter(request, response, chain);
            return;
        }
        if (!validOrigin(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        // ALB の append モードでは左側は利用者が指定できる。回数制限には末尾の実 IP だけを使う。
        var clients = Collections.list(request.getHeaders(CLIENTS));
        String last = clients.isEmpty() ? "" : clients.getLast();
        String address;
        try {
            address = InetAddress
                    .ofLiteral(last.substring(last.lastIndexOf(',') + 1).trim())
                    .getHostAddress();
        } catch (@SuppressWarnings("unused") IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        request.setAttribute(VERIFIED, true);
        forwardedFilter.doFilter(new HttpServletRequestWrapper(request) {
            @Override
            public String getHeader(String name) {
                return CLIENTS.equalsIgnoreCase(name) ? address : super.getHeader(name);
            }

            @Override
            public Enumeration<String> getHeaders(String name) {
                return CLIENTS.equalsIgnoreCase(name)
                        ? Collections.enumeration(List.of(address))
                        : super.getHeaders(name);
            }
        }, response, chain);
    }

    /**
     * 接続元と公開ホスト、HTTPS リスナーの値を照合し、競合する転送情報を拒否する。
     *
     * @param request
     *     転送情報の適用前の要求
     * @return ALB のみが許可された経路で公開 URL と一致する場合は true
     */
    private boolean validOrigin(HttpServletRequest request) {
        var hosts = Collections.list(request.getHeaders(HttpHeaders.HOST));
        return !host.isBlank() && host.equalsIgnoreCase(request.getServerName())
                && hosts.size() == 1 && (host.equalsIgnoreCase(hosts.getFirst())
                        || (host + ":443").equalsIgnoreCase(hosts.getFirst()))
                && subnets.stream().anyMatch(subnet -> subnet.matches(request))
                && Collections.list(request.getHeaders("X-Forwarded-Proto"))
                        .equals(List.of("https"))
                && Collections.list(request.getHeaders("X-Forwarded-Port"))
                        .equals(List.of("443"))
                && request.getHeader("Forwarded") == null
                && request.getHeader("X-Forwarded-Host") == null
                && request.getHeader("X-Forwarded-Prefix") == null
                && request.getHeader("X-Forwarded-Ssl") == null;
    }
}
