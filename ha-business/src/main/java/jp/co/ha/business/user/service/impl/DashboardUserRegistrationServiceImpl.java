package jp.co.ha.business.user.service.impl;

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
import jp.co.ha.business.user.service.DashboardAuthenticationAttemptService;
import jp.co.ha.business.user.service.DashboardUserRegistrationService;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;

/**
 * 申請先だけにコードを配送し、本人確認後に同じ宛先の登録を直列化する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRegistrationServiceImpl implements DashboardUserRegistrationService {

    /** 宛先やコードを含めない配信・確認結果 */
    private static final Logger LOG = LoggerFactory.getLogger(DashboardUserRegistrationServiceImpl.class);
    /** 登録確認コードの乱数源 */
    private static final SecureRandom RANDOM = new SecureRandom();
    /** 申請元と宛先の発行制限 */
    private final DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService;
    /** 本人限定のメール配送 */
    private final AwsSesComponent ses;
    /** 登録先ごとの排他制御 */
    private final UserRecoveryThrottleMapper throttle;
    /** アカウントと関連設定の登録 */
    private final DashboardUserAccountService dashboardUserAccountService;

    /**
     * メール本人確認と登録に必要な処理を受け取る。
     *
     * @param dashboardAuthenticationAttemptService
     *     メール発行制限
     * @param ses
     *     メール配送
     * @param throttle
     *     登録の排他用行を確保するマッパー
     * @param dashboardUserAccountService
     *     利用者の照会と登録
     */
    DashboardUserRegistrationServiceImpl(
            DashboardAuthenticationAttemptService dashboardAuthenticationAttemptService,
            AwsSesComponent ses, UserRecoveryThrottleMapper throttle,
            DashboardUserAccountService dashboardUserAccountService) {
        this.dashboardAuthenticationAttemptService = dashboardAuthenticationAttemptService;
        this.ses = ses;
        this.throttle = throttle;
        this.dashboardUserAccountService = dashboardUserAccountService;
    }

    @Override
    public Optional<PendingDashboardUserRegistration> issue(DashboardUserDto user, String password, String source) {
        String address = user.getMailAddress();
        if (!dashboardAuthenticationAttemptService.allowRegistration(address, source)) {
            return Optional.empty();
        }
        user.setPassword(dashboardUserAccountService.prepareRegistrationPassword(password));
        String code = String.format(Locale.ROOT, "%08d", RANDOM.nextInt(100_000_000));
        var pending = new PendingDashboardUserRegistration(user, code, Instant.now().plusSeconds(600));
        if (ses.sendRegistrationCode(address, code) != RecoveryDeliveryResult.ACCEPTED) {
            LOG.warn("event=registration result=delivery_failed");
            return Optional.empty();
        }
        return Optional.of(pending);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = BaseException.class)
    public boolean complete(PendingDashboardUserRegistration pending, String code) throws BaseException {
        var verified = pending.verify(code);
        if (verified.isEmpty()) {
            LOG.warn("event=registration result=invalid_code");
            return false;
        }
        DashboardUserDto user = verified.get();
        String address = user.getMailAddress();
        // 集計枠をまたいだ並行確定も同じ行で待ち合わせる。不要な行は既存の期限切れ清掃に任せる。
        throttle.countAttempt("REGISTER_LOCK", RecoverySecrets.digest(address),
                LocalDateTime.ofEpochSecond(0, 0, ZoneOffset.UTC), throttle.currentUtcTime().plusMinutes(10), 1);
        if (!dashboardUserAccountService.existsByMailAddress(address)) {
            dashboardUserAccountService.register(user);
        }
        return true;
    }
}
