package jp.co.ha.root.config;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Component;

import io.jsonwebtoken.security.Keys;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * JWTの署名鍵を提供するProvider
 * 
 * @version 1.0.0
 */
@Component
public class JwtSigningKeyProvider {

    /** 管理 API の JWT 署名鍵を取得する際のパラメーター名 */
    private static final String KEY = "root_jwt_secret";
    /** JWT 署名鍵の読み込みを記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(JwtSigningKeyProvider.class);

    /** 暗号化された JWT 署名鍵を取得するための Systems Manager アクセスコンポーネント */
    private final AwsSystemsManagerComponent ssm;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param ssm
     *     暗号化された JWT 署名鍵を取得するための Systems Manager アクセスコンポーネント
     */
    public JwtSigningKeyProvider(AwsSystemsManagerComponent ssm) {
        this.ssm = ssm;
    }
    /** 取得済みの JWT 署名鍵。初回取得までは未設定 */
    private SecretKey signingKey;

    /**
     * 初回呼び出し時に署名鍵を読み込み、以降は取得済みの鍵を再利用する。
     *
     * @return JWT の署名と検証に使用する鍵
     * @throws IllegalStateException
     *     署名鍵のパラメーターを取得できない場合
     */
    public SecretKey get() {
        if (signingKey == null) {
            load();
        }
        return signingKey;
    }

    /**
     * 復号済みのパラメーターを、JWT の HMAC 署名に使用する鍵に変換する。
     *
     * @throws IllegalStateException
     *     署名鍵のパラメーターを取得できない場合
     */
    private void load() {

        LOG.debug("key load.");
        try {
            String secret = ssm.getValue(KEY, true);
            signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        } catch (BaseException e) {
            throw new IllegalStateException("Failed to load JWT secret from SSM", e);
        }
    }
}
