package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;

/**
 * 署名鍵の取得とキャッシュ、および設定取得失敗時の例外を検証する。
 *
 * @version 1.0.0
 */
public class JwtSigningKeyProviderTest {

    /**
     * 復号を指定して取得した値を署名鍵に変換し、2回目以降は同じ鍵を返すことを確認する。
     *
     * @throws BaseException
     *     テストのパラメータ取得モック設定に失敗した場合
     */
    @Test
    void cachesKeyFromDecryptedParameter() throws BaseException {
        String secret = "0123456789abcdef".repeat(2);
        AwsSystemsManagerComponent ssm = mock(AwsSystemsManagerComponent.class);
        when(ssm.getValue("root_jwt_secret", true)).thenReturn(secret);
        JwtSigningKeyProvider provider = new JwtSigningKeyProvider();
        ReflectionTestUtils.setField(provider, "ssm", ssm);

        SecretKey key = provider.get();

        assertArrayEquals(secret.getBytes(StandardCharsets.UTF_8), key.getEncoded());
        assertSame(key, provider.get());
        verify(ssm).getValue("root_jwt_secret", true);
    }

    /**
     * パラメータを取得できないときは署名鍵の取得元の例外を保持することを確認する。
     *
     * @throws BaseException
     *     テストのパラメータ取得モック設定に失敗した場合
     */
    @Test
    void preservesParameterLookupFailure() throws BaseException {
        SystemException failure = new SystemException(new IOException("parameter lookup"));
        AwsSystemsManagerComponent ssm = mock(AwsSystemsManagerComponent.class);
        when(ssm.getValue("root_jwt_secret", true)).thenThrow(failure);
        JwtSigningKeyProvider provider = new JwtSigningKeyProvider();
        ReflectionTestUtils.setField(provider, "ssm", ssm);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, provider::get);

        assertSame(failure, thrown.getCause());
    }
}
