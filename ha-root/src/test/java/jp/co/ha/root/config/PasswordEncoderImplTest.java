package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;

/**
 * 管理者パスワードのハッシュ照合と失敗時の例外変換を検証する。
 *
 * @version 1.0.0
 */
public class PasswordEncoderImplTest {

    /**
     * エンコーダーが生成したハッシュと保存値を照合することを確認する。
     *
     * @throws BaseException
     *     ハッシュエンコーダーのモック設定に失敗した場合
     */
    @Test
    void comparesEncodedPassword() throws BaseException {
        HashEncoder encoder = mock(HashEncoder.class);
        when(encoder.encode("example", "")).thenReturn("hash");
        PasswordEncoderImpl passwordEncoder = new PasswordEncoderImpl();
        ReflectionTestUtils.setField(passwordEncoder, "encoder", encoder);

        assertEquals("hash", passwordEncoder.encode("example"));
        assertTrue(passwordEncoder.matches("example", "hash"));
        assertFalse(passwordEncoder.matches("example", "other"));
    }

    /** 未指定のパスワードや保存ハッシュは、ハッシュ化せずに照合失敗とする。 */
    @Test
    void rejectsMissingPasswordOrHash() {
        HashEncoder encoder = mock(HashEncoder.class);
        PasswordEncoderImpl passwordEncoder = new PasswordEncoderImpl();
        ReflectionTestUtils.setField(passwordEncoder, "encoder", encoder);

        assertNull(passwordEncoder.encode(null));
        assertFalse(passwordEncoder.matches(null, "hash"));
        assertFalse(passwordEncoder.matches("example", null));
        assertFalse(passwordEncoder.matches(null, null));
        verifyNoInteractions(encoder);
    }

    /** ハッシュ化の結果が null の場合は、保存ハッシュと一致しないことを確認する。 */
    @Test
    void rejectsMissingEncodingResult() {
        HashEncoder encoder = mock(HashEncoder.class);
        PasswordEncoderImpl passwordEncoder = new PasswordEncoderImpl();
        ReflectionTestUtils.setField(passwordEncoder, "encoder", encoder);

        assertFalse(passwordEncoder.matches("example", "hash"));
    }

    /**
     * ハッシュ生成時のチェック例外を認証処理用の実行時例外へ変換する。
     *
     * @throws BaseException
     *     ハッシュエンコーダーのモック設定に失敗した場合
     */
    @Test
    void wrapsEncodingError() throws BaseException {
        HashEncoder encoder = mock(HashEncoder.class);
        when(encoder.encode("example", "")).thenThrow(
                new SystemException(new IOException("hash failed")));
        PasswordEncoderImpl passwordEncoder = new PasswordEncoderImpl();
        ReflectionTestUtils.setField(passwordEncoder, "encoder", encoder);

        assertThrows(SystemRuntimeException.class, () -> passwordEncoder.encode("example"));
    }
}
