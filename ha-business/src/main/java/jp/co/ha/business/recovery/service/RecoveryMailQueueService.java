package jp.co.ha.business.recovery.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.DashboardUserRecoveryCreateService;
import jp.co.ha.business.db.crud.DashboardUserRecoveryDeleteService;
import jp.co.ha.business.db.crud.DashboardUserRecoverySearchService;
import jp.co.ha.business.db.crud.DashboardUserRecoveryUpdateService;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.recovery.RecoverySettings;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.crypt.AesCrypter;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryMailRequest;

/**
 * 回復メールの申請を受け付け、送信依頼の状態と結果を管理する。<br>
 * 送信申請の制限、依頼の排他取得、送信前のトークン発行と結果の反映を担当する。
 *
 * @version 1.0.0
 */
@Service
public class RecoveryMailQueueService {

    /** 外部に送れなかった依頼の集計を秘密値なしで記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(RecoveryMailQueueService.class);

    /** 発行制限の集計、送信依頼と新規トークンの登録を実行するサービス */
    private final DashboardUserRecoveryCreateService dashboardUserRecoveryCreateService;
    /** 送信依頼と対象ユーザを取得するサービス */
    private final DashboardUserRecoverySearchService dashboardUserRecoverySearchService;
    /** 送信状態の更新と未送信トークンの失効を実行するサービス */
    private final DashboardUserRecoveryUpdateService dashboardUserRecoveryUpdateService;
    /** 不要な送信依頼と期限切れの回復用データを削除するサービス */
    private final DashboardUserRecoveryDeleteService dashboardUserRecoveryDeleteService;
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
     * @param dashboardUserRecoveryCreateService
     *     発行制限の集計、送信依頼と新規トークンの登録を実行するサービス
     * @param dashboardUserRecoverySearchService
     *     送信依頼と対象ユーザを取得するサービス
     * @param dashboardUserRecoveryUpdateService
     *     送信状態の更新と未送信トークンの失効を実行するサービス
     * @param dashboardUserRecoveryDeleteService
     *     不要な送信依頼と期限切れの回復用データを削除するサービス
     */
    RecoveryMailQueueService(AesCrypter crypter, RecoverySettings settings,
            DashboardUserRecoveryCreateService dashboardUserRecoveryCreateService,
            DashboardUserRecoverySearchService dashboardUserRecoverySearchService,
            DashboardUserRecoveryUpdateService dashboardUserRecoveryUpdateService,
            DashboardUserRecoveryDeleteService dashboardUserRecoveryDeleteService) {
        this.dashboardUserRecoveryCreateService = dashboardUserRecoveryCreateService;
        this.dashboardUserRecoverySearchService = dashboardUserRecoverySearchService;
        this.dashboardUserRecoveryUpdateService = dashboardUserRecoveryUpdateService;
        this.dashboardUserRecoveryDeleteService = dashboardUserRecoveryDeleteService;
        this.crypter = crypter;
        this.settings = settings;
    }

    /**
     * 登録有無を調べず、発行制限を通過した申請をキューに保存する。
     *
     * @param address
     *     入力形式が正しい検索用アドレス
     * @param source
     *     サーブレットが取得した接続元
     * @throws IllegalStateException
     *     送信依頼に保存するアドレスを暗号化できない場合
     */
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
            dashboardUserRecoveryCreateService.enqueue(encrypted, settings.mailLifetimeSeconds());
        }
    }

    /**
     * 接続元によるリンク照合を、全タスクで共有する上限に照らして判定する。
     *
     * @param source
     *     サーブレットが取得した接続元
     * @return 照合を続けられる場合はtrue
     */
    @Transactional
    public boolean allowLinkCheck(String source) {
        return withinLimit("LINK_SOURCE", source, settings.linksPerSource());
    }

    /**
     * 排他的に取得した依頼の送信開始状態とトークンを同時に確定する。
     *
     * @return 確定した送信情報。送信すべき依頼がなければ空
     * @throws IllegalStateException
     *     送信開始と同時に回復トークンを登録できない場合
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<Delivery> prepareNext() {
        RecoveryMailRequest request = dashboardUserRecoverySearchService.lockNextRequest();
        if (request == null) {
            return Optional.empty();
        }

        List<DashboardUserRecoveryInfo> dashboardUserRecoveryInfoList = dashboardUserRecoverySearchService.findByAddress(request.encryptedAddress());
        if (dashboardUserRecoveryInfoList.size() != 1) {
            dashboardUserRecoveryDeleteService.deleteRequest(request.requestId());
            return Optional.empty();
        }

        DashboardUserRecoveryInfo dashboardUserRecoveryInfo = dashboardUserRecoveryInfoList.getFirst();
        String address = crypter.decrypt(dashboardUserRecoveryInfo.encryptedAddress());
        if (address == null || address.isBlank()) {
            logger.warn("回復メールの登録宛先を復号できません");
            dashboardUserRecoveryDeleteService.deleteRequest(request.requestId());
            return Optional.empty();
        }
        if (dashboardUserRecoveryUpdateService.markSending(request.requestId()) != 1) {
            return Optional.empty();
        }

        String token = RecoverySecrets.newToken();
        LocalDateTime issuedAt = DateTimeUtil.getSysDate();
        if (dashboardUserRecoveryCreateService.insertToken(dashboardUserRecoveryInfo.seqUserId(), RecoverySecrets.digest(token), dashboardUserRecoveryInfo.version(),
                RecoverySecrets.addressFingerprint(dashboardUserRecoveryInfo.encryptedAddress()), issuedAt) != 1) {
            throw new IllegalStateException("回復トークンを登録できません");
        }
        return Optional.of(new Delivery(
                request.requestId(), dashboardUserRecoveryInfo.seqUserId(), address, token, request.attempts() + 1, issuedAt));
    }

    /**
     * 確実な拒否でだけトークンを取り消し、再試行可能な依頼を戻す。
     *
     * @param delivery
     *     送信した依頼と発行済みトークンの情報
     * @param result
     *     SESへの送信結果
     */
    @Transactional
    public void finish(Delivery delivery, RecoveryDeliveryResult result) {
        if (result == RecoveryDeliveryResult.REJECTED || result == RecoveryDeliveryResult.RETRYABLE_REJECTION) {
            dashboardUserRecoveryUpdateService.revokeUnsentToken(RecoverySecrets.digest(delivery.token()));
            if (result == RecoveryDeliveryResult.RETRYABLE_REJECTION
                    && delivery.attempts() < settings.maxSendAttempts()
                    && dashboardUserRecoveryUpdateService.retry(delivery.requestId(), settings.retryDelaySeconds()) == 1) {
                return;
            }
        }
        dashboardUserRecoveryDeleteService.deleteRequest(delivery.requestId());
    }

    /**
     * 不要になった依頼、制限記録、トークンを少量ずつ削除する。
     *
     * @return 送信開始後に結果が不明なまま期限切れになった依頼数
     */
    public int cleanExpired() {
        int uncertain = dashboardUserRecoveryDeleteService.deleteExpiredSending();
        dashboardUserRecoveryDeleteService.deleteExpiredPending();
        dashboardUserRecoveryDeleteService.deleteExpiredThrottle();
        dashboardUserRecoveryDeleteService.deleteExpiredTokens();
        return uncertain;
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
        dashboardUserRecoveryCreateService.countAttempt(action, key, window, window.plusSeconds(seconds), limit + 1);
        return dashboardUserRecoverySearchService.getAttempts(action, key, window) <= limit;
    }

    /**
     * DBの確定後に外部へ一度だけ送信する内容を渡す。
     *
     * @param requestId
     *     確定済みの回復メール送信依頼ID
     * @param seqUserId
     *     対象ユーザID
     * @param address
     *     照合済みの登録アドレス
     * @param token
     *     DBにダイジェストを登録済みのメールトークン
     * @param attempts
     *     今回を含めた送信試行回数
     * @param issuedAt
     *     メール件名に使うトークンの発行日時
     * @version 1.0.0
     */
    public record Delivery(long requestId, long seqUserId, String address, String token, int attempts,
            LocalDateTime issuedAt) {
        @Override
        public String toString() {
            return "RecoveryMailDelivery[requestId=" + requestId + ", attempts=" + attempts + "]";
        }
    }
}
