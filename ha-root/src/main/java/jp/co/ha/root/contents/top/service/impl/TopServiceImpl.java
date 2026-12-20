package jp.co.ha.root.contents.top.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDD_NOSEP_STRICT;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import jp.co.ha.business.top.service.RegistrationSummaryService;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.root.contents.top.response.TopApiResponse;
import jp.co.ha.root.contents.top.response.TopApiResponse.RegGraph;
import jp.co.ha.root.contents.top.service.TopService;

/**
 * 管理画面の集計期間とグラフの組み立ての実装。
 *
 * @version 1.0.0
 */
@Service
public class TopServiceImpl implements TopService {

    /** 登録件数の集計 */
    private final RegistrationSummaryService summary;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param summary
     *     登録件数の集計
     */
    public TopServiceImpl(RegistrationSummaryService summary) {
        this.summary = summary;
    }

    @Override
    public void populate(String date, boolean accounts, boolean records, TopApiResponse response) {
        LocalDateTime from = getFrom(date);
        LocalDateTime to = getTo(date);
        if (accounts) {
            response.setAccountRegGraphList(graph(summary.accounts(from, to)));
        }
        if (records) {
            response.setHealthInfoRegGraphList(graph(summary.records(from, to)));
        }
    }

    /**
     * 処理対象年月(開始)を返す
     *
     * @param date
     *     対象年月
     * @return 処理対象年月(開始)
     */
    private LocalDateTime getFrom(String date) {
        LocalDate localDate = getDate(date);
        return LocalDateTime.of(localDate.getYear(), localDate.getMonthValue(), 1, 0, 0,
                0);
    }

    /**
     * 処理対象年月(終了)を返す
     *
     * @param date
     *     対象年月
     * @return 処理対象年月(終了)
     */
    private LocalDateTime getTo(String date) {
        LocalDate localDate = getDate(date);
        return LocalDateTime.of(localDate.getYear(), localDate.getMonthValue(),
                DateTimeUtil.getLastDayOfMonth(localDate), 23, 59, 59);
    }

    /**
     * 対象年月を返す<br>
     * <ul>
     * <li>未指定の場合、システム日付</li>
     * <li>指定されている場合、指定値+01</li>
     * </ul>
     *
     * @param date
     *     対象年月
     * @return 対象年月
     */
    private LocalDate getDate(String date) {
        if (StringUtil.isEmpty(date)) {
            return DateTimeUtil.toLocalDate(DateTimeUtil.getSysDate());
        }
        return DateTimeUtil.toLocalDate(date + "01", YYYYMMDD_NOSEP_STRICT);
    }

    /**
     * 月別件数をグラフ表示用に変換する。
     *
     * @param rows
     *     月別件数
     * @return グラフの系列
     */
    private List<RegGraph> graph(List<CompositeMonthlyRegData> rows) {
        return rows.stream().map(row -> {
            RegGraph graph = new RegGraph();
            BeanUtil.copy(row, graph);
            return graph;
        }).collect(Collectors.toList());
    }
}
