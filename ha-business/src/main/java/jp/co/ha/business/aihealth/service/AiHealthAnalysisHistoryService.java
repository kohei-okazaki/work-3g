package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthAdvice;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.aihealth.dto.AiHealthAggregation;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.db.condition.AiHealthHistoryCondition;
import jp.co.ha.db.dto.AiHealthAnalysisResult;
import jp.co.ha.db.dto.AiHealthAnalysisState;
import jp.co.ha.db.dto.AiHealthHistoryItem;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 通信を行わず、本人と実行モードを限定して有効な分析結果を照会する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AiHealthAnalysisHistoryService {

    /** 履歴一覧で再照合する1ページの最大件数 */
    public static final int PAGE_SIZE = 20;
    /** 検証済みの保存形式を復元するマッパー */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();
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
        return checked(seqUserId, latestRow(seqUserId, null));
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
        return checked(seqUserId, latestRow(seqUserId, periodType));
    }

    /**
     * 最新の回答と、元記録の照合に使用した同じ集計を返す。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param periodType
     *     週間・月間。TOPはnull
     * @return 有効な最新結果
     */
    public Optional<Report> latestReport(long seqUserId, String periodType) {
        return report(seqUserId, latestRow(seqUserId, periodType));
    }

    /**
     * 停止後も期限内の本人の回答と集計を返す。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param analysisId
     *     分析ID
     * @return 照合済みの結果
     */
    public Optional<Report> report(long seqUserId, long analysisId) {
        return report(seqUserId, analyses.findDetail(seqUserId, analysisId, stub(), LocalDateTime.now(clock)));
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
        var condition = condition(seqUserId, periodType, from, to, page, PAGE_SIZE);
        // 版の異なる分析でも同一期間の元記録は同じ。本人・取引をまたがず、欠測も再利用する。
        var digests = new HashMap<HistoryPeriod, Optional<String>>();
        var rows = new ArrayList<AiHealthHistoryItem>();
        for (var row : analyses.findHistory(condition)) {
            var period = new HistoryPeriod(row.periodType(), row.endDate());
            var digest = digests.computeIfAbsent(period, key -> aggregationService
                    .aggregate(seqUserId, AiHealthAnalysisPeriod.ending(key.type(), key.end()))
                    .map(AiHealthAggregation::inputDigest));
            if (digest.isPresent() && digest.get().equals(row.inputDigest())) {
                rows.add(row.item());
            }
        }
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
        return matchingInput(seqUserId, analysisId, periodType, end).isPresent();
    }

    /**
     * TOPは現行の同意、区分別の照会は本人の履歴を条件に最新候補を読む。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param periodType
     *     週間・月間。TOPはnull
     * @return 再照合前の保存行。該当なしはnull
     */
    private AiHealthAnalysisResult latestRow(long seqUserId, String periodType) {
        if (periodType == null) {
            var version = environment.getProperty("ai-health.consent-version", "");
            return analyses.findLatest(seqUserId, stub(), version, LocalDateTime.now(clock));
        }
        var condition = condition(seqUserId, periodType, null, null, 0, 1);
        return analyses.findHistory(condition).stream().findFirst()
                .map(row -> analyses.findDetail(seqUserId, row.analysisId(), condition.stub(), condition.now()))
                .orElse(null);
    }

    /**
     * 未照合の本文や内部の識別値、課金情報を利用側に渡さない。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param row
     *     本人の保存行。該当なしはnull
     * @return 同じ読取時点の集計と保存済みの回答
     */
    private Optional<Report> report(long seqUserId, AiHealthAnalysisResult row) {
        if (row == null) {
            return Optional.empty();
        }
        return matchingInput(seqUserId, row.analysisId(), row.periodType(), row.endDate()).map(input -> {
            var advice = jsonMapper.readValue(row.resultJson(), AiHealthAdvice.class);
            var item = new AiHealthHistoryItem(row.analysisId(), row.periodType(), row.executionType(),
                    row.startDate(), row.endDate(), row.completedAt(), row.stub(), advice.summary());
            return new Report(item, input, advice);
        });
    }

    /**
     * 保存時と同じ入力だけを返し、表示のための再集計による時点差を防止する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param analysisId
     *     分析ID
     * @param periodType
     *     分析区分
     * @param end
     *     期間末日
     * @return 再照合できた集計
     */
    private Optional<AiHealthAnalysisInput> matchingInput(long seqUserId, long analysisId, String periodType,
            LocalDate end) {
        return aggregationService.aggregate(seqUserId, AiHealthAnalysisPeriod.ending(periodType, end))
                .filter(data -> analyses.matchesInput(seqUserId, analysisId, data.inputDigest()))
                .map(AiHealthAggregation::input);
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
     * 履歴の再集計を共有できる範囲。起動元によらず区分と末日で決まる。
     *
     * @param type
     *     週間または月間
     * @param end
     *     対象末日
     */
    private record HistoryPeriod(String type, LocalDate end) {
    }

    /**
     * 保存済みの分析結果と対応する集計。
     *
     * @param item
     *     対象期間と実行情報
     * @param input
     *     照合済みの集計
     * @param advice
     *     検証済みの回答
     * @version 1.0.0
     */
    public record Report(@Ignore AiHealthHistoryItem item, @Ignore AiHealthAnalysisInput input,
            @Ignore AiHealthAdvice advice) {
        @Override
        public String toString() {
            return "Report";
        }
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
