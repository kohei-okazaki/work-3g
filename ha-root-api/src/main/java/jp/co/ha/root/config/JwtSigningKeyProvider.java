package jp.co.ha.root.config;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;

/**
 * JWTの署名鍵を提供するProvider
 * 
 * @version 1.0.0
 */
@Component
public class JwtSigningKeyProvider {

    /** 管理 API の JWT 署名鍵を取得する際のパラメーター名 */
    private static final String KEY = "root_jwt_secret";
    /** 暗号化された JWT 署名鍵を取得するための Systems Manager アクセスコンポーネント */
    private final AwsSystemsManagerComponent ssm;
    /** 発行と検証で共有する署名鍵と、鍵長から決まる署名方式 */
    private SigningKey signingKey;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param ssm
     *     暗号化された JWT 署名鍵を取得するための Systems Manager アクセスコンポーネント
     */
    public JwtSigningKeyProvider(AwsSystemsManagerComponent ssm) {
        this.ssm = ssm;
    }

    /**
     * 初回呼び出し時に署名鍵を読み込み、以降は取得済みの鍵を再利用する。
     *
     * @return JWT の署名と検証に使用する鍵と署名方式
     * @throws IllegalStateException
     *     署名鍵のパラメーターを取得できないか、鍵長が不足する場合
     */
    public synchronized SigningKey get() {
        if (signingKey == null) {
            try {
                signingKey = signingKey(
                            ssm.getValue(KEY, true).getBytes(StandardCharsets.UTF_8));
            } catch (BaseException e) {
                throw new IllegalStateException("Failed to load JWT secret from SSM", e);
            }
        }
        return signingKey;
    }

    /**
     * 旧発行処理と同じ鍵長の境界で HMAC の署名方式を決定する。
     *
     * @param bytes
     *     復号したパラメーターの UTF-8 バイト列
     * @return 署名鍵と許可する署名方式
     * @throws IllegalStateException
     *     鍵長が 256 ビット未満の場合
     */
    private SigningKey signingKey(byte[] bytes) {
        if (bytes.length >= 64) {
            return new SigningKey(new SecretKeySpec(bytes, "HmacSHA512"), MacAlgorithm.HS512);
        }
        if (bytes.length >= 48) {
            return new SigningKey(new SecretKeySpec(bytes, "HmacSHA384"), MacAlgorithm.HS384);
        }
        if (bytes.length >= 32) {
            return new SigningKey(new SecretKeySpec(bytes, "HmacSHA256"), MacAlgorithm.HS256);
        }
        throw new IllegalStateException("JWT の署名鍵には 256 ビット以上が必要です");
    }

    /**
     * 署名鍵と署名方式を一組で管理し、発行と検証の方式を一致させる。
     *
     * @param key
     *     HMAC 署名鍵
     * @param algorithm
     *     署名と検証に使用する方式
     * @version 1.0.0
     */
    public record SigningKey(SecretKey key, MacAlgorithm algorithm) {
    }
}
