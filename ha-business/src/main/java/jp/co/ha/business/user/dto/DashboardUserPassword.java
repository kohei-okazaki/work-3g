package jp.co.ha.business.user.dto;

import java.util.Objects;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;

import jp.co.ha.common.log.annotation.Mask;
import jp.co.ha.common.validator.PasswordPolicy;

/**
 * 登録・設定確認時に検証した保存値と、本人確認時の一般利用者を結び付ける。
 *
 * @version 1.0.0
 */
public final class DashboardUserPassword {

    /** 登録時は未採番、変更時は認証本人のID */
    private final Long seqUserId;
    /** 確認後にパスワードが変わっていないか判定するための旧保存値 */
    @Mask
    private final String previous;
    /** 検証済みの保存値 */
    @Mask
    private final String encoded;

    /**
     * 確認画面に進めるパスワードだけを保持する。
     *
     * @param seqUserId
     *     本人確認対象
     * @param previous
     *     本人確認に使用した保存値
     * @param encoded
     *     新しい保存値
     */
    private DashboardUserPassword(Long seqUserId, String previous, String encoded) {
        this.seqUserId = seqUserId;
        this.previous = previous;
        this.encoded = encoded;
    }

    /**
     * 新規登録用の保存値を作成する。
     *
     * @param password
     *     設定する入力値
     * @param encoder
     *     共通エンコーダー
     * @return 新規登録用の確認結果
     * @throws IllegalArgumentException
     *     新規設定の条件を満たさない場合
     */
    public static DashboardUserPassword registration(String password, PasswordEncoder encoder) {
        if (!PasswordPolicy.accepts(password)) {
            throw new IllegalArgumentException("パスワードの条件を満たしていません");
        }
        return new DashboardUserPassword(null, null, encoder.encode(password));
    }

    /**
     * 本人確認に成功した場合だけ変更用の保存値を作成する。
     *
     * @param seqUserId
     *     本人のID
     * @param stored
     *     DBの保存値
     * @param current
     *     本人確認用の入力値
     * @param password
     *     新しい入力値
     * @param encoder
     *     共通エンコーダー
     * @return 確認結果。本人確認または入力検証に失敗した場合は空
     */
    public static Optional<DashboardUserPassword> change(Long seqUserId, String stored, String current,
            String password, PasswordEncoder encoder) {
        if (seqUserId == null || !PasswordPolicy.accepts(password)
                || !PasswordPolicy.canVerify(current) || !encoder.matches(current, stored)) {
            return Optional.empty();
        }
        return Optional.of(new DashboardUserPassword(seqUserId, stored, encoder.encode(password)));
    }

    /**
     * 確認時と同じ対象と保存値であることを確かめる。
     *
     * @param targetSeqUserId
     *     更新対象のID。登録時はnull
     * @param stored
     *     確定時の保存値。登録時はnull
     * @return 更新用の保存値
     * @throws IllegalStateException
     *     確認後に認証情報が変わった場合
     */
    public String forDashboardUser(Long targetSeqUserId, String stored) {
        if (!Objects.equals(seqUserId, targetSeqUserId) || !Objects.equals(previous, stored)) {
            throw new IllegalStateException("アカウントの確認をやり直してください");
        }
        return encoded;
    }
}
