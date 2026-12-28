package jp.co.ha.dashboard.food.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.NutritionSummary.Period;
import jp.co.ha.business.food.dto.NutritionSummary.Total;
import jp.co.ha.business.food.dto.NutritionTargets.Goals;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.business.food.service.NutritionService;
import jp.co.ha.dashboard.food.form.NutritionGoalForm;
import jp.co.ha.dashboard.food.form.NutritionPeriod;

/**
 * 共通業務の比較値を画面に渡し、目標の更新と再入力を管理する。
 *
 * @version 1.0.0
 */
@Service
public class NutritionDashboardService {

    /** 目標が設定できる三大栄養素 */
    private static final Set<String> MACROS = Set.of("PROT-", "FAT-", "CHOCDF-");
    /** すべての目標を解除する入力 */
    private static final Goals EMPTY = new Goals(null, null, null, null);
    /** 期間集計と適用開始日別の目標管理 */
    private final NutritionService nutritionService;

    /**
     * 画面と一般 API に共通の業務処理を受け取る。
     *
     * @param nutritionService
     *     本人の摂取量と目標
     */
    NutritionDashboardService(NutritionService nutritionService) {
        this.nutritionService = nutritionService;
    }

    /**
     * 数値表とグラフで共用する日別の比較結果。
     *
     * @param date
     *     履歴を開く日付
     * @param energy
     *     未登録日も含む収載エネルギー
     * @version 1.0.0
     */
    public record DailyEnergy(LocalDate date, Total energy) {
    }

    /**
     * 未登録日にも日目標を表示し、週・月は記録日だけの期間目標を表示する。
     *
     * @param seqUserId
     *     認証本人の一般利用者ID
     * @param params
     *     集計条件
     * @param model
     *     表示項目
     */
    public void summary(long seqUserId, Map<String, String> params, Model model) {
        var today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
        String date = params.getOrDefault("date", today.toString());
        String period = params.getOrDefault("period", "DAY");
        model.addAttribute("today", today);
        model.addAttribute("date", date);
        model.addAttribute("period", period);
        var selection = NutritionPeriod.parse(period + ":" + date);
        if (selection == null) {
            model.addAttribute("invalidPeriod", !Set.of("DAY", "WEEK", "MONTH").contains(period));
            model.addAttribute("problem", "日・週・月を選び、起点日は1001年1月1日から今日までの日付にしてください。");
            return;
        }
        model.addAttribute("nutrition", selection.value());
        try {
            var summary = nutritionService.summary(seqUserId, selection.period(), selection.date());
            var totals = selection.period() == Period.DAY ? summary.days().getFirst().totals() : summary.totals();
            model.addAttribute("summary", summary);
            model.addAttribute("energy", energy(totals));
            model.addAttribute("macros", totals.stream()
                    .filter(total -> MACROS.contains(total.code()) && "g".equals(total.unit())).toList());
            var daily = summary.days().stream().map(day -> new DailyEnergy(day.date(), energy(day.totals()))).toList();
            model.addAttribute("daily", daily);
            // 下限日を含む週には、食事履歴の検索範囲外の暦日も含まれる。
            model.addAttribute("historyFrom", daily.stream().map(DailyEnergy::date)
                    .filter(MealService::validDate).findFirst().orElseThrow());
        } catch (FoodSelectionException | DataAccessException | TransactionException e) {
            model.addAttribute("problem", "栄養情報を取得できませんでした。時間をおいて「表示する」で再試行してください。");
        }
    }

    /**
     * 現在の設定を取得する。再入力時には保存前の文字列を優先する。
     *
     * @param seqUserId
     *     認証本人の一般利用者ID
     * @param nutrition
     *     元の集計条件
     * @param model
     *     表示項目
     */
    public void goals(long seqUserId, String nutrition, Model model) {
        model.addAttribute("origin", NutritionPeriod.parse(nutrition));
        try {
            var targets = nutritionService.goals(seqUserId, null);
            model.addAttribute("effectiveFrom", targets.effectiveFrom());
            if (!model.containsAttribute("goalForm")) {
                model.addAttribute("goalForm", NutritionGoalForm.from(targets.goals()));
            }
        } catch (FoodSelectionException | DataAccessException | TransactionException e) {
            model.addAttribute("problem", "現在の目標を取得できませんでした。時間をおいて再試行してください。");
        }
    }

    /**
     * 不正入力と未確認の全解除は更新せず、入力を次の表示だけに引き継ぐ。
     *
     * @param seqUserId
     *     認証本人の一般利用者ID
     * @param form
     *     入力値
     * @param result
     *     項目ごとの入力検証結果
     * @param nutrition
     *     元の集計条件
     * @param clear
     *     全解除を確認済みの場合true
     * @param flash
     *     遷移後の表示
     * @return 再集計または再入力のパス
     */
    public String save(long seqUserId, NutritionGoalForm form, BindingResult result, String nutrition,
            boolean clear, RedirectAttributes flash) {
        var origin = NutritionPeriod.parse(nutrition);
        if (result.hasErrors()) {
            flash.addFlashAttribute(BindingResult.MODEL_KEY_PREFIX + "goalForm", result);
        } else if (EMPTY.equals(form.goals()) && !clear) {
            flash.addFlashAttribute("confirmClear", true);
        } else {
            try {
                nutritionService.saveGoals(seqUserId, form.goals());
                flash.addFlashAttribute("notice", "今日からの栄養摂取目標を更新しました。");
                return origin == null ? "/nutrition" : origin.path();
            } catch (FoodSelectionException | DataAccessException | TransactionException e) {
                flash.addFlashAttribute("problem", "目標を保存できませんでした。入力を確認して再度お試しください。");
            }
        }
        flash.addFlashAttribute("goalForm", form);
        return origin == null ? "/nutrition/goals" : "/nutrition/goals?nutrition=" + origin.value();
    }

    /**
     * 成分の取得順や別単位のエネルギーに依存せず、目標と比較する行を選ぶ。
     *
     * @param totals
     *     必須の主要6成分を含む合計
     * @return 摂取カロリー
     */
    private Total energy(List<Total> totals) {
        return totals.stream().filter(total -> "ENERC_KCAL".equals(total.code()) && "kcal".equals(total.unit()))
                .findFirst().orElseThrow();
    }
}
