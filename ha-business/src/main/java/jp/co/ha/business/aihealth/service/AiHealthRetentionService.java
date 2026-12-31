package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisDayMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUserDayMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 退会と保持期限で本文を消去し、確定済みの明細から参照順に整理する。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthRetentionService {

    /** 1回の検索・本文消去の上限 */
    private static final int PAGE_SIZE = 100;
    /** 本人の有効性と退会の排他 */
    private final DashboardUserInfoMapper users;
    /** 同意世代 */
    private final AiHealthAnalysisConsentMapper consents;
    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses;
    /** 試行ごとの利用明細 */
    private final AiHealthAnalysisUsageMapper usage;
    /** 本人の日次枠 */
    private final AiHealthAnalysisUserDayMapper userDays;
    /** 全体の日次枠 */
    private final AiHealthAnalysisDayMapper days;
    /** 匿名の月次集計 */
    private final AiHealthAnalysisMonthMapper months;
    /** 定期実行の進捗 */
    private final AiHealthAnalysisJobMapper jobs;
    /** 中断時の状態と料金の復旧 */
    private final AiHealthRecoveryService recoveryService;
    /** 分析と台帳の保持設定 */
    private final AiHealthRetention settings;
    /** 日本時間の判定時計 */
    private final Clock clock;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param users
     *     本人の有効性と退会の排他
     * @param consents
     *     同意世代
     * @param analyses
     *     分析本体
     * @param usage
     *     試行ごとの利用明細
     * @param userDays
     *     本人の日次枠
     * @param days
     *     全体の日次枠
     * @param months
     *     匿名の月次集計
     * @param jobs
     *     定期実行の進捗
     * @param recoveryService
     *     中断時の状態と料金の復旧
     * @param settings
     *     分析と台帳の保持設定
     * @param clock
     *     日本時間の判定時計
     */
    AiHealthRetentionService(DashboardUserInfoMapper users, AiHealthAnalysisConsentMapper consents,
            AiHealthAnalysisMapper analyses, AiHealthAnalysisUsageMapper usage,
            AiHealthAnalysisUserDayMapper userDays, AiHealthAnalysisDayMapper days,
            AiHealthAnalysisMonthMapper months, AiHealthAnalysisJobMapper jobs,
            AiHealthRecoveryService recoveryService, AiHealthRetention settings, Clock clock) {
        this.users = users;
        this.consents = consents;
        this.analyses = analyses;
        this.usage = usage;
        this.userDays = userDays;
        this.days = days;
        this.months = months;
        this.jobs = jobs;
        this.recoveryService = recoveryService;
        this.settings = settings;
        this.clock = clock;
    }

    /**
     * 本人の論理削除と同じ取引で同意・本文・入力識別値を失効させる。
     *
     * @param seqUserId
     *     本人のID
     * @throws IllegalStateException
     *     本人の論理削除が確定していない場合
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void withdraw(long seqUserId) {
        if (!Boolean.TRUE.equals(users.lockDeleteFlag(seqUserId))) {
            throw new IllegalStateException("退会状態を確認できません");
        }
        purgeWithdrawn(seqUserId, LocalDateTime.now(clock));
    }

    /**
     * 利用者の物理削除前に期限切れの本文、明細、参照のない親行を順に処理する。
     *
     * @return 退会処理で通信中のため保留した件数
     */
    public int purge() {
        var now = LocalDateTime.now(clock);
        var threshold = now.toLocalDate().minusDays(settings.ledgerDays()).withDayOfMonth(1).minusDays(1);
        while (recoveryService.recoverExpired() == PAGE_SIZE) {
            // 更新済みの試行は次の先頭ページから外れる。
        }
        while (analyses.eraseExpired(now, PAGE_SIZE) == PAGE_SIZE) {
            // 期限切れの本文を先に消し、明細が必要な親行だけを残す。
        }
        long after = 0;
        int pending = 0;
        List<Long> owners;
        do {
            owners = analyses.findPurgeOwners(now, threshold, after, PAGE_SIZE);
            for (long seqUserId : owners) {
                if (Boolean.TRUE.equals(users.lockDeleteFlag(seqUserId))) {
                    pending += purgeWithdrawn(seqUserId, now);
                } else {
                    purgeConfirmed(seqUserId, now, threshold);
                }
                after = seqUserId;
            }
        } while (owners.size() == PAGE_SIZE);
        days.deleteExpired(threshold);
        jobs.deleteExpired(threshold);
        months.deleteExpired(now.toLocalDate().withDayOfMonth(1).minusMonths(settings.monthlyMonths() + 1L));
        return pending;
    }

    /**
     * 送信中は明細と最低限の親を残し、利用者の物理削除を保留する。
     *
     * @param seqUserId
     *     本人のID
     * @param now
     *     判定日時
     * @return 未完了の件数
     * @throws IllegalStateException
     *     同意の世代が更新された場合
     */
    private int purgeWithdrawn(long seqUserId, LocalDateTime now) {
        var consent = consents.lock(seqUserId);
        if (consent != null && consent.consented() && consents.stop(seqUserId, consent.consentGeneration(), now) != 1) {
            throw new IllegalStateException("退会時の同意を失効できません");
        }
        analyses.eraseWithdrawn(seqUserId, now);
        int pending = recoveryService.withdraw(seqUserId, now);
        purgeConfirmed(seqUserId, now, LocalDate.of(9999, 12, 31));
        consents.deleteWithdrawn(seqUserId);
        return pending;
    }

    /**
     * 未精算の明細と予約残のある本人日を保持する。
     *
     * @param seqUserId
     *     本人のID
     * @param now
     *     判定日時
     * @param threshold
     *     明細を削除できる最終日
     */
    private void purgeConfirmed(long seqUserId, LocalDateTime now, LocalDate threshold) {
        usage.deleteExpired(seqUserId, threshold);
        analyses.deleteExpired(seqUserId, now);
        userDays.deleteExpired(seqUserId, threshold);
    }
}
