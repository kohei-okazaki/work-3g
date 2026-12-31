package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.db.dto.AiHealthScheduledCandidate;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;

/**
 * 週月・基準日別に定期分析の実行権を取得し、候補と進捗を短い取引で管理する。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthScheduleService {

    /** 起動時にメモリへ取り込む候補の上限 */
    private static final int MAX_CANDIDATES = 100;
    /** 実行権と処理人数 */
    private final AiHealthAnalysisJobMapper jobs;
    /** 定期分析の同意と記録の検索 */
    private final AiHealthAnalysisConsentMapper consents;
    /** 手動・定期共通の通信枠 */
    private final AiHealthAnalysisSlotMapper slots;
    /** 同意文面、上限と通信設定 */
    private final Environment environment;
    /** 期限判定用の業務時計 */
    private final Clock clock;

    /**
     * 定期実行の制御に必要な依存先を受け取る。
     *
     * @param jobs
     *     実行権
     * @param consents
     *     対象者の検索
     * @param slots
     *     通信枠
     * @param environment
     *     分析設定
     * @param clock
     *     業務時計
     */
    AiHealthScheduleService(AiHealthAnalysisJobMapper jobs, AiHealthAnalysisConsentMapper consents,
            AiHealthAnalysisSlotMapper slots, Environment environment, Clock clock) {
        this.jobs = jobs;
        this.consents = consents;
        this.slots = slots;
        this.environment = environment;
        this.clock = clock;
    }

    /**
     * 初回は主キー、再開時は所有期限と世代を条件に1実行だけを許可する。
     *
     * @param type
     *     分析区分
     * @param baseDate
     *     日本時間の基準日
     * @param runId
     *     今回の実行ID
     * @return 取得した実行権
     * @throws IllegalStateException
     *     他の実行が所有している場合
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AiHealthAnalysisJob acquire(String type, LocalDate baseDate, String runId) {
        var previous = jobs.lock(type, baseDate);
        var now = LocalDateTime.now(clock);
        var until = leaseUntil(now);
        int changed = previous == null ? jobs.insert(type, baseDate, runId, until)
                : jobs.resume(type, baseDate, runId, previous.generation(), now, until);
        if (changed != 1) {
            throw new IllegalStateException("定期分析の実行権を取得できません");
        }
        return jobs.lock(type, baseDate);
    }

    /**
     * 定期設定と記録を同じ時点で照合し、起動上限までの候補順を確定する。
     *
     * @param job
     *     取得済みの実行権
     * @return 期間内に健康記録を持つ候補と全候補数
     * @throws IllegalStateException
     *     取得上限または同意文面が未設定の場合
     */
    @Transactional(readOnly = true)
    public List<AiHealthScheduledCandidate> candidates(AiHealthAnalysisJob job) {
        String version = environment.getRequiredProperty("ai-health.consent-version");
        int limit = environment.getRequiredProperty("ai-health.usage.batch-limit", Integer.class);
        if (version.isBlank() || limit <= 0) {
            throw new IllegalStateException("定期分析の同意文面と処理上限を確認してください");
        }
        var period = AiHealthAnalysisPeriod.ending(job.periodType(), job.baseDate().minusDays(1));
        return consents.findScheduled(version, period.start().atStartOfDay(), job.baseDate().atStartOfDay(),
                job.periodType(), Math.min(limit, MAX_CANDIDATES));
    }

    /**
     * 予約拒否時に通信枠の競合が続いているか調べる。待機前に取引を終了する。
     *
     * @return 安全期限内の通信枠が使用中の場合はtrue
     */
    public boolean slotBusy() {
        var slot = slots.lock(AiHealthSettlementService.SLOT_NO);
        return slot != null && slot.leaseUntil() != null && slot.leaseUntil().isAfter(LocalDateTime.now(clock));
    }

    /**
     * 予約時の確保人数を二重に加算せず、見送りを含む進捗で期限を更新または解放する。
     *
     * @param job
     *     取得済みの実行権
     * @param processed
     *     今回の処理人数
     * @param status
     *     継続中はRUNNING、終了時はCOMPLETED、LIMITまたはFAILED
     * @throws IllegalStateException
     *     実行権を失った場合
     */
    public void save(AiHealthAnalysisJob job, int processed, String status) {
        var current = jobs.lock(job.periodType(), job.baseDate());
        var now = LocalDateTime.now(clock);
        var progress = new AiHealthAnalysisJob(job.periodType(), job.baseDate(), job.runId(), job.generation(),
                "RUNNING".equals(status) ? leaseUntil(now) : null, Math.max(processed, current.processedCount()), status);
        if (jobs.saveProgress(progress, now) != 1) {
            throw new IllegalStateException("定期分析の実行権を失いました");
        }
    }

    /**
     * 1人分の通信上限に集計・競合待ち・確定の余裕を加える。
     *
     * @param now
     *     実行権の更新時刻
     * @return 次回の所有期限
     */
    private LocalDateTime leaseUntil(LocalDateTime now) {
        return now.plusSeconds(environment.getProperty("aws.bedrock.api-call-timeout", Long.class, 35000L)
                / 1000 + 120);
    }
}
