package jp.co.ha.business.recovery.service;

import java.util.Objects;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.db.crud.DashboardUserRecoveryUpdateService;
import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.validator.PasswordPolicy;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryToken;

/**
 * メールの本人確認を更新まで維持し、パスワード更新と回復トークン消費を一体で確定する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoveryService {

    /** 回復対象とトークンの状態を読み取り、確定時に行をロックするサービス */
    private final DashboardUserRecoverySearchService dashboardUserRecoverySearchService;
    /** パスワード更新とトークン消費を実行するサービス */
    private final DashboardUserRecoveryUpdateService dashboardUserRecoveryUpdateService;
    /** 新規登録と同じ方式で保存用ハッシュを生成する処理 */
    private final PasswordEncoder passwordEncoder;
    /** 登録アドレスを既存の保存形式から復号する処理 */
    private final AesCrypter crypter;

    /**
     * 登録アドレスの復号、パスワードの保存と回復権限の検証に使う処理を受け取る。
     *
     * @param passwordEncoder
     *     ログインと共通のパスワードハッシュ処理
     * @param crypter
     *     登録アドレスの復号処理
     * @param dashboardUserRecoverySearchService
     *     回復対象とトークンの状態を読み取り、確定時に行をロックするサービス
     * @param dashboardUserRecoveryUpdateService
     *     パスワード更新とトークン消費を実行するサービス
     */
    public DashboardUserRecoveryService(PasswordEncoder passwordEncoder, AesCrypter crypter,
            DashboardUserRecoverySearchService dashboardUserRecoverySearchService,
            DashboardUserRecoveryUpdateService dashboardUserRecoveryUpdateService) {
        this.dashboardUserRecoverySearchService = dashboardUserRecoverySearchService;
        this.dashboardUserRecoveryUpdateService = dashboardUserRecoveryUpdateService;
        this.passwordEncoder = passwordEncoder;
        this.crypter = crypter;
    }

    /**
     * 登録アドレスとバージョンが一致する有効なメールリンクを回復権限に交換する。
     *
     * @param seqUserId
     *     リンクが指定する対象ユーザID
     * @param tokenValue
     *     メールリンクから受け取ったトークン
     * @return セッションに格納できる回復権限
     * @throws RecoveryDeniedException
     *     対象またはトークンの照合に失敗した場合
     */
    @Transactional(readOnly = true)
    public RecoveryGrant openLink(long seqUserId, String tokenValue) {
        if (!RecoverySecrets.isToken(tokenValue)) {
            throw new RecoveryDeniedException();
        }
        RecoveryToken token = dashboardUserRecoverySearchService.findValidTokenByDigest(seqUserId,
                RecoverySecrets.digest(tokenValue));
        DashboardUserRecoveryInfo dashboardUserRecoveryInfo = dashboardUserRecoverySearchService.findActiveDashboardUser(seqUserId);
        checkBinding(dashboardUserRecoveryInfo, token);
        return new RecoveryGrant(seqUserId, token.tokenId(), token.issuedVersion(), token.expiresAt());
    }

    /**
     * 入力や確認画面の表示前に現在の対象情報を照合する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    @Transactional(readOnly = true)
    public void checkGrant(RecoveryGrant grant) {
        requireActiveDashboardUser(grant);
    }

    /**
     * 確認済みの新しいパスワードを登録時と同じ方式でハッシュ化する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @param password
     *     入力検証を通過した新しいパスワード
     * @return 確認画面の表示情報とサーバだけに保持する保存用ハッシュ
     * @throws IllegalStateException
     *     DBから取得した登録アドレスを復号できない場合
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    @Transactional(readOnly = true)
    public ConfirmedPassword preparePassword(RecoveryGrant grant, String password) {
        DashboardUserRecoveryInfo dashboardUserRecoveryInfo = requireActiveDashboardUser(grant);
        String address = crypter.decrypt(dashboardUserRecoveryInfo.encryptedAddress());
        if (address == null || address.isBlank()) {
            throw new IllegalStateException("登録アドレスを復号できません");
        }
        if (!PasswordPolicy.accepts(password)) {
            throw new RecoveryDeniedException();
        }
        return new ConfirmedPassword(address, passwordEncoder.encode(password));
    }

    /**
     * ユーザ行とトークン行をロックし、双方に変更を反映できた場合だけ確定する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @param passwordHash
     *     確認時にサーバ側で生成した保存用ハッシュ
     * @throws RecoveryDeniedException
     *     保存形式または回復状態が無効、あるいは競合によって更新対象が確定しない場合
     */
    @Transactional
    public void resetPassword(RecoveryGrant grant, String passwordHash) {
        if (!PasswordConfig.isCurrentHash(passwordHash)) {
            throw new RecoveryDeniedException();
        }
        DashboardUserRecoveryInfo dashboardUserRecoveryInfo = dashboardUserRecoverySearchService.lockActiveDashboardUser(grant.seqUserId());
        RecoveryToken token = dashboardUserRecoverySearchService.lockToken(grant.tokenId());
        checkGrantBinding(grant, dashboardUserRecoveryInfo, token);
        if (dashboardUserRecoveryUpdateService.resetPassword(grant.seqUserId(), grant.version(), passwordHash) != 1
                || dashboardUserRecoveryUpdateService.consumeToken(grant.tokenId(), grant.seqUserId()) != 1) {
            throw new RecoveryDeniedException();
        }
    }

    /**
     * セッション状態に対応する有効なユーザを現在のDB状態から返す。
     *
     * @param grant
     *     メールリンクの確認時に作成した回復権限
     * @return 現在も回復対象になっている一般利用者
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    private DashboardUserRecoveryInfo requireActiveDashboardUser(RecoveryGrant grant) {
        DashboardUserRecoveryInfo dashboardUserRecoveryInfo = dashboardUserRecoverySearchService.findActiveDashboardUser(grant.seqUserId());
        RecoveryToken token = dashboardUserRecoverySearchService.findValidToken(grant.tokenId());
        checkGrantBinding(grant, dashboardUserRecoveryInfo, token);
        return dashboardUserRecoveryInfo;
    }

    /**
     * セッションのバージョンと対象が現在のトークンに対応するか検証する。
     *
     * @param grant
     *     セッション側の回復権限
     * @param dashboardUserRecoveryInfo
     *     現在の対象一般利用者
     * @param token
     *     対象のトークン
     * @throws RecoveryDeniedException
     *     ひも付けが一致しない場合
     */
    private void checkGrantBinding(RecoveryGrant grant, DashboardUserRecoveryInfo dashboardUserRecoveryInfo, RecoveryToken token) {
        checkBinding(dashboardUserRecoveryInfo, token);
        if (grant.version() != token.issuedVersion() || grant.seqUserId() != token.seqUserId()
                || !Objects.equals(grant.expiresAt(), token.expiresAt())) {
            throw new RecoveryDeniedException();
        }
    }

    /**
     * 発行時の対象・世代・メールアドレスが現在も有効であることを検証する。
     *
     * @param dashboardUserRecoveryInfo
     *     現在の対象一般利用者
     * @param token
     *     対象のトークン
     * @throws RecoveryDeniedException
     *     対象の削除や回復後の再利用などにより照合できない場合
     */
    private void checkBinding(DashboardUserRecoveryInfo dashboardUserRecoveryInfo, RecoveryToken token) {
        if (dashboardUserRecoveryInfo == null || token == null || dashboardUserRecoveryInfo.seqUserId() != token.seqUserId()
                || dashboardUserRecoveryInfo.version() != token.issuedVersion()
                || !RecoverySecrets.addressFingerprint(dashboardUserRecoveryInfo.encryptedAddress())
                        .equals(token.addressFingerprint())) {
            throw new RecoveryDeniedException();
        }
    }
}
