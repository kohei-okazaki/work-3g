package jp.co.ha.business.user.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.user.dto.PendingDashboardUserRegistration;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;

/**
 * メールによる登録先の確認と重複登録の防止を担当する。<br>
 * 申請先だけにコードを配送し、本人確認後に同じ宛先の登録を直列化する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRegistrationService {

    /** 宛先やコードを含めない配信・確認結果 */
    private static final Logger logger = LoggerFactory.getLogger(DashboardUserRegistrationService.class);
    /** 登録確認コードの乱数源 */
    private static final SecureRandom secureRandom = new SecureRandom();
    /** 申請元と宛先の発行制限 */
    private final DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService;
    /** 本人限定のメール配送 */
    private final AwsSesComponent ses;
    /** 登録先ごとの排他制御 */
    private final UserRecoveryThrottleMapper throttle;
    /** 一般利用者と関連設定の登録 */
    private final DashboardUserService dashboardUserService;

    /**
     * メール本人確認と登録に必要な処理を受け取る。
     *
     * @param dashboardAuthenticationAttemptService
     *     メール発行制限
     * @param ses
     *     メール配送
     * @param throttle
     *     登録の排他用行を確保するマッパー
     * @param dashboardUserService
     *     利用者の照会と登録
     */
    DashboardUserRegistrationService(
            DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService,
            AwsSesComponent ses, UserRecoveryThrottleMapper throttle,
            DashboardUserService dashboardUserService) {
        this.dashboardAuthenticationAttemptService = dashboardAuthenticationAttemptService;
        this.ses = ses;
        this.throttle = throttle;
        this.dashboardUserService = dashboardUserService;
    }

    /**
     * 登録状態の照会前に確認コードを送る。
     *
     * @param user
     *     登録内容
     * @param password
     *     送信制限を通過した後にハッシュ化する入力
     * @param source
     *     接続元
     * @return 送信を受理した申請。制限・送信失敗時は空
     */
    public Optional<PendingDashboardUserRegistration> issue(DashboardUserDto user, String password, String source) {
        String address = user.getMailAddress();
        if (!dashboardAuthenticationAttemptService.allowRegistration(address, source)) {
            return Optional.empty();
        }
        user.setPassword(dashboardUserService.prepareRegistrationPassword(password));
        String code = String.format(Locale.ROOT, "%08d", secureRandom.nextInt(100_000_000));
        var pending = new PendingDashboardUserRegistration(user, code, Instant.now().plusSeconds(600));
        if (ses.sendRegistrationCode(address, code) != RecoveryDeliveryResult.ACCEPTED) {
            logger.warn("event=registration result=delivery_failed");
            return Optional.empty();
        }
        return Optional.of(pending);
    }

    /**
     * 対象セッションから取り出して消費した申請を照合する。
     *
     * @param pending
     *     今回の申請
     * @param code
     *     確定画面からの入力
     * @return 登録先の確認ができた場合はtrue。既存の登録は変更しない
     * @throws BaseException
     *     登録に失敗した場合
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = BaseException.class)
    public boolean complete(PendingDashboardUserRegistration pending, String code) throws BaseException {
        var verified = pending.verify(code);
        if (verified.isEmpty()) {
            logger.warn("event=registration result=invalid_code");
            return false;
        }
        DashboardUserDto user = verified.get();
        String address = user.getMailAddress();
        // 集計枠をまたいだ並行確定も同じ行で待ち合わせる。不要な行は既存の期限切れ清掃に任せる。
        throttle.countAttempt("REGISTER_LOCK", RecoverySecrets.digest(address),
                LocalDateTime.ofEpochSecond(0, 0, ZoneOffset.UTC), throttle.currentUtcTime().plusMinutes(10), 1);
        if (!dashboardUserService.existsByMailAddress(address)) {
            dashboardUserService.register(user);
        }
        return true;
    }
}
