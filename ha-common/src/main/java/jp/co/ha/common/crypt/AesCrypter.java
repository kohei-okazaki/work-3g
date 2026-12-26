package jp.co.ha.common.crypt;

import static jp.co.ha.common.aws.AwsSystemsManagerComponent.KEY_CRYPT_KEY;
import static jp.co.ha.common.aws.AwsSystemsManagerComponent.KEY_CRYPT_MODE;

import java.io.UnsupportedEncodingException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.Algorithm;
import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.StringUtil;

/**
 * AES可逆暗号化クラス
 *
 * @version 1.0.0
 */
@Component("aesCrypter")
public class AesCrypter implements Crypter {

    /** 暗号化または復号に失敗した原因を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(AesCrypter.class);
    /** AESの秘密鍵をAWS Systems Managerから取得する連携処理。 */
    private final AwsSystemsManagerComponent ssm;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param ssm
     *     AESの秘密鍵をAWS Systems Managerから取得する連携処理。
     */
    public AesCrypter(AwsSystemsManagerComponent ssm) {
        this.ssm = ssm;
    }

    @Override
    public String encrypt(String str) {

        if (StringUtil.isEmpty(str)) {
            return str;
        }

        try {
            byte[] input = str.getBytes(Charset.UTF_8.getValue());
            byte[] encrypted = getCipher(Cipher.ENCRYPT_MODE).doFinal(input);
            return Base64.getEncoder().encodeToString(encrypted);

        } catch (Exception e) {
            logger.error("暗号化処理が失敗しました", e);
            return null;
        }
    }

    @Override
    public String decrypt(String str) {

        if (StringUtil.isEmpty(str)) {
            return str;
        }

        try {

            byte[] input = Base64.getDecoder().decode(str);
            byte[] decrypted = getCipher(Cipher.DECRYPT_MODE).doFinal(input);
            return new String(decrypted, Charset.UTF_8.getValue());

        } catch (Exception e) {
            logger.error("復号処理が失敗しました", e);
            return null;
        }
    }

    /**
     * {@linkplain Cipher}を返す
     *
     * @param mode
     *     モード
     * @return 指定された暗号化・復号モードで初期化した暗号処理オブジェクト
     * @throws NoSuchAlgorithmException
     *     Algorithmが不正な場合
     * @throws NoSuchPaddingException
     *     Paddingが不正な場合
     * @throws InvalidKeyException
     *     KEY情報が不正な場合
     * @throws BaseException
     *     SSMからのキー取得に失敗した場合
     */
    private Cipher getCipher(int mode) throws NoSuchAlgorithmException,
            NoSuchPaddingException, InvalidKeyException, BaseException {

        SecretKeySpec sks = new SecretKeySpec(getKey(), Algorithm.AES.getValue());
        Cipher c = Cipher.getInstance(ssm.getValue(KEY_CRYPT_MODE));
        c.init(mode, sks);

        return c;
    }

    /**
     * 秘密鍵を返す
     *
     * @return 秘密鍵
     * @throws BaseException
     *     SSMからのキー取得に失敗した場合
     */
    private byte[] getKey() throws BaseException {
        try {
            return ssm.getValue(KEY_CRYPT_KEY).getBytes(Charset.UTF_8.getValue());
        } catch (@SuppressWarnings("unused") UnsupportedEncodingException e) {
            // 文字コードはUTF-8なので発生しない想定
            return null;
        }
    }

}
