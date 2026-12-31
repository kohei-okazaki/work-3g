package jp.co.ha.dashboard.aihealth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisHistoryService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService;
import jp.co.ha.business.aihealth.service.AiHealthConsentService;
import jp.co.ha.business.aihealth.service.AiHealthRetention;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.PagingViewFactory;
import jp.co.ha.dashboard.aihealth.form.AiHealthRunForm;
import jp.co.ha.dashboard.aihealth.form.AiHealthSettingsForm;

/**
 * AI健康分析の表示項目と実行後の案内を組み立てる。照会では新規生成しない。
 *
 * @version 1.0.0
 */
@Service
public class AiHealthDashboardService {

    /** 本人・回答・例外の内容を含めず障害の発生だけを記録する */
    private static final Logger logger = LoggerFactory.getLogger(AiHealthDashboardService.class);
    /** 結果が確定していない送信への案内 */
    private static final String UNKNOWN = "通信タイムアウトなどで処理結果を確認できません。再送せず、時間をおいて履歴を確認してください。";
    /** 一覧と件数を取得する本人照会 */
    private final AiHealthAnalysisHistoryService historyService;
    /** 同意文面と定期設定 */
    private final AiHealthConsentService consentService;
    /** 手動・定期の共通実行 */
    private final AiHealthAnalysisService analysisService;
    /** 結果と利用明細の保持設定 */
    private final AiHealthRetention retention;
    /** 表示に必要な生成可否とサンプル区分 */
    private final Environment environment;
    /** 受付と同じ基準の時計 */
    private final Clock clock;

    /**
     * 表示処理の依存先を受け取る。
     *
     * @param historyService
     *     本人の結果と処理状態
     * @param consentService
     *     利用設定
     * @param analysisService
     *     分析実行
     * @param retention
     *     保持期間
     * @param environment
     *     環境別の生成設定
     * @param clock
     *     業務時計
     */
    AiHealthDashboardService(AiHealthAnalysisHistoryService historyService, AiHealthConsentService consentService,
            AiHealthAnalysisService analysisService, AiHealthRetention retention, Environment environment, Clock clock) {
        this.historyService = historyService;
        this.consentService = consentService;
        this.analysisService = analysisService;
        this.retention = retention;
        this.environment = environment;
        this.clock = clock;
    }

    /**
     * TOPでは停止後の自動表示を抑止し、取得障害をこの欄に限定する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param model
     *     表示先
     */
    public void overview(long seqUserId, Model model) {
        try {
            var consent = consentService.find(seqUserId);
            model.addAttribute("aiActive", consent.active());
            if (consent.active()) {
                historyService.latestReport(seqUserId, null).ifPresent(report -> {
                    model.addAttribute("aiLatest", report.item());
                    model.addAttribute("aiProposals", report.advice().recommendations());
                });
            }
        } catch (RuntimeException _) {
            logger.warn("event=ai_health_overview result=unavailable");
            model.addAttribute("aiUnavailable", true);
        }
    }

    /**
     * 対象期間と選択した区分の最新結果を分けて表示する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param days
     *     選択した日数
     * @param model
     *     表示先
     */
    public void index(long seqUserId, String days, Model model) {
        boolean monthly = "30".equals(days);
        if (!monthly && !"7".equals(days)) {
            model.addAttribute("problem", "週間または月間を選んでください。");
        }
        model.addAttribute("period", AiHealthAnalysisPeriod.manual(monthly ? 30 : 7, clock));
        settings(seqUserId, model);
        historyService.latestReport(seqUserId, monthly ? "MONTHLY" : "WEEKLY")
                .ifPresent(report -> model.addAttribute("report", report));
    }

    /**
     * 明示的な実行だけを受け付け、再表示に回答本文を持ち越さない。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param form
     *     確認済みの分析条件
     * @param flash
     *     再表示時の案内
     * @return 状態確認先または選択した期間の再表示先
     */
    public String run(long seqUserId, AiHealthRunForm form, RedirectAttributes flash) {
        String index = "redirect:/ai-health?days=" + form.days();
        try {
            var result = analysisService.manual(seqUserId, form.days(), form.end(), form.generation());
            if ("SUCCESS".equals(result.status())) {
                flash.addFlashAttribute("notice", result.reused()
                        ? "同じ期間・記録の分析結果を再利用しました。" : "分析が完了しました。");
            } else if (result.analysisId() != null
                    && ("PROCESSING".equals(result.status()) || "UNKNOWN".equals(result.status()))) {
                return "redirect:/ai-health/history/" + result.analysisId();
            } else {
                flash.addFlashAttribute("problem", message(result.status(), result.errorCode()));
            }
        } catch (RuntimeException _) {
            // 保存だけに失敗した場合も送信済みの可能性がある。
            logger.warn("event=ai_health_run result=unknown");
            flash.addFlashAttribute("problem", UNKNOWN);
        }
        return index;
    }

    /**
     * 対象末日の範囲と区分をDB検索に渡し、ページ移動時も維持する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param params
     *     検索条件と0始まりのページ番号
     * @param model
     *     表示先
     */
    public void history(long seqUserId, Map<String, String> params, Model model) {
        String type = params.getOrDefault("type", "");
        String from = params.getOrDefault("from", "");
        String to = params.getOrDefault("to", "");
        model.addAttribute("type", type);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        try {
            var start = from.isEmpty() ? null : LocalDate.parse(from);
            var end = to.isEmpty() ? null : LocalDate.parse(to);
            int page = Integer.parseInt(params.getOrDefault("page", "0"));
            if (start != null && (start.getYear() < 1001 || start.getYear() > 9999)
                    || end != null && (end.getYear() < 1001 || end.getYear() > 9999)) {
                throw new IllegalArgumentException("検索範囲外です");
            }
            var history = historyService.history(seqUserId, type.isEmpty() ? null : type, start, end, page);
            String path = UriComponentsBuilder.fromPath("/ai-health/history").queryParam("type", type)
                    .queryParam("from", from).queryParam("to", to).queryParam("page").toUriString();
            model.addAttribute("items", history.items());
            model.addAttribute("paging", PagingViewFactory.getPageView(
                    PagingViewFactory.getPageable(page, AiHealthAnalysisHistoryService.PAGE_SIZE), path, history.total()));
        } catch (DateTimeParseException | IllegalArgumentException _) {
            model.addAttribute("problem", "分析区分、対象期間の末日とページ指定を確認してください。開始日は終了日以前にしてください。");
        }
    }

    /**
     * 成功時は再照合した結果を、未確定時は状態の案内だけを返す。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param analysisId
     *     分析ID
     * @param model
     *     表示先
     */
    public void detail(long seqUserId, long analysisId, Model model) {
        var report = historyService.report(seqUserId, analysisId);
        if (report.isPresent()) {
            model.addAttribute("report", report.get());
            return;
        }
        historyService.state(seqUserId, analysisId).filter(state -> !"SUCCESS".equals(state.status()))
                .ifPresentOrElse(state -> {
                    model.addAttribute("problem", message(state.status(), state.errorCode()));
                    model.addAttribute("pending", "PROCESSING".equals(state.status()) || "UNKNOWN".equals(state.status()));
                }, () -> model.addAttribute("problem", "指定された分析結果は表示できません。"));
    }

    /**
     * 生成が停止中でも利用停止の操作と履歴照会を可能にする。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param model
     *     表示先
     */
    public void settings(long seqUserId, Model model) {
        model.addAttribute("consent", consentService.find(seqUserId));
        model.addAttribute("retention", retention);
        model.addAttribute("sample", environment.getProperty("aws.bedrock.stubflag", Boolean.class, false));
        model.addAttribute("enabled", environment.getProperty("aws.bedrock.enabled", Boolean.class, false));
    }

    /**
     * 未選択の同意を拒否し、同意と定期の操作を別々に確定する。
     *
     * @param seqUserId
     *     認証された本人のID
     * @param form
     *     変更内容
     * @param flash
     *     再表示時の案内
     */
    public void change(long seqUserId, AiHealthSettingsForm form, RedirectAttributes flash) {
        try {
            switch (form.operation()) {
            case "agree" -> {
                if (!Boolean.TRUE.equals(form.agreed())) {
                    flash.addFlashAttribute("problem", "利用するには説明を読み、同意欄にチェックしてください。");
                    return;
                }
                consentService.agree(seqUserId, form.version(), form.generation());
            }
            case "stop" -> consentService.stop(seqUserId, form.generation());
            case "enable", "disable" -> {
                if (form.scheduleGeneration() == null) {
                    throw new IllegalStateException("定期設定が不明です");
                }
                consentService.changeSchedule(seqUserId, form.generation(), form.scheduleGeneration(),
                        "enable".equals(form.operation()));
            }
            default -> throw new IllegalStateException("設定の操作が不明です");
            }
            flash.addFlashAttribute("notice", "AI利用設定を更新しました。");
        } catch (IllegalStateException _) {
            flash.addFlashAttribute("problem", "設定を変更できませんでした。現在の同意内容と設定を確認してください。");
        }
    }

    /**
     * 外部サービスの応答や例外の原文を使わず、次の操作を案内する。
     *
     * @param status
     *     実行状態
     * @param code
     *     見送り・失敗の区分
     * @return 画面に表示する案内
     */
    private String message(String status, String code) {
        if ("PROCESSING".equals(status) || "BUSY".equals(code)) {
            return "分析を処理中です。再送せず、しばらくしてから結果を確認してください。";
        }
        if ("UNKNOWN".equals(status) || "RESULT_UNKNOWN".equals(code)) {
            return UNKNOWN;
        }
        return switch (code) {
        case "INSUFFICIENT_DATA" -> "分析には期間内の健康情報が1日以上必要です。健康情報を登録してください。";
        case "DAILY_LIMIT" -> "本日の利用上限に達しました。日本時間の翌日以降に確認してください。";
        case "MONTHLY_BUDGET" -> "今月の予算上限に達しました。日本時間の翌月以降に確認してください。";
        case "RESERVATION_REJECTED" -> "利用枠を確保できませんでした。時間をおいて確認してください。";
        case "DISABLED", "CONSENT_CHANGED", "NOT_AUTHORIZED", "CANCELLED" -> "現在は分析を実行できません。利用設定を確認してください。";
        case "INVALIDATED", "INPUT_CHANGED", "PERIOD_CHANGED" -> "記録や期間、設定が変わりました。対象を確認してください。";
        case "INVALID_FORMAT", "INVALID_CONTENT", "INCOMPLETE" -> "AIの回答を検証できなかったため、結果を表示できません。";
        case "COMMUNICATION_FAILED" -> "AIサービスと通信できませんでした。保存済みの結果は履歴から確認できます。";
        case null, default -> "分析結果を表示できません。記録は引き続き確認できます。";
        };
    }
}
