package jp.co.ha.business.user.dto;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Optional;

import jp.co.ha.business.recovery.RecoverySecrets;

/**
 * 登録内容と確認コードの照合値を一つのセッション属性として保持する。
 *
 * @version 1.0.0
 */
public final class PendingDashboardUserRegistration {

    /** 本人確認後に登録する内容 */
    private final DashboardUserDto user;
    /** 確認コードのダイジェスト */
    private final byte[] codeDigest;
    /** この時刻以降は照合しない。 */
    private final Instant expires;

    /**
     * 確認コードの平文を保持せず、今回の申請と結び付ける。
     *
     * @param user
     *     確認した登録内容
     * @param code
     *     発行したコード
     * @param expires
     *     有効期限
     */
    public PendingDashboardUserRegistration(DashboardUserDto user, String code, Instant expires) {
        // 確認後に呼び出し元のDTOが変更されても、送信先や登録内容が差し替わらないようにする。
        this.user = new DashboardUserDto();
        this.user.setMailAddress(user.getMailAddress());
        this.user.setPassword(user.getPassword());
        this.user.setGenderType(user.getGenderType());
        this.user.setBirthDate(user.getBirthDate());
        this.user.setGoalWeight(user.getGoalWeight());
        this.user.setRemarks(user.getRemarks());
        this.codeDigest = RecoverySecrets.digest(code);
        this.expires = expires;
    }

    /**
     * 期限内に正しいコードが提示された場合だけ確認済みの登録内容を返す。
     *
     * @param code
     *     確定時の入力
     * @return 登録内容。無効な場合は空
     */
    public Optional<DashboardUserDto> verify(String code) {
        return code != null && code.length() == 8 && Instant.now().isBefore(expires)
                && MessageDigest.isEqual(codeDigest, RecoverySecrets.digest(code))
                        ? Optional.of(user) : Optional.empty();
    }
}
