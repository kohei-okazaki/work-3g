package jp.co.ha.root.config;

import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import jp.co.ha.common.web.filter.AlbRequestFilter;

/**
 * dev の管理画面の許可オリジンを検証し、ALB と内部監視の受信経路を分離する。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@Profile("dev")
public final class RootAlbConfig {

    /** 管理 API の公開ホスト名 */
    private final String host;
    /** ALB の SG からのみ受信するポート */
    private final int port;

    /**
     * 公開 API と同じ環境ドメイン内の別の HTTPS オリジンだけを許可する。
     *
     * @param properties
     *     管理画面の設定
     * @param host
     *     管理 API の公開ホスト名。公開名の準備前は空
     * @param port
     *     ALB 専用ポート
     * @throws IllegalArgumentException
     *     管理画面のオリジンまたはポートが不正な場合
     */
    public RootAlbConfig(ApplicationProperties properties, @Value("${app.alb.host:}") String host,
            @Value("${app.alb.port:8082}") int port) {
        String origin = properties.frontUrl();
        if (!validOrigin(origin, host)) {
            throw new IllegalArgumentException("FRONT_URL に同じ環境の管理画面の HTTPS オリジンを指定してください。");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("APP_ALB_PORT に有効なポート番号を指定してください。");
        }
        this.host = host;
        this.port = port;
    }

    /**
     * Batch からの内部 HTTP は監視に限定し、管理 API のログイン処理に渡さない。
     *
     * @param http
     *     内部監視用のセキュリティ設定
     * @return 管理 API より先に適用する内部通信のフィルターチェーン
     * @throws Exception
     *     チェーンの構築に失敗した場合
     */
    @Bean
    @Order(1)
    SecurityFilterChain monitoringChain(HttpSecurity http) throws Exception {
        return http.securityMatcher(request -> request.getLocalPort() != port)
                .requestCache(cache -> cache.disable())
                .logout(logout -> logout.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(EndpointRequest.to(HealthEndpoint.class)).permitAll()
                        .anyRequest().denyAll())
                .build();
    }

    /**
     * 監視時と内部ポートでは転送情報を破棄し、公開要求では ALB の転送条件を検証する。
     *
     * @param subnets
     *     ALB のサブネット CIDR
     * @return HTTPS 終端の検証フィルター
     */
    @Bean
    AlbRequestFilter albRequestFilter(@Value("${app.alb.subnets:}") String[] subnets) {
        return new AlbRequestFilter(host, subnets, port, "/actuator/health/liveness");
    }

    /**
     * 内部監視用の HTTP ポートに加えて ALB 専用ポートを待ち受ける。
     *
     * @return Tomcat の追加コネクター設定
     */
    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> albConnector() {
        return factory -> {
            var connector = new Connector(factory.getProtocol());
            connector.setPort(port);
            factory.addAdditionalConnectors(connector);
        };
    }

    /**
     * 公開名が未設定の初回構築時に限り、許可オリジンを空にして監視だけを行える。
     *
     * @param origin
     *     管理画面の許可オリジン
     * @param host
     *     管理 API の公開ホスト名
     * @return 公開名とオリジンの組み合わせが正しい場合は true
     */
    private static boolean validOrigin(String origin, String host) {
        if (origin.isEmpty()) {
            return host.isEmpty();
        }
        if (!origin.matches("https://([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,}")
                || origin.endsWith(".localhost")) {
            return false;
        }
        return host.isEmpty() || (host.contains(".") && !origin.equals("https://" + host)
                && origin.endsWith(host.substring(host.indexOf('.'))));
    }
}
