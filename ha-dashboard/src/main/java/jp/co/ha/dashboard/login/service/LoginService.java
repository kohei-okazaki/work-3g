package jp.co.ha.dashboard.login.service;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.dto.BodyComposition;
import jp.co.ha.business.login.calculator.HealthAnalysisCalculator;
import jp.co.ha.business.login.dto.AnalysisPeriod;
import jp.co.ha.business.login.service.LoginOverviewService;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.dashboard.aihealth.service.AiHealthDashboardService;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoGraphModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoGraphService;
import jp.co.ha.dashboard.login.dto.RecentRecord;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * ログイン後の健康情報とグラフの表示。
 *
 * @version 1.0.0
 */
@Service
public class LoginService {

    /** 目標と登録状況の取得 */
    private final LoginOverviewService loginOverviewService;
    /** 健康情報グラフ */
    private final HealthInfoGraphService healthInfoGraphService;
    /** 本人の保存済み分析概要 */
    private final AiHealthDashboardService aiHealthDashboardService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param loginOverviewService
     *     目標と登録状況の取得
     * @param healthInfoGraphService
     *     健康情報グラフ
     * @param aiHealthDashboardService
     *     TOPの分析概要
     */
    LoginService(LoginOverviewService loginOverviewService,
            HealthInfoGraphService healthInfoGraphService, AiHealthDashboardService aiHealthDashboardService) {
        this.loginOverviewService = loginOverviewService;
        this.healthInfoGraphService = healthInfoGraphService;
        this.aiHealthDashboardService = aiHealthDashboardService;
    }

    /**
     * 登録状況を TOP 画面に設定する。
     *
     * @param seqUserId
     *     ユーザID
     * @param model
     *     表示先
     * @param preset
     *     分析期間の選択
     * @param from
     *     開始日
     * @param to
     *     終了日
     */
    public void populate(Long seqUserId, Model model, String preset, String from, String to) {
        var today = DateTimeUtil.getSysDate().toLocalDate();
        AnalysisPeriod period;
        try {
            period = AnalysisPeriod.resolve(preset, from, to, today);
        } catch (DateTimeParseException | IllegalArgumentException invalidPeriod) {
            model.addAttribute("periodError", "今日までの期間を開始日から順に、366日以内で指定してください。直近30日を表示しています。");
            preset = null;
            period = AnalysisPeriod.resolve(null, null, null, today);
        }
        model.addAttribute("period", period);
        model.addAttribute("preset", preset == null ? "30" : preset);
        model.addAttribute("maxDate", today);
        aiHealthDashboardService.overview(seqUserId, model);
        List<HealthInfo> history = loginOverviewService.graph(seqUserId);
        UserHealthGoal goal = loginOverviewService.goal(seqUserId);
        model.addAttribute("today", today
                .format(DateTimeFormatter.ofPattern("yyyy年M月d日（E）", Locale.JAPAN)));
        if (goal != null) {
            model.addAttribute("goalWeight", goal.getWeight());
            model.addAttribute("goalWeightText", weightText(goal.getWeight()));
            model.addAttribute("baseline", goal.getBaselineWeight());
        }
        model.addAttribute("compositionGoal", goal);
        model.addAttribute("recentRecords", recentRecords(history));
        if (history.isEmpty()) {
            model.addAttribute("latestHealthInfoNotExistMessage", "健康情報が未登録です。");
        } else {
            HealthInfo latest = history.getFirst();
            model.addAttribute("latest", latest);
            var previous = history.size() > 1 ? history.get(1) : new HealthInfo();
            var targets = goal == null ? new UserHealthGoal() : goal;
            var current = metrics(latest);
            model.addAttribute("currentComposition", current);
            model.addAttribute("previousComposition", metrics(previous));
            model.addAttribute("bodyFatPercentageAchieved", HealthAnalysisCalculator.achieved(
                    current.get("bodyFatPercentage"), targets.getBodyFatPercentage(), targets.getBaselineBodyFatPercentage()));
            model.addAttribute("muscleMassAchieved", HealthAnalysisCalculator.achieved(
                    current.get("muscleMass"), targets.getMuscleMass(), targets.getBaselineMuscleMass()));
            model.addAttribute("waistCircumferenceAchieved", HealthAnalysisCalculator.achieved(
                    current.get("waistCircumference"), targets.getWaistCircumference(), targets.getBaselineWaistCircumference()));
            model.addAttribute("bmiText", summary(latest.getBmi()));
            model.addAttribute("standardWeightText", summary(latest.getStandardWeight()));
            if (goal != null) {
                BigDecimal goalDiff = loginOverviewService.difference(goal.getWeight(), latest.getWeight());
                model.addAttribute("goalDiff", goalDiff);
                model.addAttribute("goalDiffText", signedWeight(goalDiff));
            }
            var analysis = loginOverviewService.analyze(seqUserId, period, latest, goal);
            model.addAttribute("analysis", analysis);
            model.addAttribute("weeklyChange", signedWeight(analysis.weeklyChange()));
            model.addAttribute("monthlyChange", signedWeight(analysis.monthlyChange()));
        }
        healthInfoGraphService.putGraph(model, () -> {
            var graph = new HealthInfoGraphModel();
            for (HealthInfo entry : history.reversed()) {
                graph.addHealthInfoRegDate(entry.getHealthInfoRegDate(), YYYYMMDDHHMMSS);
                graph.addWeight(entry.getWeight());
                graph.addComposition(new BodyComposition(entry.getBodyFatPercentage(),
                        entry.getMuscleMass(), entry.getWaistCircumference()).metrics(entry.getWeight()));
                graph.addBmi(entry.getBmi());
                graph.addStandardWeight(entry.getStandardWeight());
            }
            return graph;
        });
        if (loginOverviewService.needsNotice(seqUserId)) {
            model.addAttribute("needNotice", "Y");
        }
    }

    /**
     * 表示外の6件目も比較に使い、先頭5件までの体重と前回比を作る。
     *
     * @param history
     *     登録日時とIDの降順で取得したグラフ対象の記録
     * @return 最新の記録から並べた表示行
     */
    private List<RecentRecord> recentRecords(List<HealthInfo> history) {
        ArrayList<RecentRecord> rows = new ArrayList<>();
        for (int i = 0; i < Math.min(5, history.size()); i++) {
            HealthInfo entry = history.get(i);
            BigDecimal weight = entry.getWeight();
            String change = null;
            String status = null;
            if (i + 1 < history.size()) {
                BigDecimal previous = history.get(i + 1).getWeight();
                change = signedWeight(loginOverviewService.difference(weight, previous));
                status = loginOverviewService.status(weight, previous).getValue();
            }
            rows.add(new RecentRecord(entry.getHealthInfoRegDate(), weightText(weight), change, status));
        }
        return rows;
    }

    /**
     * 小数第1位と有効な桁を残した体重を返す。
     *
     * @param value
     *     体重または体重差
     * @return 指数表記を使わない表示値
     */
    private static String weightText(BigDecimal value) {
        return value.setScale(Math.max(1, value.stripTrailingZeros().scale())).toPlainString();
    }

    /**
     * 正の差にも符号を付ける。
     *
     * @param value
     *     丸め前の体重差。比較対象がなければnull
     * @return 符号付きの差。ゼロは符号なし
     */
    private static String signedWeight(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return (value.signum() > 0 ? "+" : "") + weightText(value);
    }

    /**
     * 要約用の数値を小数第1位までに丸める。
     *
     * @param value
     *     BMIまたは標準体重
     * @return 要約値または欠損を示すダッシュ
     */
    private static String summary(BigDecimal value) {
        return value == null ? "—" : value.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * 一つの登録に対応する体組成指標を取得する。
     *
     * @param row
     *     登録内容
     * @return 体組成の実測値と算出値
     */
    private static java.util.Map<String, BigDecimal> metrics(HealthInfo row) {
        return new BodyComposition(row.getBodyFatPercentage(), row.getMuscleMass(),
                row.getWaistCircumference()).metrics(row.getWeight());
    }
}
