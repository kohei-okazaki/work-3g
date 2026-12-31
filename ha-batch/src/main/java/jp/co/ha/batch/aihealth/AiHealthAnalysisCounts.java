package jp.co.ha.batch.aihealth;

import org.springframework.batch.core.step.StepExecution;

import jp.co.ha.business.aihealth.service.AiHealthAnalysisService.Outcome;

/**
 * 1回の定期分析で個別の実行結果を集計し、継続・打切り・異常終了を判定する。
 *
 * @version 1.0.0
 */
public final class AiHealthAnalysisCounts {

    /** 同一時点で抽出した候補の総人数 */
    private long total;
    /** 今回新たに成功した人数 */
    private int success;
    /** 個別失敗または拒否の人数 */
    private int failure;
    /** 既存結果の再利用を含む見送り人数 */
    private int skipped;
    /** 送信や精算が未確定の人数 */
    private int unknown;
    /** 連続した明示的なスロットリング拒否 */
    private int throttled;
    /** 全体障害または上限による停止理由 */
    private String reason;
    /** 全体障害による停止か */
    private boolean aborted;

    @Override
    public String toString() {
        String detail = reason == null && processed() < total ? "BATCH_LIMIT" : reason;
        return "status=" + status() + " reason=" + (detail == null ? status() : detail)
                + " success=" + success + " failure=" + failure + " skipped=" + skipped
                + " unknown=" + unknown + " remaining=" + (total - processed());
    }

    /**
     * 上限適用前の母数を確定する。
     *
     * @param total
     *     全候補数
     */
    void start(long total) {
        this.total = total;
    }

    /**
     * 送信を伴わない再利用や競合では成功件数を増やさない。
     *
     * @param outcome
     *     1人分の共通業務の結果
     * @throws IllegalStateException
     *     共通業務が未定義の終了状態を返した場合
     */
    void record(Outcome outcome) {
        String code = outcome.errorCode();
        throttled = "COMMUNICATION_FAILED".equals(code) ? throttled + 1 : 0;
        switch (code) {
        case "DAILY_LIMIT", "MONTHLY_BUDGET" -> {
            skipped++;
            reason = code;
        }
        case "MODEL_UNAVAILABLE", "INPUT_BOUND_UNKNOWN", "NOT_AUTHORIZED", "RESERVATION_REJECTED", "REBOOK" -> {
            failure++;
            abort(code);
        }
        case "RESULT_UNKNOWN" -> unknown++;
        case null, default -> {
            switch (outcome.status()) {
            case "SUCCESS" -> {
                if (outcome.reused()) {
                    skipped++;
                } else {
                    success++;
                }
            }
            case "SKIPPED", "PROCESSING" -> skipped++;
            case "UNKNOWN" -> unknown++;
            case "FAILED" -> failure++;
            default -> throw new IllegalStateException("分析の終了状態が不正です");
            }
        }
        }
        if (throttled >= 2) {
            abort("THROTTLED");
        }
    }

    /**
     * 後続を止め、今回の実行を失敗とする。
     *
     * @param code
     *     本文を含まない固定理由
     */
    void abort(String code) {
        aborted = true;
        reason = code;
    }

    /**
     * 処理済み人数を返す。
     *
     * @return 重複しない4区分の合計
     */
    int processed() {
        return success + failure + skipped + unknown;
    }

    /**
     * 以降の候補の処理を打ち切るか判定する。
     *
     * @return 全体障害または利用枠到達の場合はtrue
     */
    boolean stopped() {
        return reason != null;
    }

    /**
     * 個別失敗や未確定があれば、後から上限に達しても異常終了を優先する。
     *
     * @return 業務DBの定期実行状態
     */
    String status() {
        if (aborted || failure > 0 || unknown > 0) {
            return "FAILED";
        }
        return stopped() || processed() < total ? "LIMIT" : "COMPLETED";
    }

    /**
     * 再開の判断に利用する集計だけを履歴に残す。
     *
     * @param step
     *     今回のステップ
     */
    void write(StepExecution step) {
        step.setReadCount(processed());
        step.setWriteCount(success);
        step.setFilterCount(skipped);
        var context = step.getExecutionContext();
        context.putInt("success", success);
        context.putInt("failure", failure);
        context.putInt("skipped", skipped);
        context.putInt("unknown", unknown);
        context.putLong("remaining", total - processed());
    }
}
