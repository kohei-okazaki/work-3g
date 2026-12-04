package jp.co.ha.common.crypt;

import static jp.co.ha.common.aws.AwsSystemsManagerComponent.KEY_CRYPT_KEY;
import static jp.co.ha.common.aws.AwsSystemsManagerComponent.KEY_CRYPT_MODE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;

/**
 * ローカルで用意したテスト鍵によるAESの暗号化と復号を検証する。
 *
 * @version 1.0.0
 */
public class AesCrypterTest {

    /**
     * マルチバイト文字列が暗号化され、復号で元に戻ることを確認する。
     *
     * @throws BaseException
     *     テスト用の暗号化設定の取得に失敗した場合
     */
    @Test
    public void cryptTest() throws BaseException {
        AwsSystemsManagerComponent settings = mock(AwsSystemsManagerComponent.class);
        when(settings.getValue(KEY_CRYPT_MODE)).thenReturn("AES/ECB/PKCS5Padding");
        when(settings.getValue(KEY_CRYPT_KEY)).thenReturn("0123456789abcdef");
        Crypter crypter = new AesCrypter();
        ReflectionTestUtils.setField(crypter, "ssm", settings);

        String value = "あいうえお12345";
        String encryptValue = crypter.encrypt(value);
        String decryptValue = crypter.decrypt(encryptValue);
        assertNotEquals(value, encryptValue);
        assertEquals(value, decryptValue);
    }

    /** 復号できない入力を失敗として扱い、空文字をそのまま返すことを確認する。 */
    @Test
    void rejectsMalformedCiphertextAndPreservesEmptyValue() {
        Crypter crypter = new AesCrypter();
        assertNull(crypter.decrypt("!"));
        assertEquals("", crypter.encrypt(""));
    }

}
