package jp.co.ha.common.io.encodeanddecode;

import static jp.co.ha.common.exception.CommonErrorCode.ALGORITH_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.UNEXPECTED_ERROR;

import java.io.UnsupportedEncodingException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.type.Algorithm;
import jp.co.ha.common.type.Charset;

/**
 * APIキーや多重送信トークンのために入力とソルトのダイジェストを生成する。
 * パスワードの保存・照合にはSpring SecurityのPasswordEncoderを使用する。
 *
 * @version 1.0.0
 */
public abstract class HashEncoder {

    /**
     * 既存のキー生成規則に従い、入力とソルトを連結してUTF-8でハッシュ化する。
     *
     * @param input
     *     キーまたはトークンの生成元
     * @param salt
     *     ソルト
     * @return ハッシュ化後の文字列
     * @throws BaseException
     *     指定したアルゴリズムが存在しない場合
     */
    public String encode(String input, String salt) throws BaseException {

        try {

            MessageDigest messageDigest = MessageDigest
                    .getInstance(getAlgorithm().getValue());
            String str = input + salt;
            messageDigest.update(str.getBytes(Charset.UTF_8.getValue()));
            byte[] cipherByte = messageDigest.digest();
            StringBuilder sb = new StringBuilder(2 * cipherByte.length);
            for (byte b : cipherByte) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new SystemException(ALGORITH_ERROR, e);
        } catch (UnsupportedEncodingException e) {
            throw new SystemException(UNEXPECTED_ERROR, e);
        }

    }

    /**
     * {@linkplain Algorithm}を返す
     *
     * @return ハッシュ値の計算に採用するアルゴリズム
     */
    protected abstract Algorithm getAlgorithm();

}
