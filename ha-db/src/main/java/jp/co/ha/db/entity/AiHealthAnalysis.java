package jp.co.ha.db.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 分析受付に必要な所有者・入力と、登録時に採番した分析IDを保持する。
 *
 * @version 1.0.0
 */
public class AiHealthAnalysis {

    /** 登録時に採番される分析ID */
    private Long analysisId;
    /** 所有者 */
    private final long seqUserId;
    /** 分析区分 */
    private final String periodType;
    /** 実行区分 */
    private final String executionType;
    /** 対象開始日 */
    private final LocalDate startDate;
    /** 対象終了日 */
    private final LocalDate endDate;
    /** 入力識別値 */
    private final String inputDigest;
    /** モデルID */
    private final String modelId;
    /** 推論経路 */
    private final String routeId;
    /** プロンプト版 */
    private final String promptVersion;
    /** スタブ識別 */
    private final boolean stub;
    /** 受付時の同意世代 */
    private final long consentGeneration;
    /** 定期受付時の設定世代 */
    private final Long scheduleGeneration;
    /** 実行開始日時 */
    private final LocalDateTime startedAt;
    /** 実行期限または保持期限 */
    private final LocalDateTime expiresAt;

    /**
     * 新規または再実行の受付条件を設定する。
     *
     * @param seqUserId
     *     所有者
     * @param periodType
     *     分析区分
     * @param executionType
     *     実行区分
     * @param startDate
     *     対象開始日
     * @param endDate
     *     対象終了日
     * @param inputDigest
     *     入力識別値
     * @param modelId
     *     モデルID
     * @param routeId
     *     推論経路
     * @param promptVersion
     *     プロンプト版
     * @param stub
     *     スタブ識別
     * @param consentGeneration
     *     受付時の同意世代
     * @param scheduleGeneration
     *     定期受付時の設定世代
     * @param startedAt
     *     実行開始日時
     * @param expiresAt
     *     実行期限または保持期限
     */
    public AiHealthAnalysis(long seqUserId, String periodType, String executionType, LocalDate startDate,
            LocalDate endDate, String inputDigest, String modelId, String routeId, String promptVersion,
            boolean stub, long consentGeneration, Long scheduleGeneration, LocalDateTime startedAt,
            LocalDateTime expiresAt) {
        this.seqUserId = seqUserId;
        this.periodType = periodType;
        this.executionType = executionType;
        this.startDate = startDate;
        this.endDate = endDate;
        this.inputDigest = inputDigest;
        this.modelId = modelId;
        this.routeId = routeId;
        this.promptVersion = promptVersion;
        this.stub = stub;
        this.consentGeneration = consentGeneration;
        this.scheduleGeneration = scheduleGeneration;
        this.startedAt = startedAt;
        this.expiresAt = expiresAt;
    }

    /**
     * 登録時に採番した分析IDを設定する。
     *
     * @param analysisId
     *     分析ID
     */
    public void setAnalysisId(Long analysisId) {
        this.analysisId = analysisId;
    }

    /**
     * 分析IDを取得する。
     *
     * @return 分析ID
     */
    public Long getAnalysisId() {
        return analysisId;
    }

    /**
     * 所有者を取得する。
     *
     * @return 所有者
     */
    public long getSeqUserId() {
        return seqUserId;
    }

    /**
     * 分析区分を取得する。
     *
     * @return 分析区分
     */
    public String getPeriodType() {
        return periodType;
    }

    /**
     * 実行区分を取得する。
     *
     * @return 実行区分
     */
    public String getExecutionType() {
        return executionType;
    }

    /**
     * 対象開始日を取得する。
     *
     * @return 対象開始日
     */
    public LocalDate getStartDate() {
        return startDate;
    }

    /**
     * 対象終了日を取得する。
     *
     * @return 対象終了日
     */
    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * 入力識別値を取得する。
     *
     * @return 入力識別値
     */
    public String getInputDigest() {
        return inputDigest;
    }

    /**
     * モデルIDを取得する。
     *
     * @return モデルID
     */
    public String getModelId() {
        return modelId;
    }

    /**
     * 推論経路を取得する。
     *
     * @return 推論経路
     */
    public String getRouteId() {
        return routeId;
    }

    /**
     * プロンプト版を取得する。
     *
     * @return プロンプト版
     */
    public String getPromptVersion() {
        return promptVersion;
    }

    /**
     * スタブ識別を取得する。
     *
     * @return スタブ識別
     */
    public boolean isStub() {
        return stub;
    }

    /**
     * 受付時の同意世代を取得する。
     *
     * @return 受付時の同意世代
     */
    public long getConsentGeneration() {
        return consentGeneration;
    }

    /**
     * 定期受付時の設定世代を取得する。
     *
     * @return 定期受付時の設定世代
     */
    public Long getScheduleGeneration() {
        return scheduleGeneration;
    }

    /**
     * 実行開始日時を取得する。
     *
     * @return 実行開始日時
     */
    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    /**
     * 実行期限または保持期限を取得する。
     *
     * @return 実行期限または保持期限
     */
    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
