package jp.co.ha.common.crypt;

import static jp.co.ha.common.aws.AwsSystemsManagerComponent.KEY_CRYPT_SHIFT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;

/**
 * シーザー暗号の文字シフトと適用対象を検証する。
 *
 * @version 1.0.0
 */
public class CaesarCrypterTest {

    /**
     * 英字の末尾で折り返し、復号で元に戻ることを確認する。
     *
     * @throws BaseException
     *     テスト用のシフト設定の取得に失敗した場合
     */
    @Test
    public void cryptTest() throws BaseException {
        AwsSystemsManagerComponent settings = mock(AwsSystemsManagerComponent.class);
        when(settings.getValue(KEY_CRYPT_SHIFT)).thenReturn("3");
        Crypter crypter = new CaesarCrypter();
        ReflectionTestUtils.setField(crypter, "ssm", settings);

        String value = "abcdefxyz";
        String encryptValue = crypter.encrypt(value);
        String decryptValue = crypter.decrypt(encryptValue);
        assertEquals("defghiabc", encryptValue);
        assertEquals(value, decryptValue);
    }

    /** 半角英字以外が含まれる入力は暗号化の対象外であることを確認する。 */
    @Test
    void preservesInputContainingNonAlphabeticCharacters() {
        Crypter crypter = new CaesarCrypter();
        assertEquals("abc1", crypter.encrypt("abc1"));
        assertEquals("あいう", crypter.decrypt("あいう"));
    }

}
