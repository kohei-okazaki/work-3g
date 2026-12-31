package jp.co.ha.business.aihealth.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.db.crud.AiHealthLedgerService;
import jp.co.ha.common.aws.BedrockResponse;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;

/**
 * 生成の有効性や回答の採否から独立して、予約時の料金で送信した試行を精算する。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthSettlementService {

    /** 手動・定期が日をまたいで共有する通信枠 */
    static final int SLOT_NO = 1;
    /** 予約と消費の原子的な振替 */
    private final AiHealthLedgerService ledgerService;
    /** 適用単価と送信状態 */
    private final AiHealthAnalysisUsageMapper usage;
    /** 取得世代付きの通信枠 */
    private final AiHealthAnalysisSlotMapper slots;
    /** スタブの本人・実行モード照合 */
    private final AiHealthAnalysisMapper analyses;
    /** 日本時間の業務時計 */
    private final Clock clock;

    /**
     * 精算に利用する台帳と確認先を設定する。
     *
     * @param ledgerService
     *     台帳更新
     * @param usage
     *     利用明細
     * @param slots
     *     同時実行枠
     * @param analyses
     *     分析本体
     * @param clock
     *     業務時計
     */
    AiHealthSettlementService(AiHealthLedgerService ledgerService, AiHealthAnalysisUsageMapper usage,
            AiHealthAnalysisSlotMapper slots, AiHealthAnalysisMapper analyses, Clock clock) {
        this.ledgerService = ledgerService;
        this.usage = usage;
        this.slots = slots;
        this.analyses = analyses;
        this.clock = clock;
    }

    /**
     * 送信許可以前に中止した試行の金額・回数を戻す。
     *
     * @param attempt
     *     本人と試行
     * @throws IllegalStateException
     *     未送信の予約がない場合
     */
    public void release(AiHealthAttempt attempt) {
        ledgerService.release(attempt, "CANCELLED");
        releaseSlot(attempt);
    }

    /**
     * タイムアウト等で課金が不明な送信は金額と回数を保持し、通信枠も期限まで残す。
     *
     * @param attempt
     *     本人と試行
     * @param requestId
     *     照合用要求ID。未取得ならnull
     * @return 照合待ち
     * @throws IllegalStateException
     *     送信許可済みの試行でない場合
     */
    public Result hold(AiHealthAttempt attempt, String requestId) {
        return markUnknown(attempt, requestId, "UNKNOWN");
    }

    /**
     * 回答検証に失敗しても既知の使用量を精算する。照合後も同じ入口を使う。
     *
     * @param attempt
     *     本人と試行
     * @param response
     *     通信結果。本文は参照しない
     * @param accepted
     *     回答を採用できる場合はtrue
     * @param additionalUsd
     *     検証済みの追加機能の使用額。未使用はゼロ、未確定はnull
     * @return 料金の確定状態
     * @throws IllegalStateException
     *     本人・試行違い、二重精算または予約不整合の場合
     */
    public Result settle(AiHealthAttempt attempt, BedrockResponse response, boolean accepted,
            BigDecimal additionalUsd) {
        if (response.stub()) {
            var execution = analyses.lockAttempt(attempt);
            if (execution != null && execution.stub()) {
                return Result.STUB;
            }
            return markUnknown(attempt, null, "MODE_MISMATCH");
        }
        Integer input = response.inputTokens();
        Integer output = response.outputTokens();
        Integer total = response.totalTokens();
        if (input == null || output == null || input < 0 || output < 0
                || total != null && (long) input + output != total
                || additionalUsd == null || additionalUsd.signum() < 0) {
            return markUnknown(attempt, response.requestId(), "USAGE_UNKNOWN");
        }
        var row = requireUsage(attempt);
        BigDecimal cost = AiHealthUsagePolicy.cost(row.inputRate(), row.outputRate(), input, output, additionalUsd);
        return finish(attempt, row, new AiHealthSettlement(cost, input, output, total,
                accepted ? "SUCCESS" : "DISCARDED", response.requestId()));
    }

    /**
     * 未課金の確証がある送信は回数だけを消費する。
     *
     * @param attempt
     *     本人と試行
     * @param requestId
     *     照合用要求ID。未取得ならnull
     * @return 精算結果
     * @throws IllegalStateException
     *     送信済み・未確定の試行でない場合
     */
    public Result settleUnbilled(AiHealthAttempt attempt, String requestId) {
        return finish(attempt, requireUsage(attempt),
                new AiHealthSettlement(BigDecimal.ZERO, null, null, null, "UNBILLED", requestId));
    }

    /**
     * 照合しても個別の実費を特定できない場合や退会時に保留分の最大額を計上する。
     *
     * @param attempt
     *     本人と試行
     * @return 精算結果
     * @throws IllegalStateException
     *     照合待ちの試行でない場合
     */
    public Result settleMaximum(AiHealthAttempt attempt) {
        var row = requireUsage(attempt);
        if (!"UNKNOWN".equals(row.usageStatus())) {
            throw new IllegalStateException("照合待ちの試行ではありません");
        }
        return finish(attempt, row, new AiHealthSettlement(row.maxUsd(), null, null, null, "MAXIMUM", null));
    }

    /**
     * 理由と取得済みの要求IDだけを記録する。
     *
     * @param attempt
     *     本人と試行
     * @param requestId
     *     照合用要求ID
     * @param reason
     *     固定の理由区分
     * @return 照合待ち
     * @throws IllegalStateException
     *     送信許可済みの試行でない場合
     */
    private Result markUnknown(AiHealthAttempt attempt, String requestId, String reason) {
        if (usage.hold(attempt, requestId, reason) != 1) {
            throw new IllegalStateException("保留できる試行がありません");
        }
        return Result.UNKNOWN;
    }

    /**
     * 現在の料金設定に依存せず、送信当時の単価を取得する。
     *
     * @param attempt
     *     本人と試行
     * @return 送信時の利用明細
     * @throws IllegalStateException
     *     該当する明細がない場合
     */
    private AiHealthAnalysisUsage requireUsage(AiHealthAttempt attempt) {
        var row = usage.find(attempt);
        if (row == null) {
            throw new IllegalStateException("精算対象の試行がありません");
        }
        return row;
    }

    /**
     * 実費超過でも全額を計上し、月次枠を未照合に戻したことを呼出元に伝える。
     *
     * @param attempt
     *     本人と試行
     * @param row
     *     予約時の明細
     * @param settlement
     *     精算内容
     * @return 精算結果
     */
    private Result finish(AiHealthAttempt attempt, AiHealthAnalysisUsage row, AiHealthSettlement settlement) {
        ledgerService.settle(attempt, settlement);
        releaseSlot(attempt);
        return settlement.settledUsd().compareTo(row.maxUsd()) > 0 ? Result.OVERRUN : Result.SETTLED;
    }

    /**
     * 期限後に別の実行が取得した枠は解放しない。
     *
     * @param attempt
     *     終了した試行
     * @throws IllegalStateException
     *     保有中の通信枠を解放できない場合
     */
    private void releaseSlot(AiHealthAttempt attempt) {
        var slot = slots.lock(SLOT_NO);
        if (slot != null && Long.valueOf(attempt.analysisId()).equals(slot.analysisId())
                && Integer.valueOf(attempt.attemptNo()).equals(slot.attemptNo())
                && slots.release(SLOT_NO, slot.generation(), attempt, LocalDateTime.now(clock)) != 1) {
            throw new IllegalStateException("通信枠の解放に失敗しました");
        }
    }

    /**
     * 分析結果の保存可否とは独立した料金処理の結果。
     *
     * @version 1.0.0
     */
    public enum Result {
        /** 実費または照合額の計上済み */
        SETTLED,
        /** 予約を維持して照合待ち */
        UNKNOWN,
        /** 上限超過を計上し該当月の新規受付を停止 */
        OVERRUN,
        /** スタブのため実費・実通信枠とも対象外 */
        STUB
    }
}
