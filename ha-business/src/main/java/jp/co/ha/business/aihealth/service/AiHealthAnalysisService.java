package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult;
import jp.co.ha.business.aihealth.service.AiHealthExecutionService.Decision;
import jp.co.ha.business.aihealth.service.AiHealthExecutionService.ReservationRejected;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.db.dto.AiHealthAnalysisResult;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisJob;

/**
 * 手動と定期の実行を共通化し、DB取引が完了した送信許可だけを一度使用する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(propagation = Propagation.NEVER)
public class AiHealthAnalysisService {

    /** 同意と定期設定の確認 */
    private final AiHealthConsentService consentService;
    /** 対象期間と比較期間の集計 */
    private final AiHealthAggregationService aggregationService;
    /** 送信準備と回答検証 */
    private final AiHealthGenerationService generationService;
    /** 実行状態を更新する取引 */
    private final AiHealthExecutionService executionService;
    /** 中断時の状態と料金の復旧 */
    private final AiHealthRecoveryService recoveryService;
    /** 実行モードと推論先 */
    private final Environment environment;
    /** 日本時間の判定時計 */
    private final Clock clock;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param consentService
     *     同意と定期設定の確認
     * @param aggregationService
     *     対象期間と比較期間の集計
     * @param generationService
     *     送信準備と回答検証
     * @param executionService
     *     実行状態を更新する取引
     * @param recoveryService
     *     中断時の状態と料金の復旧
     * @param environment
     *     実行モードと推論先
     * @param clock
     *     日本時間の判定時計
     */
    AiHealthAnalysisService(AiHealthConsentService consentService, AiHealthAggregationService aggregationService,
            AiHealthGenerationService generationService, AiHealthExecutionService executionService,
            AiHealthRecoveryService recoveryService, Environment environment, Clock clock) {
        this.consentService = consentService;
        this.aggregationService = aggregationService;
        this.generationService = generationService;
        this.executionService = executionService;
        this.recoveryService = recoveryService;
        this.environment = environment;
        this.clock = clock;
    }

    /**
     * 手動受付時の日本時間で分析期間を固定する。
     *
     * @param seqUserId
     *     認証または定期抽出で特定した本人のID
     * @param days
     *     週間は7、月間は30
     * @return 今回の結果または再利用・見送りの判定
     */
    public Outcome manual(long seqUserId, int days) {
        return run(seqUserId, AiHealthAnalysisPeriod.manual(days, clock), null, null);
    }

    /**
     * 本人が確認した対象期間と同意世代を受付時に再照合する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param days
     *     週間は7、月間は30
     * @param end
     *     確認時の対象末日
     * @param generation
     *     確認時の同意世代
     * @return 実行結果または再確認が必要な理由
     */
    public Outcome manual(long seqUserId, int days, LocalDate end, long generation) {
        var period = AiHealthAnalysisPeriod.manual(days, clock);
        return period.end().equals(end) ? run(seqUserId, period, null, generation) : Outcome.skipped("PERIOD_CHANGED");
    }

    /**
     * 定期実行の基準日で分析期間を固定する。
     *
     * @param seqUserId
     *     認証または定期抽出で特定した本人のID
     * @param job
     *     当該実行が確保した週月別の進捗
     * @return 今回の結果または再利用・見送りの判定
     * @throws IllegalArgumentException
     *     未対応の分析区分の場合
     */
    public Outcome scheduled(long seqUserId, AiHealthAnalysisJob job) {
        int days = switch (job.periodType()) {
        case "WEEKLY" -> 7;
        case "MONTHLY" -> 30;
        default -> throw new IllegalArgumentException("定期分析の区分が不正です");
        };
        return run(seqUserId, AiHealthAnalysisPeriod.scheduled(days, job.baseDate(), clock), job, null);
    }

    /**
     * 集計前に本人の利用可否を検査する。未送信の日替わりによる再予約は一度に限る。
     *
     * @param seqUserId
     *     認証または定期抽出で特定した本人のID
     * @param period
     *     受付時に固定した分析期間
     * @param job
     *     所有権を持つ定期実行。手動の場合はnull
     * @param generation
     *     画面で確認した同意世代。画面を介さない場合はnull
     * @return 分析実行の結果
     */
    private Outcome run(long seqUserId, AiHealthAnalysisPeriod period, AiHealthAnalysisJob job, Long generation) {
        var consent = consentService.find(seqUserId);
        if (!consent.active() || job != null && !consent.scheduled()
                || !"true".equalsIgnoreCase(environment.getProperty("aws.bedrock.enabled"))) {
            return Outcome.skipped("DISABLED");
        }
        if (generation != null && consent.consentGeneration() != generation) {
            return Outcome.skipped("CONSENT_CHANGED");
        }
        var data = aggregationService.aggregate(seqUserId, period);
        if (data.isEmpty()) {
            return Outcome.skipped("INSUFFICIENT_DATA");
        }
        var preparation = generationService.prepare(data.get().input());
        if (preparation.error() != null) {
            return Outcome.skipped(preparation.error().name());
        }
        var prompt = preparation.prompt();
        for (int booking = 0; booking < 2; booking++) {
            var now = LocalDateTime.now(clock);
            var analysis = new AiHealthAnalysis(seqUserId, period.days() == 7 ? "WEEKLY" : "MONTHLY",
                    job == null ? "MANUAL" : "SCHEDULED", period.start(), period.end(), data.get().inputDigest(),
                    prompt.modelId(), environment.getRequiredProperty("aws.region"), prompt.version(), prompt.stub(),
                    consent.consentGeneration(), job == null ? null : consent.scheduleGeneration(), now,
                    now.plusSeconds(environment.getProperty("aws.bedrock.api-call-timeout", Long.class, 35000L)
                            / 1000 + 90));
            Decision decision;
            try {
                decision = executionService.accept(analysis, prompt, job);
            } catch (ReservationRejected rejected) {
                // 枠不足等の予約拒否。受付を含む取引がロールバックしてから返す。
                if (rejected.getCause() instanceof AiHealthLimitException limit) {
                    return Outcome.skipped(limit.monthly() ? "MONTHLY_BUDGET" : "DAILY_LIMIT");
                }
                return Outcome.skipped("RESERVATION_REJECTED");
            }
            if (decision.outcome() != null) {
                return decision.outcome();
            }
            var result = send(decision, prompt, job);
            if (!"REBOOK".equals(result.errorCode())) {
                return result;
            }
        }
        return Outcome.skipped("REBOOK");
    }

    /**
     * 許可のコミットを確認してから一度だけ生成する。許可の成否が不明なら再送しない。
     *
     * @param decision
     *     予約した試行
     * @param prompt
     *     送信準備済みの入力
     * @param job
     *     再予約時に処理枠を戻す定期実行。手動の場合はnull
     * @return 実行結果
     */
    private Outcome send(Decision decision, Prepared prompt, AiHealthAnalysisJob job) {
        var attempt = decision.attempt();
        AiHealthGenerationResult generated;
        try {
            var authorization = executionService.authorize(decision, prompt, job);
            var permission = authorization.permission();
            if (permission != Permission.SEND && permission != Permission.STUB) {
                return new Outcome(attempt.analysisId(), "SKIPPED", permission.name(), false, null);
            }
            generated = generationService.generate(authorization);
        } catch (RuntimeException failure) {
            recoveryService.interrupt(attempt, "INTERRUPTED");
            throw failure;
        }
        try {
            return executionService.finish(decision, generated);
        } catch (DataAccessException | TransactionException first) {
            // 同じ試行をロックして確定済みかを再読取する。通信は再実行しない。
            try {
                return executionService.finish(decision, generated);
            } catch (DataAccessException | TransactionException second) {
                if (second != first) {
                    second.addSuppressed(first);
                }
                recoveryService.interrupt(attempt, "FINALIZATION_FAILED");
                throw second;
            }
        }
    }

    /**
     * 実行結果。分析IDは受付前の見送りに限り未採番。
     *
     * @param analysisId
     *     分析ID
     * @param status
     *     実行状態
     * @param errorCode
     *     本文を含まない理由
     * @param reused
     *     成功済み結果を再利用した場合はtrue
     * @param result
     *     有効な成功結果だけを格納
     *
     * @version 1.0.0
     */
    public record Outcome(Long analysisId, String status, String errorCode, boolean reused,
            @Ignore AiHealthAnalysisResult result) {

        @Override
        public String toString() {
            return "Outcome[" + status + "]";
        }

        /**
         * 受付前の見送りを表す。
         *
         * @param reason
         *     見送り理由
         * @return 未採番の実行結果
         */
        static Outcome skipped(String reason) {
            return new Outcome(null, "SKIPPED", reason, false, null);
        }
    }
}
