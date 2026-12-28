package jp.co.ha.business.healthinfo.service;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.validator.PasswordPolicy;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 本人確認と外部キーの更新を直列化し、内部登録では送信前に一時キーを確定する。
 *
 * @version 1.0.0
 */
@Service
public class HealthApiKeyService {

    /** 認証情報専用の乱数生成器 */
    private static final SecureRandom secureRandom = new SecureRandom();
    /** 利用者と認証世代の照会 */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;
    /** キーの保存と失効 */
    private final HealthApiKeyMapper healthApiKeyMapper;
    /** 本人確認用のパスワード照合 */
    private final PasswordEncoder passwordEncoder;

    /**
     * 本人確認と発行に使う依存先を受け取る。
     *
     * @param dashboardUserInfoMapper
     *     利用者の照会
     * @param healthApiKeyMapper
     *     キーの保存と失効
     * @param passwordEncoder
     *     パスワード照合
     */
    HealthApiKeyService(DashboardUserInfoMapper dashboardUserInfoMapper,
            HealthApiKeyMapper healthApiKeyMapper, PasswordEncoder passwordEncoder) {
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.healthApiKeyMapper = healthApiKeyMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 本人確認後、既存の外部キーを置き換える。
     *
     * @param seqUserId
     *     認証本人のID
     * @param version
     *     ログイン時の認証世代
     * @param currentPassword
     *     現在のパスワード
     * @param workoutAllowed
     *     運動操作への明示的な許可
     * @param nutritionAllowed
     *     本人が栄養操作を許可した場合のみtrue
     * @return 発行時だけ表示するキー。本人確認に失敗した場合は空
     * @throws IllegalStateException
     *     発行したキーを保存できなかった場合
     */
    @Transactional
    public Optional<String> issueExternal(long seqUserId, long version, String currentPassword,
            boolean workoutAllowed, boolean nutritionAllowed) {
        if (!verifyOwner(seqUserId, version, currentPassword)) {
            return Optional.empty();
        }
        healthApiKeyMapper.revokeExternal(seqUserId);
        String key = generate();
        if (healthApiKeyMapper.insert(seqUserId, HealthApiKeyDigest.of(key), true, workoutAllowed, nutritionAllowed) != 1) {
            throw new IllegalStateException("APIキーを発行できませんでした");
        }
        return Optional.of(key);
    }

    /**
     * 本人確認後、外部キーを失効させる。
     *
     * @param seqUserId
     *     認証本人のID
     * @param version
     *     ログイン時の認証世代
     * @param currentPassword
     *     現在のパスワード
     * @return 本人確認に成功した場合はtrue
     */
    @Transactional
    public boolean revokeExternal(long seqUserId, long version, String currentPassword) {
        if (!verifyOwner(seqUserId, version, currentPassword)) {
            return false;
        }
        healthApiKeyMapper.revokeExternal(seqUserId);
        return true;
    }

    /**
     * サーバーからの登録一件に使う一時キーを発行する。
     *
     * @param seqUserId
     *     登録対象の利用者ID
     * @return 登録専用の一時キー
     * @throws BusinessException
     *     利用者が存在しない場合
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED,
            rollbackFor = BusinessException.class)
    public String issueRegistration(long seqUserId) throws BusinessException {
        // Batchのチャンクが完了する前に別プロセスの登録APIから照合できるようにする。
        healthApiKeyMapper.deleteExpired();
        String key = generate();
        if (healthApiKeyMapper.insert(seqUserId, HealthApiKeyDigest.of(key), false, false, false) != 1) {
            throw new BusinessException(CommonErrorCode.DB_NO_DATA, "利用者が存在しません");
        }
        return key;
    }

    /**
     * セッション検証後のパスワード回復や削除と競合しないよう本人の行をロックする。
     *
     * @param seqUserId
     *     認証本人のID
     * @param version
     *     ログイン時の認証世代
     * @param currentPassword
     *     現在のパスワード
     * @return 認証世代とパスワードの両方が一致した場合はtrue
     */
    private boolean verifyOwner(long seqUserId, long version, String currentPassword) {
        if (!PasswordPolicy.canVerify(currentPassword)) {
            return false;
        }
        var owner = dashboardUserInfoMapper.lockActiveDashboardUser(seqUserId);
        if (owner == null || owner.version() != version) {
            return false;
        }
        var user = dashboardUserInfoMapper.findActiveById(seqUserId);
        return user != null && passwordEncoder.matches(currentPassword, user.getPassword());
    }

    /**
     * 既存ヘッダーと同じ長さの独立した乱数を生成する。
     *
     * @return 256ビットの乱数を表す16進64桁
     */
    private String generate() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
