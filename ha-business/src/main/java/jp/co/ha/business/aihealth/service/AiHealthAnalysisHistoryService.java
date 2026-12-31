package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.db.condition.AiHealthHistoryCondition;
import jp.co.ha.db.dto.AiHealthAnalysisResult;
import jp.co.ha.db.dto.AiHealthAnalysisState;
import jp.co.ha.db.dto.AiHealthHistoryItem;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;

/**
 * 通信を行わず、本人と実行モードを限定して有効な分析結果を照会する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AiHealthAnalysisHistoryService {

    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses;
    /** 対象期間と比較期間の集計 */
    private final AiHealthAggregationService aggregationService;
    /** 日本時間の判定時計 */
    private final Clock clock;
    /** 実行モードと推論先 */
    private final Environment environment;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param analyses
     *     分析本体
     * @param aggregationService
     *     対象期間と比較期間の集計
     * @param clock
     *     日本時間の判定時計
     * @param environment
     *     実行モードと推論先
     */
    AiHealthAnalysisHistoryService(AiHealthAnalysisMapper analyses, AiHealthAggregationService aggregationService,
            Clock clock, Environment environment) {
        this.analyses = analyses;
        this.aggregationService = aggregationService;
        this.clock = clock;
        this.environment = environment;
    }

    /**
     * 現行の同意を確認し、TOP用の最新結果を取得する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @return 有効な最新結果
     */
    public Optional<AiHealthAnalysisResult> latest(long seqUserId) {
        var version = environment.getProperty("ai-health.consent-version", "");
        var result = analyses.findLatest(seqUserId, stub(), version, LocalDateTime.now(clock));
        return checked(seqUserId, result);
    }

    /**
     * 指定区分の最新の本人履歴を返す。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param periodType
     *     WEEKLYまたはMONTHLY
     * @return 該当する最新結果
     */
    public Optional<AiHealthAnalysisResult> latest(long seqUserId, String periodType) {
        var condition = condition(seqUserId, periodType, null, null, 0, 1);
        return analyses.findHistory(condition).stream().findFirst()
                .flatMap(row -> detail(seqUserId, row.analysisId()));
    }

    /**
     * 停止後も本人の保存済み履歴を照会する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param analysisId
     *     分析ID
     * @return 再照合できた結果
     */
    public Optional<AiHealthAnalysisResult> detail(long seqUserId, long analysisId) {
        return checked(seqUserId, analyses.findDetail(seqUserId, analysisId, stub(), LocalDateTime.now(clock)));
    }

    /**
     * 一覧・件数を同じ時点で取得し、元記録を再確認する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param periodType
     *     週間・月間。両方はnull
     * @param from
     *     対象終了日の下限。指定なしはnull
     * @param to
     *     対象終了日の上限。指定なしはnull
     * @param page
     *     0始まりのページ番号
     * @return 本人の履歴
     */
    public Page history(long seqUserId, String periodType, LocalDate from, LocalDate to, int page) {
        var condition = condition(seqUserId, periodType, from, to, page, 20);
        var rows = analyses.findHistory(condition).stream()
                .filter(row -> matches(seqUserId, row.analysisId(), row.periodType(), row.endDate())).toList();
        return new Page(analyses.countHistory(condition), rows);
    }

    /**
     * 失効していない本人の実行状態を照会する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param analysisId
     *     分析ID
     * @return 実行状態
     */
    public Optional<AiHealthAnalysisState> state(long seqUserId, long analysisId) {
        return Optional.ofNullable(analyses.findVisibleState(seqUserId, analysisId, stub(), LocalDateTime.now(clock)));
    }

    /**
     * 元記録・目標の追加、修正、削除を保存済みの識別値と照合する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param analysisId
     *     分析ID
     * @param periodType
     *     分析区分
     * @param end
     *     期間末日
     * @return 同じ入力ならtrue
     */
    boolean matches(long seqUserId, long analysisId, String periodType, LocalDate end) {
        return aggregationService.aggregate(seqUserId, AiHealthAnalysisPeriod.ending(periodType, end))
                .filter(data -> analyses.matchesInput(seqUserId, analysisId, data.inputDigest())).isPresent();
    }

    /**
     * 未照合の本文を呼出元に渡さない。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param result
     *     取得結果
     * @return 照合済みの本文
     */
    private Optional<AiHealthAnalysisResult> checked(long seqUserId, AiHealthAnalysisResult result) {
        return Optional.ofNullable(result)
                .filter(row -> matches(seqUserId, row.analysisId(), row.periodType(), row.endDate()));
    }

    /**
     * 期間とページの指定を検査してDB用の検索条件に変換する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param periodType
     *     分析区分
     * @param from
     *     対象終了日の下限
     * @param to
     *     対象終了日の上限
     * @param page
     *     ページ番号
     * @param size
     *     取得上限
     * @return 本人に限定した検索条件
     * @throws IllegalArgumentException
     *     本人、期間またはページが不正な場合
     */
    private AiHealthHistoryCondition condition(long seqUserId, String periodType, LocalDate from, LocalDate to,
            int page, int size) {
        if (seqUserId <= 0 || page < 0 || from != null && to != null && from.isAfter(to)
                || periodType != null && !List.of("WEEKLY", "MONTHLY").contains(periodType)) {
            throw new IllegalArgumentException("履歴の検索条件が不正です");
        }
        return new AiHealthHistoryCondition(seqUserId, stub(), LocalDateTime.now(clock), periodType, from, to,
                (long) page * size, size);
    }

    /**
     * 新規生成が無効でも照会用のモードを保持する。
     *
     * @return スタブを照会する場合はtrue
     */
    private boolean stub() {
        return environment.getRequiredProperty("aws.bedrock.stubflag", Boolean.class);
    }

    /**
     * 照会時点の履歴一覧。
     *
     * @param total
     *     本人の有効件数
     * @param items
     *     対象ページの要約
     *
     * @version 1.0.0
     */
    public record Page(long total, List<AiHealthHistoryItem> items) {
        /**
         * 呼出元の変更から履歴を保護する。
         *
         * @param total
         *     本人の有効件数
         * @param items
         *     対象ページの要約
         */
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public String toString() {
            return "Page";
        }
    }
}
