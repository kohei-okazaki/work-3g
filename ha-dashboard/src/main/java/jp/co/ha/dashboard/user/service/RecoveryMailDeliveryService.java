package jp.co.ha.dashboard.user.service;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP;

import java.net.URI;
import java.util.Map;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService;
import jp.co.ha.business.recovery.service.RecoveryMailQueueService.Delivery;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.DateTimeUtil;

/**
 * 回復メールの非同期送信と期限切れの回復用データの削除を行う。<br>
 * 受付処理から独立して回復メールを送信し、成否を秘密値なしの集計イベントとして出力する。
 *
 * @version 1.0.0
 */
@Service
public class RecoveryMailDeliveryService {

    /** 宛先やリンクを含めず、回復メールの結果と処理障害を記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(RecoveryMailDeliveryService.class);

    /** 送信開始状態をDBで確定するキュー */
    private final RecoveryMailQueueService recoveryMailQueueService;
    /** 回復用テンプレートを登録アドレスだけに届けるSESクライアント */
    private final AwsSesComponent ses;
    /** 回復リンクの固定起点を供給する既存設定 */
    private final HealthInfoProperties healthInfoProperties;

    /**
     * 回復メールの非同期送信処理を組み立てる。
     *
     * @param recoveryMailQueueService
     *     回復メールの送信依頼を管理するキュー
     * @param ses
     *     回復メールを送信するコンポーネント
     * @param healthInfoProperties
     *     公開ダッシュボードのURL設定
     */
    public RecoveryMailDeliveryService(RecoveryMailQueueService recoveryMailQueueService,
            AwsSesComponent ses, HealthInfoProperties healthInfoProperties) {
        this.recoveryMailQueueService = recoveryMailQueueService;
        this.ses = ses;
        this.healthInfoProperties = healthInfoProperties;
    }

    /**
     * 取得できた依頼を処理する。トークンと送信開始状態を確定してからSESを呼び出す。
     */
    @Scheduled(fixedDelayString = "${dashboard.recovery.poll-delay:1s}")
    public void sendNext() {
        try {
            recoveryMailQueueService.prepareNext().ifPresent(this::send);
        } catch (RuntimeException e) {
            logger.warn("event=account_recovery_mail result=processing_error", e);
        }
    }

    /**
     * 保持期限を過ぎたデータを処理し、中断した送信の件数を集計可能にする。
     */
    @Scheduled(fixedDelayString = "${dashboard.recovery.cleanup-delay:1m}")
    public void cleanExpired() {
        try {
            int uncertain = recoveryMailQueueService.cleanExpired();
            if (uncertain > 0) {
                logger.warn("event=account_recovery_mail result=interrupted count="
                        + uncertain);
            }
        } catch (RuntimeException e) {
            logger.warn("event=account_recovery_mail result=cleanup_error", e);
        }
    }

    /**
     * DBから引き渡されたロック済みの依頼について、外部送信を1回行う。
     *
     * @param delivery
     *     トークンの登録と送信開始状態の確定が済んだ依頼
     */
    private void send(Delivery delivery) {
        String url = recoveryBaseUrl();
        RecoveryDeliveryResult result = RecoveryDeliveryResult.REJECTED;
        if (url == null) {
            logger.warn("event=account_recovery_mail result=invalid_https_url");
        } else {
            String title = "パスワード再設定"
                    + DateTimeUtil.toString(delivery.issuedAt(), YYYYMMDD_NOSEP);
            result = ses.sendDashboardUserRecoveryMail(delivery.address(), title,
                    Map.of("url", url, "seq_user_id", Long.toString(delivery.seqUserId()),
                            "token", delivery.token()));
        }
        logger.info("event=account_recovery_mail result=" + result.name());
        recoveryMailQueueService.finish(delivery, result);
    }

    /**
     * 受信リンクの起点を固定し、トークンを平文HTTPに載せるリンクを生成しないようにする。
     *
     * @return 末尾にスラッシュを持つ設定済みのHTTPS URL。不正な設定の場合はnull
     */
    private String recoveryBaseUrl() {
        String configured = healthInfoProperties.healthInfoDashboardUrl();
        if (configured == null || configured.isBlank()) {
            return null;
        }
        try {
            URI url = URI.create(configured);
            if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost() == null
                    || url.getUserInfo() != null || url.getRawQuery() != null
                    || url.getRawFragment() != null) {
                return null;
            }
            String base = url.toASCIIString();
            return base.endsWith("/") ? base : base + "/";
        } catch (@SuppressWarnings("unused") IllegalArgumentException e) {
            return null;
        }
    }
}
