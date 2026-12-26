package jp.co.ha.business.recovery;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * 回復用の秘密値を発行し、永続化用の識別値を生成する。
 *
 * @version 1.0.0
 */
public final class RecoverySecrets {

    /** 回復フローの秘密値を作成する暗号学的乱数源 */
    private static final SecureRandom secureRandom = new SecureRandom();
    /** 32バイトの秘密値をパディングなしのURLセーフBase64にした長さと文字種 */
    private static final Pattern TOKEN_FORMAT = Pattern.compile("[A-Za-z0-9_-]{43}");

    /**
     * 秘密値を扱う静的メソッドのみを公開する。
     */
    private RecoverySecrets() {
    }

    /**
     * URLやフォームに含められる32バイトの乱数値を発行する。
     *
     * @return パディングなしのURLセーフBase64で符号化した秘密値
     */
    public static String newToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * DB照合に渡す前に発行した値と同じ文字種・長さか確認する。
     *
     * @param value
     *     メールリンクまたはフォームが提示した値
     * @return 照合可能な形式の場合はtrue
     */
    public static boolean isToken(String value) {
        return value != null && TOKEN_FORMAT.matcher(value).matches();
    }

    /**
     * 入力値の平文を保存せず比較できるSHA-256ダイジェストを生成する。
     *
     * @param value
     *     ハッシュ化の対象値
     * @return 32バイトのダイジェスト
     * @throws IllegalStateException
     *     実行環境からSHA-256を取得できない場合
     */
    public static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("回復情報のダイジェストを作成できません", e);
        }
    }

    /**
     * 登録アドレスの変更を検出するため、暗号化済みの値から識別値を求める。
     *
     * @param encryptedAddress
     *     DB上の登録アドレスの暗号文
     * @return 16進表記のダイジェスト
     */
    public static String addressFingerprint(String encryptedAddress) {
        return HexFormat.of().formatHex(digest(encryptedAddress));
    }
}
