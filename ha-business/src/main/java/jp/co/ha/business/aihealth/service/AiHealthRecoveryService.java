package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.dto.AiHealthAnalysisState;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 送信許可の有無と試行世代に基づいて中断を復旧する。生成処理は呼び出さない。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthRecoveryService {

    /** 本人の有効性と退会の排他 */
    private final DashboardUserInfoMapper users;
    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses;
    /** 試行ごとの利用明細 */
    private final AiHealthAnalysisUsageMapper usage;
    /** 予約の解放と精算 */
    private final AiHealthSettlementService settlementService;
    /** 通信枠 */
    private final AiHealthAnalysisSlotMapper slots;
    /** 分析と台帳の保持設定 */
    private final AiHealthRetention settings;
    /** 日本時間の判定時計 */
    private final Clock clock;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param users
     *     本人の有効性と退会の排他
     * @param analyses
     *     分析本体
     * @param usage
     *     試行ごとの利用明細
     * @param settlementService
     *     予約の解放と精算
     * @param slots
     *     通信枠
     * @param settings
     *     分析と台帳の保持設定
     * @param clock
     *     日本時間の判定時計
     */
    AiHealthRecoveryService(DashboardUserInfoMapper users, AiHealthAnalysisMapper analyses,
            AiHealthAnalysisUsageMapper usage, AiHealthSettlementService settlementService,
            AiHealthAnalysisSlotMapper slots, AiHealthRetention settings, Clock clock) {
        this.users = users;
        this.analyses = analyses;
        this.usage = usage;
        this.settlementService = settlementService;
        this.slots = slots;
        this.settings = settings;
        this.clock = clock;
    }

    /**
     * 期限切れの処理を分割して回収する。不明分は予約を維持し通信枠のみ期限で解放する。
     *
     * @return 今回復旧した試行数
     */
    public int recoverExpired() {
        var now = LocalDateTime.now(clock);
        var expired = analyses.findExpiredAttempts("PROCESSING", now, 100);
        int recovered = 0;
        for (var row : expired) {
            var attempt = new AiHealthAttempt(row.seqUserId(), row.analysisId(), row.attemptNo());
            users.lockDeleteFlag(row.seqUserId());
            var state = analyses.lockState(attempt);
            if (state != null && "PROCESSING".equals(state.status()) && !state.expiresAt().isAfter(now)) {
                close(attempt, state, false, "EXPIRED", now);
                recovered++;
            }
        }
        slots.releaseExpired(now);
        return recovered;
    }

    /**
     * 許可・結果のコミット結果が不明な場合、最新状態を再読取して未完了だけを処理する。
     *
     * @param attempt
     *     本人・分析ID・試行番号
     * @param reason
     *     中断の区分
     */
    public void interrupt(AiHealthAttempt attempt, String reason) {
        users.lockDeleteFlag(attempt.seqUserId());
        var state = analyses.lockState(attempt);
        if (state != null && "PROCESSING".equals(state.status())) {
            close(attempt, state, false, reason, LocalDateTime.now(clock));
        }
    }

    /**
     * 手動照合で未課金確定または最大額の計上を承認した試行を終了する。
     *
     * @param attempt
     *     本人・分析ID・試行番号
     * @param unbilled
     *     未課金の確証がある場合だけtrue
     * @throws IllegalStateException
     *     未照合の試行を特定できない場合
     */
    public void reconcile(AiHealthAttempt attempt, boolean unbilled) {
        users.lockDeleteFlag(attempt.seqUserId());
        var state = analyses.lockState(attempt);
        if (state == null || !"UNKNOWN".equals(state.status())) {
            throw new IllegalStateException("照合待ちの分析がありません");
        }
        var row = usage.find(attempt);
        if ("UNKNOWN".equals(row.usageStatus())) {
            if (unbilled) {
                settlementService.settleUnbilled(attempt, row.requestId());
            } else {
                settlementService.settleMaximum(attempt);
            }
        } else if (!"SETTLED".equals(row.usageStatus())) {
            throw new IllegalStateException("料金の照合が完了していません");
        }
        record(attempt, "UNKNOWN", "FAILED", "RECONCILED", LocalDateTime.now(clock));
    }

    /**
     * 退会者の未送信分を取り消し、結果不明分は最大額で匿名集計に移す。
     *
     * @param seqUserId
     *     本人のID
     * @param now
     *     判定日時
     * @return 返信または安全期限を待つ件数
     */
    int withdraw(long seqUserId, LocalDateTime now) {
        int pending = 0;
        for (var state : analyses.findUnfinished(seqUserId)) {
            var attempt = new AiHealthAttempt(seqUserId, state.analysisId(), state.attemptNo());
            var row = usage.find(attempt);
            if (row != null && "SENT".equals(row.usageStatus()) && state.expiresAt().isAfter(now)) {
                pending++;
            } else {
                close(attempt, state, true, "WITHDRAWN", now);
            }
        }
        return pending;
    }

    /**
     * 料金の根拠が残っている試行以外では再送可能な失敗にしない。
     *
     * @param attempt
     *     本人・分析ID・試行番号
     * @param state
     *     ロック済みの状態
     * @param withdrawn
     *     退会に伴う照合か
     * @param reason
     *     中断理由
     * @param now
     *     判定日時
     * @throws IllegalStateException
     *     未対応の利用状態の場合
     */
    private void close(AiHealthAttempt attempt, AiHealthAnalysisState state, boolean withdrawn, String reason,
            LocalDateTime now) {
        var row = usage.find(attempt);
        String next = "SKIPPED";
        if (row != null) {
            switch (row.usageStatus()) {
            case "RESERVED" -> settlementService.release(attempt);
            case "SENT", "UNKNOWN" -> {
                if ("SENT".equals(row.usageStatus())) {
                    settlementService.hold(attempt, row.requestId());
                }
                if (withdrawn) {
                    settlementService.settleMaximum(attempt);
                } else {
                    next = "UNKNOWN";
                }
            }
            case "SETTLED" -> next = "FAILED";
            case "RELEASED" -> next = "SKIPPED";
            default -> throw new IllegalStateException("利用明細の状態を確認してください");
            }
        }
        record(attempt, state.status(), next, reason, now);
    }

    /**
     * 料金と試行の遷移を同じ取引で確定する。
     *
     * @param attempt
     *     本人・分析ID・試行番号
     * @param previous
     *     現在の状態
     * @param next
     *     確定先
     * @param reason
     *     理由コード
     * @param now
     *     判定日時
     * @throws IllegalStateException
     *     復旧前に別の処理が試行を確定した場合
     */
    private void record(AiHealthAttempt attempt, String previous, String next, String reason, LocalDateTime now) {
        var expiry = "UNKNOWN".equals(next) ? now : now.plusDays(settings.failureDays());
        if (analyses.recordFailure(attempt, previous, next, reason, now, expiry) != 1) {
            throw new IllegalStateException("復旧する試行が変更されています");
        }
    }
}
