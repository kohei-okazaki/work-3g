package jp.co.ha.business.user.service.impl;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.business.user.service.DashboardAuthenticationAttemptService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;

/**
 * 認証前に接続元、メールアドレスの順で行を確保し、同じDBを使う並行要求を制限する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardAuthenticationAttemptServiceImpl implements DashboardAuthenticationAttemptService {

    /** 入力情報を含めず、上限を超えた操作だけを記録する。 */
    private static final Logger logger = LoggerFactory.getLogger(DashboardAuthenticationAttemptServiceImpl.class);
    /** UTCの固定集計枠の長さ（分） */
    private static final int MINUTES = 5;
    /** 接続元のログイン試行 */
    private static final String LOGIN_IP = "LOGIN_IP";
    /** 一般利用者のログイン試行 */
    private static final String LOGIN_DASHBOARD_USER = "LOGIN_ACCOUNT";
    /** 全タスクで共有する試行集計 */
    private final UserRecoveryThrottleMapper throttle;
    /** 接続元ごとの登録確認メールの上限 */
    private final int registrationLimit;

    /**
     * 集計用の永続化処理と送信上限を設定する。
     *
     * @param throttle
     *     操作別の試行集計
     * @param registrationLimit
     *     同じ接続元への発行上限
     */
    DashboardAuthenticationAttemptServiceImpl(UserRecoveryThrottleMapper throttle,
            @Value("${dashboard.registration.requests-per-source:20}") int registrationLimit) {
        this.throttle = throttle;
        this.registrationLimit = registrationLimit;
    }

    @Override
    @Transactional
    public Optional<LocalDateTime> reserveLogin(String address, String source) {
        LocalDateTime window = windowStart();
        if (!reserve(LOGIN_IP, source, window, 50)
                || !reserve(LOGIN_DASHBOARD_USER, normalize(address), window, 5)) {
            return Optional.empty();
        }
        return Optional.of(window);
    }

    @Override
    @Transactional
    public void releaseLogin(String address, String source, LocalDateTime window) {
        throttle.releaseAttempt(LOGIN_IP, RecoverySecrets.digest(source), window);
        throttle.releaseAttempt(LOGIN_DASHBOARD_USER, RecoverySecrets.digest(normalize(address)), window);
    }

    @Override
    @Transactional
    public boolean allowRegistration(String address, String source) {
        LocalDateTime window = windowStart();
        return reserve("REGISTER_IP", source, window, registrationLimit)
                && reserve("REGISTER_EMAIL", normalize(address), window, 3);
    }

    /**
     * タスク間の時計の差が制限判定に影響しないようDBの時刻で集計する。
     *
     * @return UTCの集計開始時刻
     */
    private LocalDateTime windowStart() {
        LocalDateTime now = throttle.currentUtcTime();
        return now.truncatedTo(ChronoUnit.MINUTES).minusMinutes(now.getMinute() % MINUTES);
    }

    /**
     * 認証用の検索値は変えず、制限の識別値だけを正規化する。
     *
     * @param address
     *     入力アドレス
     * @return 集計用のアドレス
     */
    private String normalize(String address) {
        return address.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * 加算で確保した行ロックを保ったまま今回分を判定する。
     *
     * @param action
     *     操作と制限の種類
     * @param identifier
     *     集計対象
     * @param window
     *     集計開始時刻
     * @param limit
     *     上限
     * @return 予約できた場合はtrue
     */
    private boolean reserve(String action, String identifier, LocalDateTime window, int limit) {
        byte[] key = RecoverySecrets.digest(identifier);
        throttle.countAttempt(action, key, window, window.plusMinutes(MINUTES), limit + 1);
        if (throttle.getAttempts(action, key, window) <= limit) {
            return true;
        }
        // 超過分を残すと、並行して成功した試行の返却分を打ち消してしまう。
        throttle.releaseAttempt(action, key, window);
        logger.warn("event=authentication result=limited scope=" + action);
        return false;
    }
}
