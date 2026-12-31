package jp.co.ha.business.aihealth.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult;
import jp.co.ha.business.aihealth.dto.AiHealthGenerationResult.Error;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService.Outcome;
import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.business.aihealth.service.AiHealthSettlementService.Result;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Authorization;
import jp.co.ha.business.aihealth.service.AiHealthUsageService.Permission;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.common.exception.BaseRuntimeException;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.entity.AiHealthAnalysis;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 本人・同意・試行を順に固定して受付、送信許可、精算と結果の確定をそれぞれ行う。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthExecutionService {

    /** 検証済み回答の8項目だけを既定のキーで保存する */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();
    /** 同意と定期設定の確認 */
    private final AiHealthConsentService consentService;
    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses;
    /** 利用枠の予約と送信許可 */
    private final AiHealthUsageService usageService;
    /** 予約の解放と精算 */
    private final AiHealthSettlementService settlementService;
    /** 保存済みの本人照会 */
    private final AiHealthAnalysisHistoryService historyService;
    /** 日本時間の判定時計 */
    private final Clock clock;
    /** 分析と台帳の保持設定 */
    private final AiHealthRetention settings;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param consentService
     *     同意と定期設定の確認
     * @param analyses
     *     分析本体
     * @param usageService
     *     利用枠の予約と送信許可
     * @param settlementService
     *     予約の解放と精算
     * @param historyService
     *     保存済みの本人照会
     * @param clock
     *     日本時間の判定時計
     * @param settings
     *     分析と台帳の保持設定
     */
    AiHealthExecutionService(AiHealthConsentService consentService, AiHealthAnalysisMapper analyses,
            AiHealthUsageService usageService, AiHealthSettlementService settlementService,
            AiHealthAnalysisHistoryService historyService, Clock clock, AiHealthRetention settings) {
        this.consentService = consentService;
        this.analyses = analyses;
        this.usageService = usageService;
        this.settlementService = settlementService;
        this.historyService = historyService;
        this.clock = clock;
        this.settings = settings;
    }

    /**
     * 同じ本人の受付を直列化し、利用枠を確保できない場合は本体ごと取り消す。
     *
     * @param analysis
     *     入力・モデル・実行条件
     * @param prompt
     *     受付条件を作成した送信要求
     * @param job
     *     定期実行。手動はnull
     * @return 実行する試行または確定済みの判定
     * @throws ReservationRejected
     *     利用枠を確保できなかった場合
     */
    Decision accept(AiHealthAnalysis analysis, Prepared prompt, AiHealthAnalysisJob job) {
        long seqUserId = analysis.getSeqUserId();
        var consent = consentService.lock(seqUserId);
        if (!consent.permits(analysis.getConsentGeneration(), analysis.getScheduleGeneration())) {
            return Decision.stop(Outcome.skipped("CONSENT_CHANGED"));
        }
        var previous = analyses.lockDuplicate(analysis);
        if (previous != null) {
            if ("UNKNOWN".equals(previous.status()) || "PROCESSING".equals(previous.status())) {
                return Decision.stop(new Outcome(previous.analysisId(), previous.status(), previous.errorCode(), false, null));
            }
            if ("SUCCESS".equals(previous.status()) && previous.invalidatedAt() == null
                    && previous.expiresAt().isAfter(analysis.getStartedAt())) {
                return Decision.stop(success(seqUserId, previous.analysisId(), true));
            }
            // 明示的な拒否で未課金と確定した試行に限って、別の起動で再受付できる。
            if ("FAILED".equals(previous.status()) && job != null && !unbilled(previous.errorCode())) {
                return Decision.stop(new Outcome(previous.analysisId(), "FAILED", previous.errorCode(), false, null));
            }
        }
        if (analyses.findProcessing(seqUserId) != null) {
            return Decision.stop(Outcome.skipped("BUSY"));
        }
        AiHealthAttempt attempt;
        if (previous == null) {
            requireOne(analyses.insert(analysis));
            attempt = new AiHealthAttempt(seqUserId, analysis.getAnalysisId(), 1);
        } else {
            requireOne(analyses.retry(analysis, previous.analysisId(), previous.attemptNo()));
            attempt = new AiHealthAttempt(seqUserId, previous.analysisId(), previous.attemptNo() + 1);
        }
        try {
            long slot = usageService.reserve(attempt, prompt.inputBound(), prompt.outputLimit(), job);
            return new Decision(attempt, slot, null);
        } catch (AiHealthLimitException | IllegalStateException rejected) {
            throw new ReservationRejected(rejected);
        }
    }

    /**
     * 集計から受付までの変更を再検査し、送信を見送る場合は同じ取引で予約を解放する。
     *
     * @param decision
     *     受付済みの試行
     * @param prompt
     *     受付条件を作成した送信要求
     * @param job
     *     定期実行の所有権。手動の場合はnull
     * @return コミット後に限り利用できる送信許可
     */
    Authorization authorize(Decision decision, Prepared prompt, AiHealthAnalysisJob job) {
        var attempt = decision.attempt();
        var consent = consentService.lock(attempt.seqUserId());
        var execution = analyses.lockAttempt(attempt);
        if (execution != null && consent.permits(execution.consentGeneration(), execution.scheduleGeneration())
                && !historyService.matches(attempt.seqUserId(), attempt.analysisId(),
                        execution.periodType(), execution.endDate())) {
            if (decision.slot() != 0) {
                settlementService.release(attempt);
            }
            failure(attempt, "SKIPPED", "INPUT_CHANGED", LocalDateTime.now(clock));
            return Authorization.inputChanged(prompt);
        }
        var authorization = usageService.authorize(attempt, decision.slot(), prompt);
        var permission = authorization.permission();
        if (permission == Permission.REBOOK && job != null) {
            usageService.releaseForRebooking(job);
        }
        if (permission == Permission.CANCELLED || permission == Permission.REBOOK) {
            failure(attempt, "SKIPPED", permission.name(), LocalDateTime.now(clock));
        }
        return authorization;
    }

    /**
     * 同じ試行が未確定のときだけ、精算と保存を一括で行う。
     *
     * @param decision
     *     試行と予約時の通信枠
     * @param generated
     *     本文を検証済みの生成結果
     * @return 確定した結果。世代が変わった場合は見送り
     */
    Outcome finish(Decision decision, AiHealthGenerationResult generated) {
        var attempt = decision.attempt();
        var consent = consentService.lock(attempt.seqUserId());
        var state = analyses.lockState(attempt);
        if (state == null) {
            return Outcome.skipped("STALE_ATTEMPT");
        }
        if (!"PROCESSING".equals(state.status())) {
            return "SUCCESS".equals(state.status()) ? success(attempt.seqUserId(), attempt.analysisId(), false)
                    : new Outcome(attempt.analysisId(), state.status(), state.errorCode(), false, null);
        }
        var now = LocalDateTime.now(clock);
        var execution = analyses.lockAttempt(attempt);
        boolean valid = execution != null && state.expiresAt().isAfter(now)
                && consent.permits(state.consentGeneration(), state.scheduleGeneration())
                && historyService.matches(attempt.seqUserId(), attempt.analysisId(),
                        execution.periodType(), execution.endDate());
        boolean accepted = valid && generated.error() == null && generated.advice() != null;
        if (decision.slot() != 0 && settle(attempt, generated, accepted) == Result.UNKNOWN) {
            return failure(attempt, "UNKNOWN", "RESULT_UNKNOWN", now);
        }
        if (!valid) {
            return failure(attempt, "SKIPPED", "INVALIDATED", now);
        }
        if (!accepted) {
            return failure(attempt, "FAILED", generated.error().name(), now);
        }
        requireOne(analyses.succeed(attempt, "PROCESSING", jsonMapper.writeValueAsString(generated.advice()),
                now, now.plusDays(settings.successDays())));
        return new Outcome(attempt.analysisId(), "SUCCESS", null, false,
                analyses.findDetail(attempt.seqUserId(), attempt.analysisId(), execution.stub(), now));
    }

    /**
     * 本文の採否とは独立に、実通信の使用量が確認できた試行だけを精算する。
     *
     * @param attempt
     *     本人・分析ID・試行番号
     * @param generated
     *     本文を検証済みの生成結果
     * @param accepted
     *     検証済み本文の保存可否
     * @return 精算結果
     */
    private Result settle(AiHealthAttempt attempt, AiHealthGenerationResult generated, boolean accepted) {
        var response = generated.usage();
        if (response != null) {
            return settlementService.settle(attempt, response, accepted, BigDecimal.ZERO);
        }
        if (generated.error() != null && unbilled(generated.error().name())) {
            return settlementService.settleUnbilled(attempt, null);
        }
        return settlementService.hold(attempt, null);
    }

    /**
     * 応答を伴わず未課金が確定する拒否だけを識別する。
     *
     * @param code
     *     生成処理の失敗区分
     * @return 未課金の拒否の場合はtrue
     */
    private static boolean unbilled(String code) {
        return Error.COMMUNICATION_FAILED.name().equals(code) || Error.MODEL_UNAVAILABLE.name().equals(code)
                || Error.NOT_AUTHORIZED.name().equals(code);
    }

    /**
     * 確定済みの成功を現在の元記録と再照合する。
     *
     * @param seqUserId
     *     本人のID
     * @param analysisId
     *     分析ID
     * @param reused
     *     既存履歴を再利用するか
     * @return 照合済みの結果
     */
    private Outcome success(long seqUserId, long analysisId, boolean reused) {
        return historyService.detail(seqUserId, analysisId)
                .map(row -> new Outcome(analysisId, "SUCCESS", null, reused, row))
                .orElseGet(() -> Outcome.skipped("INVALIDATED"));
    }

    /**
     * 本文なしで終了または照合待ちにする。
     *
     * @param attempt
     *     本人・分析ID・試行番号
     * @param status
     *     遷移先
     * @param reason
     *     理由コード
     * @param now
     *     処理日時
     * @return 実行状態
     */
    private Outcome failure(AiHealthAttempt attempt, String status, String reason, LocalDateTime now) {
        var expires = "UNKNOWN".equals(status) ? now : now.plusDays(settings.failureDays());
        requireOne(analyses.recordFailure(attempt, "PROCESSING", status, reason, now, expires));
        return new Outcome(attempt.analysisId(), status, reason, false, null);
    }

    /**
     * 状態更新の競合時は取引全体を取り消す。
     *
     * @param count
     *     更新件数
     * @throws IllegalStateException
     *     状態更新が競合した場合
     */
    private void requireOne(int count) {
        if (count != 1) {
            throw new IllegalStateException("分析の更新条件が一致しません");
        }
    }

    /**
     * 未送信の受付と通信不要の判定を区別する。
     *
     * @param attempt
     *     実行する試行
     * @param slot
     *     取得世代。スタブはゼロ
     * @param outcome
     *     送信不要の場合の実行結果
     *
     * @version 1.0.0
     */
    public record Decision(AiHealthAttempt attempt, long slot, Outcome outcome) {

        /**
         * 通信を行わない場合の結果を返す。
         *
         * @param outcome
         *     確定した判定
         * @return 通信不要の判定
         */
        static Decision stop(Outcome outcome) {
            return new Decision(null, 0, outcome);
        }
    }

    /**
     * 枠の拒否だけを受付全体のロールバック後に見送りへ変換する。
     *
     * @version 1.0.0
     */
    public static final class ReservationRejected extends BaseRuntimeException {
        /** シリアルバージョンUID */
        private static final long serialVersionUID = 1L;

        /**
         * ロールバック後に上限到達とその他の予約拒否を区別できるよう原因を保持する。
         *
         * @param cause
         *     予約できなかった原因
         */
        private ReservationRejected(RuntimeException cause) {
            super(BusinessErrorCode.AI_HEALTH_RESERVATION_REJECTED, "AI健康分析の利用枠を確保できませんでした", cause);
        }
    }
}
