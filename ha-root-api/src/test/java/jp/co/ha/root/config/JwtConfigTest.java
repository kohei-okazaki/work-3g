package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.root.config.JwtSigningKeyProvider.SigningKey;

/**
 * 旧形式の署名との互換性、鍵長の境界、管理 API の必須クレームを検証する。
 *
 * @version 1.0.0
 */
public class JwtConfigTest {

    /**
     * テスト間で共有しない一時的な署名鍵を生成する。
     *
     * @return テスト専用の HS256 署名鍵
     */
    static SigningKey newSigningKey() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return new SigningKey(new SecretKeySpec(bytes, "HmacSHA256"), MacAlgorithm.HS256);
    }

    /**
     * 発行実装に依存せず、旧形式と同じ alg のみのヘッダーを持つ署名済み JWT を作る。
     *
     * @param key
     *     署名方式と鍵
     * @param claims
     *     任意のクレームを表す JSON
     * @return 署名済み JWT
     * @throws GeneralSecurityException
     *     テスト用の署名を生成できない場合
     */
    static String sign(SigningKey key, String claims) throws GeneralSecurityException {
        var base64 = Base64.getUrlEncoder().withoutPadding();
        String header = "{\"alg\":\"" + key.algorithm().getName() + "\"}";
        String input = base64.encodeToString(header.getBytes(StandardCharsets.UTF_8))
                + "." + base64.encodeToString(claims.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance(key.key().getAlgorithm());
        mac.init(key.key());
        return input + "." + base64
                .encodeToString(mac.doFinal(input.getBytes(StandardCharsets.US_ASCII)));
    }

    /**
     * 旧発行処理と同じ鍵長の境界で署名と検証の方式が一致することを確認する。
     *
     * @param length
     *     テスト用の鍵のバイト数
     * @param expected
     *     旧発行処理で選択される署名方式
     * @throws Exception
     *     テスト用の署名またはパラメーターの準備に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "32,HS256", "47,HS256", "48,HS384", "63,HS384", "64,HS512", "80,HS512" })
    void preservesSigningAlgorithm(int length, MacAlgorithm expected) throws Exception {
        var ssm = mock(AwsSystemsManagerComponent.class);
        String secret = UUID.randomUUID().toString().repeat(3).substring(0, length);
        when(ssm.getValue("root_jwt_secret", true)).thenReturn(secret);
        var provider = new JwtSigningKeyProvider(ssm);
        var config = new JwtConfig();
        var decoder = config.jwtDecoder(provider);
        Instant now = Instant.now();
        String claims = """
                {"sub":"42","iat":%d,"exp":%d}
                """.formatted(now.getEpochSecond(),
                now.plusSeconds(3600).getEpochSecond());
        assertEquals(expected, provider.get().algorithm());
        assertEquals("42", decoder.decode(sign(provider.get(), claims)).getSubject());
        var issued = config.jwtEncoder(provider)
                .encode(JwtEncoderParameters.from(JwtClaimsSet.builder()
                        .subject("42").issuedAt(now).expiresAt(now.plusSeconds(3600))
                        .build()));
        assertEquals(expected.getName(),
                decoder.decode(issued.getTokenValue()).getHeaders().get("alg"));

        if (expected != MacAlgorithm.HS256) {
            var weaker = new SigningKey(
                    new SecretKeySpec(provider.get().key().getEncoded(), "HmacSHA256"),
                    MacAlgorithm.HS256);
            String token = sign(weaker, claims);
            assertThrows(BadJwtException.class, () -> decoder.decode(token));
        }
    }

    /**
     * 短すぎる鍵の使用を拒否する。
     *
     * @throws Exception
     *     テスト用のパラメーター設定に失敗した場合
     */
    @Test
    void rejectsShortKey() throws Exception {
        var ssm = mock(AwsSystemsManagerComponent.class);
        when(ssm.getValue("root_jwt_secret", true)).thenReturn("あ".repeat(10) + "x");
        assertThrows(IllegalStateException.class, new JwtSigningKeyProvider(ssm)::get);
    }

    /**
     * 発行からちょうど8時間の期限を許可し、1秒でも長い期限は署名が正しくても拒否する。
     *
     * @throws GeneralSecurityException
     *     テスト用の署名を生成できない場合
     */
    @Test
    void limitsLifetimeToEightHoursFromIssue() throws GeneralSecurityException {
        var provider = mock(JwtSigningKeyProvider.class);
        var key = newSigningKey();
        when(provider.get()).thenReturn(key);
        var decoder = new JwtConfig().jwtDecoder(provider);
        long issuedAt = Instant.now().minusSeconds(3600).getEpochSecond();
        long limit = issuedAt + 8 * 3600;
        String claims = """
                {"sub":"42","iat":%d,"exp":%d}
                """;

        assertEquals("42", decoder.decode(sign(key, claims.formatted(issuedAt, limit)))
                .getSubject());
        String overLimit = sign(key, claims.formatted(issuedAt, limit + 1));
        assertThrows(BadJwtException.class, () -> decoder.decode(overLimit));
    }

    /**
     * 署名が正しくても必須クレームが欠ける場合や日時が無効な場合は認証しない。
     *
     * @throws GeneralSecurityException
     *     テスト用の署名を生成できない場合
     */
    @Test
    void rejectsInvalidClaims() throws GeneralSecurityException {
        var provider = mock(JwtSigningKeyProvider.class);
        var key = newSigningKey();
        when(provider.get()).thenReturn(key);
        var decoder = new JwtConfig().jwtDecoder(provider);
        long now = Instant.now().getEpochSecond();
        for (String claims : new String[] {
                "{\"sub\":\"42\",\"iat\":%d}".formatted(now),
                "{\"sub\":\"42\",\"exp\":%d}".formatted(now + 60),
                "{\"sub\":\" \",\"iat\":%d,\"exp\":%d}".formatted(now, now + 60),
                "{\"sub\":\"abc\",\"iat\":%d,\"exp\":%d}".formatted(now, now + 60),
                "{\"sub\":\"42\",\"iat\":%d,\"exp\":%d}".formatted(now + 30, now + 60),
                "{\"sub\":\"42\",\"iat\":%d,\"exp\":%d,\"nbf\":%d}".formatted(now,
                        now + 60, now + 30)
        }) {
            String token = sign(key, claims);
            assertThrows(BadJwtException.class, () -> decoder.decode(token));
        }
    }
}
