package jp.co.ha.root.contents.auth;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

/**
 * 管理者のセッションに保持する認証主体。パスワード保存値や権限は保持しない。
 *
 * @param loginId
 *     管理者ログインID
 * @param expiresAt
 *     操作で延長しない絶対期限
 * @param passwordVersion
 *     パスワードの変更検知用に保存値から作ったダイジェスト
 * @version 1.0.0
 */
public record RootSession(Long loginId, Instant expiresAt, String passwordVersion)
        implements Principal, Serializable {

    /** serialVersionUID */
    private static final long serialVersionUID = 1L;

    /**
     * ログインした時点から8時間だけ使える認証主体を作成する。
     *
     * @param rootAuthInfo
     *     認証に成功した管理者ログイン情報
     * @return セッションに保存する主体
     */
    public static RootSession start(AuthInfo rootAuthInfo) {
        return new RootSession(rootAuthInfo.getSeqRootLoginInfoId(),
                Instant.now().plus(8, ChronoUnit.HOURS), version(rootAuthInfo.getPassword()));
    }

    /**
     * ログイン後にパスワードが変更されていないか確認する。
     *
     * @param encodedPassword
     *     DBから再取得した保存値
     * @return 変更されていなければtrue
     */
    public boolean matchesVersion(String encodedPassword) {
        return passwordVersion.equals(version(encodedPassword));
    }

    @Override
    public String getName() {
        return loginId.toString();
    }

    @Override
    public String toString() {
        return "RootSession[****]";
    }

    /**
     * 保存済みのソルト付きハッシュをセッションへ直接持ち込まずに変更を検知する。
     *
     * @param encodedPassword
     *     パスワードの保存値
     * @return 変更検知用の値
     */
    private static String version(String encodedPassword) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(encodedPassword.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
