package jp.co.ha.business.recovery.impl;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.create.AccountRecoveryCreateService;
import jp.co.ha.business.db.crud.delete.AccountRecoveryDeleteService;
import jp.co.ha.business.db.crud.read.AccountRecoverySearchService;
import jp.co.ha.business.db.crud.update.AccountRecoveryUpdateService;
import jp.co.ha.business.recovery.RecoveryMailQueueService;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.recovery.RecoverySettings;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.custom.RecoveryAccount;
import jp.co.ha.db.entity.custom.RecoveryMailRequest;

/**
 * 送信申請の制限、依頼の排他取得、送信前のトークン発行と結果の反映を担当する。
 *
 * @version 1.0.0
 */
@Service
public class RecoveryMailQueueServiceImpl implements RecoveryMailQueueService {

    /** 外部に送れなかった依頼の集計を秘密値なしで記録するロガー */
    private static final Logger LOG = LoggerFactory.getLogger(RecoveryMailQueueServiceImpl.class);

    /** 発行制限の集計、送信依頼と新規トークンの登録を実行するサービス */
    private final AccountRecoveryCreateService createService;
    /** 送信依頼と対象ユーザを取得するサービス */
    private final AccountRecoverySearchService searchService;
    /** 送信状態の更新と未送信トークンの失効を実行するサービス */
    private final AccountRecoveryUpdateService updateService;
    /** 不要な送信依頼と期限切れの回復用データを削除するサービス */
    private final AccountRecoveryDeleteService deleteService;
    /** 登録アドレスと同じ暗号化方式で検索値を扱う処理 */
    private final AesCrypter crypter;
    /** 受付時と非同期処理時に適用する制限値 */
    private final RecoverySettings settings;

    /**
     * 回復メールの受付に使う暗号処理と制限値を設定する。
     *
     * @param crypter
     *     メールアドレスの暗号化・復号処理
     * @param settings
     *     送信と再試行の制限
     * @param createService
     *     発行制限の集計、送信依頼と新規トークンの登録を実行するサービス
     * @param searchService
     *     送信依頼と対象ユーザを取得するサービス
     * @param updateService
     *     送信状態の更新と未送信トークンの失効を実行するサービス
     * @param deleteService
     *     不要な送信依頼と期限切れの回復用データを削除するサービス
     */
    RecoveryMailQueueServiceImpl(AesCrypter crypter, RecoverySettings settings,
            AccountRecoveryCreateService createService, AccountRecoverySearchService searchService,
            AccountRecoveryUpdateService updateService,
            AccountRecoveryDeleteService deleteService) {
        this.createService = createService;
        this.searchService = searchService;
        this.updateService = updateService;
        this.deleteService = deleteService;
        this.crypter = crypter;
        this.settings = settings;
    }

    @Override
    @Transactional
    public void requestMail(String address, String source) {
        if (!withinLimit("MAIL_SOURCE", source, settings.requestsPerSource())) {
            return;
        }
        String encrypted = crypter.encrypt(address);
        if (encrypted == null || encrypted.isBlank()) {
            throw new IllegalStateException("回復メールの宛先を保存できません");
        }
        if (withinLimit("ADDRESS", encrypted, settings.requestsPerAddress())) {
            createService.enqueue(encrypted, settings.mailLifetimeSeconds());
        }
    }

    @Override
    @Transactional
    public boolean allowLinkCheck(String source) {
        return withinLimit("LINK_SOURCE", source, settings.linksPerSource());
    }

    /**
     * 送信依頼の上限を集計と同じトランザクションで判定する。
     *
     * @param action
     *     集計する操作
     * @param identifier
     *     接続元または暗号化済みアドレス
     * @param limit
     *     同じ時間窓で許可する上限
     * @return 今回の操作を許可する場合はtrue
     */
    private boolean withinLimit(String action, String identifier, int limit) {
        long seconds = settings.windowMinutes() * 60L;
        long now = Instant.now().getEpochSecond();
        LocalDateTime window = LocalDateTime.ofEpochSecond(
                Math.floorDiv(now, seconds) * seconds, 0, ZoneOffset.UTC);
        byte[] key = RecoverySecrets.digest(identifier);
        createService.countAttempt(action, key, window, window.plusSeconds(seconds), limit + 1);
        return searchService.getAttempts(action, key, window) <= limit;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<Delivery> prepareNext() {
        RecoveryMailRequest request = searchService.lockNextRequest();
        if (request == null) {
            return Optional.empty();
        }

        List<RecoveryAccount> accounts = searchService.findByAddress(request.encryptedAddress());
        if (accounts.size() != 1) {
            deleteService.deleteRequest(request.requestId());
            return Optional.empty();
        }

        RecoveryAccount account = accounts.getFirst();
        String address = crypter.decrypt(account.encryptedAddress());
        if (address == null || address.isBlank()) {
            LOG.warn("回復メールの登録宛先を復号できません");
            deleteService.deleteRequest(request.requestId());
            return Optional.empty();
        }
        if (updateService.markSending(request.requestId()) != 1) {
            return Optional.empty();
        }

        String token = RecoverySecrets.newToken();
        LocalDateTime issuedAt = DateTimeUtil.getSysDate();
        if (createService.insertToken(account.userId(), RecoverySecrets.digest(token), account.version(),
                RecoverySecrets.addressFingerprint(account.encryptedAddress()), issuedAt) != 1) {
            throw new IllegalStateException("回復トークンを登録できません");
        }
        return Optional.of(new Delivery(
                request.requestId(), account.userId(), address, token, request.attempts() + 1, issuedAt));
    }

    @Override
    @Transactional
    public void finish(Delivery delivery, RecoveryDeliveryResult result) {
        if (result == RecoveryDeliveryResult.REJECTED || result == RecoveryDeliveryResult.RETRYABLE_REJECTION) {
            updateService.revokeUnsentToken(RecoverySecrets.digest(delivery.token()));
            if (result == RecoveryDeliveryResult.RETRYABLE_REJECTION
                    && delivery.attempts() < settings.maxSendAttempts()
                    && updateService.retry(delivery.requestId(), settings.retryDelaySeconds()) == 1) {
                return;
            }
        }
        deleteService.deleteRequest(delivery.requestId());
    }

    @Override
    public int cleanExpired() {
        int uncertain = deleteService.deleteExpiredSending();
        deleteService.deleteExpiredPending();
        deleteService.deleteExpiredThrottle();
        deleteService.deleteExpiredTokens();
        return uncertain;
    }
}
