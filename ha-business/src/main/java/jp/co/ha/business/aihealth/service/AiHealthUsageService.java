package jp.co.ha.business.aihealth.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.service.AiHealthPromptBuilder.Prepared;
import jp.co.ha.business.aihealth.service.AiHealthUsagePolicy.Quote;
import jp.co.ha.business.db.crud.AiHealthLedgerService;
import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.dto.AiHealthExecution;
import jp.co.ha.db.entity.AiHealthAnalysisJob;
import jp.co.ha.db.entity.AiHealthAnalysisUsage;
import jp.co.ha.db.mapper.AiHealthAnalysisJobMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;

/**
 * 手動・定期に共通の利用枠を確保し、別の短い取引で送信直前の許可を一度だけ与える。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthUsageService {

    /** 同意・定期の世代確認 */
    private final AiHealthConsentService consentService;
    /** 処理中の実行条件 */
    private final AiHealthAnalysisMapper analyses;
    /** 1起動ごとの受付数 */
    private final AiHealthAnalysisJobMapper jobs;
    /** 全タスクの共有予算 */
    private final AiHealthAnalysisMonthMapper months;
    /** 実通信の試行 */
    private final AiHealthAnalysisUsageMapper usage;
    /** 回数・金額と通信枠の予約 */
    private final AiHealthLedgerService ledgerService;
    /** 許可できなかった予約の取消 */
    private final AiHealthSettlementService settlementService;
    /** 有効な推論設定と最大料金 */
    private final AiHealthUsagePolicy policy;
    /** 日本時間の業務時計 */
    private final Clock clock;

    /**
     * 受付と送信許可の照合先を設定する。
     *
     * @param consentService
     *     同意管理
     * @param analyses
     *     分析本体
     * @param jobs
     *     定期実行
     * @param months
     *     月次枠
     * @param usage
     *     利用明細
     * @param ledgerService
     *     台帳更新
     * @param settlementService
     *     取消と精算
     * @param policy
     *     利用条件
     * @param clock
     *     業務時計
     */
    AiHealthUsageService(AiHealthConsentService consentService, AiHealthAnalysisMapper analyses,
            AiHealthAnalysisJobMapper jobs, AiHealthAnalysisMonthMapper months, AiHealthAnalysisUsageMapper usage,
            AiHealthLedgerService ledgerService, AiHealthSettlementService settlementService,
            AiHealthUsagePolicy policy, Clock clock) {
        this.consentService = consentService;
        this.analyses = analyses;
        this.jobs = jobs;
        this.months = months;
        this.usage = usage;
        this.ledgerService = ledgerService;
        this.settlementService = settlementService;
        this.policy = policy;
        this.clock = clock;
    }

    /**
     * 本体の受付と同じ取引で、検査済み要求に対して設定上限までの料金を確保する。
     *
     * @param attempt
     *     本人と試行
     * @param inputBound
     *     指示等を含めた入力トークン数の安全側の上界
     * @param outputLimit
     *     要求の最大出力トークン数
     * @param job
     *     定期の実行キーと取得世代。手動はnull
     * @return 通信枠の取得世代。スタブはゼロ
     * @throws AiHealthLimitException
     *     日次回数または月間予算の上限を超える場合
     * @throws IllegalStateException
     *     同意・設定・実行条件が不成立、または予約競合の場合
     */
    public long reserve(AiHealthAttempt attempt, int inputBound, int outputLimit, AiHealthAnalysisJob job) {
        var consent = consentService.lock(attempt.seqUserId());
        var execution = analyses.lockAttempt(attempt);
        var now = LocalDateTime.now(clock);
        if (execution == null || !consent.permits(execution.consentGeneration(), execution.scheduleGeneration())) {
            throw new IllegalStateException("現在の同意では分析を実行できません");
        }
        var quote = policy.quote(execution, now);
        if (quote == null || inputBound <= 0 || inputBound > quote.limits().maxInputTokens()
                || outputLimit <= 0 || outputLimit > quote.maxOutputTokens()) {
            throw new IllegalStateException("生成設定またはトークン上限を確認してください");
        }
        if (!execution.stub() && usage.find(attempt) != null) {
            throw new IllegalStateException("同じ試行は再予約できません");
        }
        if (execution.scheduleGeneration() != null) {
            if (job == null || !ownsJob(execution, job) || jobs.claim(job, now, quote.limits().batchLimit()) != 1) {
                throw new IllegalStateException("定期実行の所有権または処理上限を確認してください");
            }
        } else if (job != null) {
            throw new IllegalStateException("手動分析に定期実行を指定できません");
        }
        if (execution.stub()) {
            return 0;
        }
        if (!withinBudget(quote, now, quote.maximum())) {
            throw new IllegalStateException("月間予算を確保できません");
        }
        var price = quote.price();
        var reservation = new AiHealthReservation(now.toLocalDate(), price.version(), price.inputRate(),
                price.outputRate(), quote.maximum(), now, execution.expiresAt(), job == null ? null : job.baseDate());
        return ledgerService.reserve(attempt, reservation, quote.limits().dailyLimit(),
                quote.limits().manualDailyLimit(), AiHealthSettlementService.SLOT_NO);
    }

    /**
     * 送信許可を確定する。未許可の場合は未送信分だけを同じ取引で取り消す。<br>
     * 送信は呼出元のコミット成功後に限る。
     *
     * @param attempt
     *     本人と試行
     * @param generation
     *     予約時の通信枠の取得世代
     * @return 今回の試行に対する許可または見送り理由
     * @throws IllegalStateException
     *     二重許可、世代違い、または明細競合の場合
     */
    public Permission authorize(AiHealthAttempt attempt, long generation) {
        var consent = consentService.lock(attempt.seqUserId());
        var execution = analyses.lockAttempt(attempt);
        var now = LocalDateTime.now(clock);
        var quote = execution != null && consent.permits(execution.consentGeneration(), execution.scheduleGeneration())
                ? policy.quote(execution, now) : null;
        if (generation == 0) {
            return quote != null && execution.stub() ? Permission.STUB : Permission.CANCELLED;
        }
        var row = usage.find(attempt);
        if (row == null || !"RESERVED".equals(row.usageStatus())) {
            throw new IllegalStateException("送信可能な予約がありません");
        }
        if (quote == null || execution.stub() || !row.reservedUntil().isAfter(now)) {
            settlementService.release(attempt);
            return Permission.CANCELLED;
        }
        if (!row.usageDate().equals(now.toLocalDate()) || !samePrice(row, quote)) {
            settlementService.release(attempt);
            return Permission.REBOOK;
        }
        if (!withinBudget(quote, now, BigDecimal.ZERO)) {
            settlementService.release(attempt);
            return Permission.CANCELLED;
        }
        // SDK 全体のタイムアウト後も結果確定用の余裕を確保する。
        var leaseUntil = now.plusNanos(quote.timeoutMillis() * 1_000_000L).plusSeconds(30);
        if (!usage.authorize(attempt, consent.currentVersion(), AiHealthSettlementService.SLOT_NO,
                generation, now, leaseUntil)) {
            throw new IllegalStateException("試行または通信枠の世代が一致しません");
        }
        return Permission.SEND;
    }

    /**
     * 送信直前の判定を準備済み要求に結び付ける。呼出元はコミット成功後にのみ生成を開始する。
     *
     * @param attempt
     *     予約した試行
     * @param generation
     *     予約時の通信枠の取得世代
     * @param prompt
     *     予約時に使用した送信内容
     * @return 生成処理に一度だけ渡せる判定
     * @throws IllegalStateException
     *     要求と予約のモード不一致、二重許可または競合の場合
     */
    public Authorization authorize(AiHealthAttempt attempt, long generation, Prepared prompt) {
        if (prompt == null || prompt.stub() != (generation == 0)) {
            throw new IllegalStateException("予約と生成要求を確認してください");
        }
        return new Authorization(authorize(attempt, generation), prompt);
    }

    /**
     * 未送信の取消と同じ取引で、再予約する本人の処理枠を一度だけ戻す。
     *
     * @param job
     *     確保時の定期実行
     * @throws IllegalStateException
     *     所有者または世代・期限が一致しない場合
     */
    void releaseForRebooking(AiHealthAnalysisJob job) {
        if (jobs.releaseClaim(job, LocalDateTime.now(clock)) != 1) {
            throw new IllegalStateException("定期分析の再予約用の処理枠を戻せません");
        }
    }

    /**
     * 週月と対象末日を定期実行の基準日と照合する。
     *
     * @param execution
     *     実行条件
     * @param job
     *     定期実行
     * @return 本体と同じ対象期間ならtrue
     */
    private boolean ownsJob(AiHealthExecution execution, AiHealthAnalysisJob job) {
        return execution.periodType().equals(job.periodType()) && execution.endDate().plusDays(1).equals(job.baseDate());
    }

    /**
     * DB側の照合と予算を維持し、外部設定を引き下げた場合も小さい方で制限する。
     *
     * @param quote
     *     適用条件
     * @param now
     *     判定時刻
     * @param increase
     *     追加予約額。送信許可では計上済みのためゼロ
     * @return 未確定分を含めて予算内ならtrue
     * @throws AiHealthLimitException
     *     照合済みの当月予算を追加予約が超える場合
     */
    private boolean withinBudget(Quote quote, LocalDateTime now, BigDecimal increase) {
        var month = months.lock(now.toLocalDate().withDayOfMonth(1));
        if (month == null || !month.reconciled() || !month.priceVersion().equals(quote.price().version())) {
            return false;
        }
        boolean available = month.spentUsd().add(month.reservedUsd()).add(increase)
                .compareTo(month.budgetUsd().min(quote.limits().monthlyBudgetUsd())) <= 0;
        if (!available && increase.signum() > 0) {
            throw new AiHealthLimitException(true);
        }
        return available;
    }

    /**
     * 版を変えずに設定が変更された場合も古い見積では送信しない。
     *
     * @param row
     *     試行の予約
     * @param quote
     *     送信時点の料金
     * @return 予約時と同じ料金条件ならtrue
     */
    private boolean samePrice(AiHealthAnalysisUsage row, Quote quote) {
        var price = quote.price();
        return row.priceVersion().equals(price.version()) && row.modelId().equals(price.modelId())
                && row.inputRate().compareTo(price.inputRate()) == 0
                && row.outputRate().compareTo(price.outputRate()) == 0 && row.maxUsd().compareTo(quote.maximum()) == 0;
    }

    /**
     * 送信許可を発行できるのは利用枠サービスだけとし、同じ許可の並行使用と再送を防ぐ。
     *
     * @version 1.0.0
     */
    public static final class Authorization {

        /** 呼出元が再予約と取消を区別するための判定 */
        private final Permission permission;
        /** 未使用かつ許可された要求だけを保持する */
        @Ignore
        private final AtomicReference<Prepared> pending;

        /**
         * 判定が一致した通信モードの要求だけを渡せるようにする。
         *
         * @param permission
         *     送信直前の判定
         * @param prompt
         *     上限検査済み要求
         */
        private Authorization(Permission permission, Prepared prompt) {
            this.permission = permission;
            Permission expected = prompt.stub() ? Permission.STUB : Permission.SEND;
            this.pending = new AtomicReference<>(permission == expected ? prompt : null);
        }

        /**
         * 送信に進めない場合の理由も呼出元に伝える。
         *
         * @return 許可または見送りの判定
         */
        public Permission permission() {
            return permission;
        }

        /**
         * 通信失敗でも許可は復活させない。
         *
         * @return 送信要求。未許可・使用済みならnull
         */
        Prepared claim() {
            return pending.getAndSet(null);
        }

        /**
         * 再集計で元データが変わった試行には送信要求を持たせない。
         *
         * @param prompt
         *     取り消した要求
         * @return 送信を許可しない判定
         */
        static Authorization inputChanged(Prepared prompt) {
            return new Authorization(Permission.INPUT_CHANGED, prompt);
        }
    }

    /**
     * 実通信の許可をスタブや新しい試行が必要な判定と区別する。
     *
     * @version 1.0.0
     */
    public enum Permission {
        /** コミット後に一度だけ実通信可能 */
        SEND,
        /** スタブだけを利用可能 */
        STUB,
        /** 日付・価格変更により未送信分を取消済み。別の試行で再判定 */
        REBOOK,
        /** 送信前に元記録が変更されたため未送信分を取消済み */
        INPUT_CHANGED,
        /** 同意・実行条件・設定が無効 */
        CANCELLED
    }
}
