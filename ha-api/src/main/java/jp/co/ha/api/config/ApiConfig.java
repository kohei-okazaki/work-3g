package jp.co.ha.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jp.co.ha.business.config.BusinessConfig;
import jp.co.ha.common.config.CommonConfig;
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
     * 認証マネージャーの構築は Spring Security に委ね、API リクエストには
     * フォームログインと CSRF 保護を適用しないフィルターチェーンを構成する。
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
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .formLogin(e -> e.disable());

        return http.build();
    }

}
