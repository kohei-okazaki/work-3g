package jp.co.ha.root.config;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * 管理 API の発行用エンコーダーと受信用デコーダーを構成する。
 * 公開 API の利用時には SSM への接続を必要としないようにする。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    /**
     * ログイン成功時の署名に使用するエンコーダーを構成する。
     *
     * @param provider
     *     署名鍵と署名方式の取得先
     * @return 管理 API 用の JWT エンコーダー
     */
    @Bean
    @Lazy
    JwtEncoder jwtEncoder(JwtSigningKeyProvider provider) {
        var signingKey = provider.get();
        return NimbusJwtEncoder.withSecretKey(signingKey.key())
                .algorithm(signingKey.algorithm()).build();
    }

    /**
     * 鍵に対応する署名方式に限定し、管理者 ID、発行時刻、期限を必須にする。
     *
     * @param provider
     *     署名鍵と署名方式の取得先
     * @return Resource Server が使用する JWT デコーダー
     */
    @Bean
    @Lazy
    JwtDecoder jwtDecoder(JwtSigningKeyProvider provider) {
        var signingKey = provider.get();
        var decoder = NimbusJwtDecoder.withSecretKey(signingKey.key())
                .macAlgorithm(signingKey.algorithm()).build();
        var claimsConverter = MappedJwtClaimSetConverter.withDefaults(Map.of());
        decoder.setClaimSetConverter(claims -> {
            // 標準変換は iat がない場合に exp から補完するため、変換前に確認する。
            if (claims.get(JwtClaimNames.IAT) == null) {
                throw new BadJwtException("JWT の発行時刻が未設定です");
            }
            return claimsConverter.convert(claims);
        });
        var timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(JwtValidators.createDefaultWithValidators(timestamps,
                new JwtClaimValidator<String>(JwtClaimNames.SUB,
                        subject -> subject != null && subject.matches("[0-9]+")),
                new JwtClaimValidator<Instant>(JwtClaimNames.IAT,
                        issuedAt -> issuedAt != null && !issuedAt.isAfter(Instant.now()))));
        return decoder;
    }
}
