package jp.co.ha.business.recovery.service.impl;

import java.util.Objects;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.AccountRecoverySearchService;
import jp.co.ha.business.db.crud.AccountRecoveryUpdateService;
import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;
import jp.co.ha.business.recovery.service.AccountRecoveryService;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.validator.PasswordPolicy;
import jp.co.ha.db.dto.RecoveryAccount;
import jp.co.ha.db.dto.RecoveryToken;

/**
 * メールの本人確認を更新まで維持し、パスワード更新と回復トークン消費を一体で確定する。
 *
 * @version 1.0.0
 */
@Service
public class AccountRecoveryServiceImpl implements AccountRecoveryService {

    /** 回復対象とトークンの状態を読み取り、確定時に行をロックするサービス */
    private final AccountRecoverySearchService accountRecoverySearchService;
    /** パスワード更新とトークン消費を実行するサービス */
    private final AccountRecoveryUpdateService accountRecoveryUpdateService;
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
     * @param accountRecoverySearchService
     *     回復対象とトークンの状態を読み取り、確定時に行をロックするサービス
     * @param accountRecoveryUpdateService
     *     パスワード更新とトークン消費を実行するサービス
     */
    public AccountRecoveryServiceImpl(PasswordEncoder passwordEncoder, AesCrypter crypter,
            AccountRecoverySearchService accountRecoverySearchService,
            AccountRecoveryUpdateService accountRecoveryUpdateService) {
        this.accountRecoverySearchService = accountRecoverySearchService;
        this.accountRecoveryUpdateService = accountRecoveryUpdateService;
        this.passwordEncoder = passwordEncoder;
        this.crypter = crypter;
    }

    @Override
    @Transactional(readOnly = true)
    public RecoveryGrant openLink(long seqUserId, String tokenValue) {
        if (!RecoverySecrets.isToken(tokenValue)) {
            throw new RecoveryDeniedException();
        }
        RecoveryToken token = accountRecoverySearchService.findValidTokenByDigest(seqUserId,
                RecoverySecrets.digest(tokenValue));
        RecoveryAccount account = accountRecoverySearchService.findActiveAccount(seqUserId);
        checkBinding(account, token);
        return new RecoveryGrant(seqUserId, token.tokenId(), token.issuedVersion(), token.expiresAt());
    }

    @Override
    @Transactional(readOnly = true)
    public void checkGrant(RecoveryGrant grant) {
        requireActiveAccount(grant);
    }

    @Override
    @Transactional(readOnly = true)
    public ConfirmedPassword preparePassword(RecoveryGrant grant, String password) {
        RecoveryAccount account = requireActiveAccount(grant);
        String address = crypter.decrypt(account.encryptedAddress());
        if (address == null || address.isBlank()) {
            throw new IllegalStateException("登録アドレスを復号できません");
        }
        if (!PasswordPolicy.accepts(password)) {
            throw new RecoveryDeniedException();
        }
        return new ConfirmedPassword(address, passwordEncoder.encode(password));
    }

    @Override
    @Transactional
    public void resetPassword(RecoveryGrant grant, String passwordHash) {
        if (!PasswordConfig.isCurrentHash(passwordHash)) {
            throw new RecoveryDeniedException();
        }
        RecoveryAccount account = accountRecoverySearchService.lockActiveAccount(grant.userId());
        RecoveryToken token = accountRecoverySearchService.lockToken(grant.tokenId());
        checkGrantBinding(grant, account, token);
        if (accountRecoveryUpdateService.resetPassword(grant.userId(), grant.version(), passwordHash) != 1
                || accountRecoveryUpdateService.consumeToken(grant.tokenId(), grant.userId()) != 1) {
            throw new RecoveryDeniedException();
        }
    }

    /**
     * セッション状態に対応する有効なユーザを現在のDB状態から返す。
     *
     * @param grant
     *     メールリンクの確認時に作成した回復権限
     * @return 現在も回復対象になっているアカウント
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    private RecoveryAccount requireActiveAccount(RecoveryGrant grant) {
        RecoveryAccount account = accountRecoverySearchService.findActiveAccount(grant.userId());
        RecoveryToken token = accountRecoverySearchService.findValidToken(grant.tokenId());
        checkGrantBinding(grant, account, token);
        return account;
    }

    /**
     * セッションのバージョンと対象が現在のトークンに対応するか検証する。
     *
     * @param grant
     *     セッション側の回復権限
     * @param account
     *     現在の対象アカウント
     * @param token
     *     対象のトークン
     * @throws RecoveryDeniedException
     *     ひも付けが一致しない場合
     */
    private void checkGrantBinding(RecoveryGrant grant, RecoveryAccount account, RecoveryToken token) {
        checkBinding(account, token);
        if (grant.version() != token.issuedVersion() || grant.userId() != token.userId()
                || !Objects.equals(grant.expiresAt(), token.expiresAt())) {
            throw new RecoveryDeniedException();
        }
    }

    /**
     * 発行時の対象・世代・メールアドレスが現在も有効であることを検証する。
     *
     * @param account
     *     現在の対象アカウント
     * @param token
     *     対象のトークン
     * @throws RecoveryDeniedException
     *     対象の削除や回復後の再利用などにより照合できない場合
     */
    private void checkBinding(RecoveryAccount account, RecoveryToken token) {
        if (account == null || token == null || account.userId() != token.userId()
                || account.version() != token.issuedVersion()
                || !RecoverySecrets.addressFingerprint(account.encryptedAddress())
                        .equals(token.addressFingerprint())) {
            throw new RecoveryDeniedException();
        }
    }
}
