package jp.co.ha.root.config;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.common.io.encodeanddecode.annotation.Sha256;

/**
 * パスワードエンコードクラス<br>
 * SHA-256でのハッシュ化を行い、SpringSecurityで利用する
 *
 * @version 1.0.0
 */
@Service("passwordEncoderImpl")
public class PasswordEncoderImpl implements PasswordEncoder {

    /** パスワードの照合用ハッシュを SHA-256 で生成するエンコーダー */
    private final HashEncoder encoder;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param encoder
     *     パスワードの照合用ハッシュを SHA-256 で生成するエンコーダー
     */
    public PasswordEncoderImpl(@Sha256 HashEncoder encoder) {
        this.encoder = encoder;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        if (rawPassword == null) {
            return null;
        }
        try {
            return encoder.encode(rawPassword.toString(), "");
        } catch (BaseException e) {
            throw new SystemRuntimeException(e);
        }
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return encodedPassword != null && encodedPassword.equals(encode(rawPassword));
    }

}
