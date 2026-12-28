package jp.co.ha.api.config;

import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jp.co.ha.business.config.BusinessConfig;
import jp.co.ha.common.config.CommonConfig;
import jp.co.ha.common.web.filter.AlbRequestFilter;
import jp.co.ha.db.config.DbConfig;

/**
 * 健康管理APIのコンポーネントと、APIリクエストに適用するセキュリティフィルターを設定する。
 * 
 * @version 1.0.0
 */
@Configuration
@ComponentScan(basePackages = {
        "jp.co.ha.api.*.controller",
        "jp.co.ha.api.*.service",
        "jp.co.ha.api.exception"
})
// commonプロジェクトなどのbean定義を読込
@Import({
        CommonConfig.class,
        DbConfig.class,
        BusinessConfig.class
})
public class ApiConfig implements WebMvcConfigurer {

    /**
     * dev の ALB 経由の要求だけで転送ヘッダーを解釈する。
     *
     * @param host
     *     公開ホスト名
     * @param subnets
     *     ALB の配置先 CIDR
     * @param port
     *     ALB 専用ポート
     * @return HTTPS 終端の検証フィルター
     */
    @Bean
    @Profile("dev")
    AlbRequestFilter albRequestFilter(@Value("${app.alb.host:}") String host,
            @Value("${app.alb.subnets:}") String[] subnets,
            @Value("${app.alb.port:8081}") int port) {
        return new AlbRequestFilter(host, subnets, port, "/actuator/health/liveness");
    }

    /**
     * Cloud Map 用の HTTP ポートと ALB 専用の受信ポートを分離する。
     *
     * @param port
     *     ALB 専用ポート
     * @return Tomcat の追加コネクター設定
     */
    @Bean
    @Profile("dev")
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> albConnector(
            @Value("${app.alb.port:8081}") int port) {
        return factory -> {
            var connector = new Connector(factory.getProtocol());
            connector.setPort(port);
            factory.addAdditionalConnectors(connector);
        };
    }

    /**
     * 認証マネージャーの構築は Spring Security に委ね、API リクエストにはフォームログインと CSRF 保護を適用しないフィルターチェーンを構成する。
     *
     * @param http
     *     HTTP リクエストのセキュリティ設定を組み立てるビルダー
     * @return API リクエスト用のセキュリティフィルターチェーン
     * @throws Exception
     *     フィルターチェーンの構築に失敗した場合
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers.httpStrictTransportSecurity(hsts -> hsts
                        .requestMatcher(AlbRequestFilter::isTrustedHttps)
                        .maxAgeInSeconds(86400).includeSubDomains(false).preload(false)))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .formLogin(e -> e.disable());

        return http.build();
    }

}
