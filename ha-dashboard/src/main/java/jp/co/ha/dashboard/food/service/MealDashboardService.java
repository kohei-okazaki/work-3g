package jp.co.ha.dashboard.food.service;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpSession;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.business.food.service.FoodReferenceService;
import jp.co.ha.business.food.service.MealService;
import jp.co.ha.dashboard.food.form.MealForm;
import jp.co.ha.dashboard.food.form.MealForm.Row;
import jp.co.ha.dashboard.food.form.NutritionPeriod;

/**
 * 本人の下書きと履歴の表示条件を管理し、食事の確定は共通業務へ委ねる。
 *
 * @version 1.0.0
 */
@Service
public class MealDashboardService {

    /** セッション内で保持する最後の下書き */
    private static final String DRAFT = MealDashboardService.class.getName() + ".draft";
    /** 一時的な障害の案内 */
    private static final String RETRY = "食事情報を処理できませんでした。時間をおいて再度お試しください。";
    /** 画面に並べる食事区分 */
    private static final Map<String, String> TYPES = Map.of("BREAKFAST", "朝食", "LUNCH", "昼食",
            "DINNER", "夕食", "SNACK", "間食");

    /** 記録の確定・履歴照会 */
    private final MealService mealService;
    /** 現在の食品の選択 */
    private final FoodReferenceService foodReferenceService;

    /**
     * 本人の食事と現在の食品の処理を受け取る。
     *
     * @param mealService
     *     本人の食事と食品を扱う共通業務
     * @param foodReferenceService
     *     食品の照会と重量換算
     */
    MealDashboardService(MealService mealService, FoodReferenceService foodReferenceService) {
        this.mealService = mealService;
        this.foodReferenceService = foodReferenceService;
    }

    /**
     * 入力を他のタブや利用者の操作から分け、確認済みの値だけを保存に使う。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param id
     *     画面ごとに発行する照合用ID
     * @param form
     *     編集中のフォーム
     * @param confirmed
     *     確認済みの入力。未確認ならnull
     * @version 1.0.0
     */
    private record Draft(long seqUserId, String id, MealForm form, Input confirmed) implements Serializable {

        /**
         * セッションの文字列表現には入力値や識別子を含めない。
         *
         * @return 下書きの種類
         */
        @Override
        public String toString() {
            return "MealDraft";
        }
    }

    /**
     * 本人の食事を指定の期間・区分で読み、削除で空になった末尾ページを戻す。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param params
     *     画面の入力
     * @param model
     *     画面表示用データ
     */
    public void history(long seqUserId, Map<String, String> params, Model model) {
        common(model);
        model.addAttribute("origin", NutritionPeriod.parse(params.get("nutrition")));
        String from = params.getOrDefault("from", params.getOrDefault("date", today()));
        String to = params.getOrDefault("to", from);
        String type = params.getOrDefault("type", "");
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("type", type);
        try {
            int page = Integer.parseInt(params.getOrDefault("page", "0"));
            var history = mealService.history(seqUserId, LocalDate.parse(from), LocalDate.parse(to),
                    type.isEmpty() ? null : type, page);
            if (page > 0 && history.items().isEmpty() && model.containsAttribute("deleted")) {
                history = mealService.history(seqUserId, LocalDate.parse(from), LocalDate.parse(to),
                        type.isEmpty() ? null : type, page - 1);
            }
            model.addAttribute("history", history);
        } catch (DateTimeParseException | NumberFormatException | FoodSelectionException e) {
            model.addAttribute("problem", "当日までの366日以内の期間と食事区分を確認してください。");
        } catch (DataAccessException | TransactionException e) {
            model.addAttribute("problem", RETRY);
        }
    }

    /**
     * 新規・本人の履歴・本人の下書きから入力を開始する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @param model
     *     画面表示用データ
     */
    public void input(long seqUserId, Map<String, String> params, HttpSession session, Model model) {
        common(model);
        try {
            var form = params.containsKey("draft") ? draft(seqUserId, params, session).form() : start(seqUserId, params);
            render(seqUserId, form, false, session, model);
        } catch (FoodSelectionException | NumberFormatException | DateTimeParseException e) {
            model.addAttribute("problem", "対象の食事を開けません。履歴から操作し直してください。");
        } catch (DataAccessException | TransactionException e) {
            model.addAttribute("problem", RETRY);
        }
    }

    /**
     * 食品検索の往復、明細操作、よく利用する食品の変更と確認を扱う。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param action
     *     選択した操作
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @param model
     *     画面表示用データ
     * @return 検索へ進む場合だけ遷移先
     */
    public String edit(long seqUserId, String action, Map<String, String> params, HttpSession session, Model model) {
        MealForm form = null;
        try {
            boolean pick = "pick".equals(action);
            form = pick && !params.containsKey("draft")
                    ? start(seqUserId, Map.of("nutrition", params.getOrDefault("nutrition", "")))
                    : draft(seqUserId, params, session).form();
            if (!pick) {
                form = entered(form, params);
            }
            if ("search".equals(action)) {
                return "/foods?draft=" + keep(seqUserId, session, form, null);
            }
            form = change(seqUserId, form, action, params, model);
        } catch (FoodSelectionException | NumberFormatException | IndexOutOfBoundsException e) {
            model.addAttribute("problem", message(e));
        } catch (DataAccessException | TransactionException e) {
            model.addAttribute("problem", RETRY);
        }
        common(model);
        if (form != null) {
            render(seqUserId, form, "confirm".equals(action), session, model);
        }
        return null;
    }

    /**
     * セッション内の確認済み入力だけを確定する。失敗した場合は入力に戻す。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @param flash
     *     画面間の案内
     * @return 栄養管理、本人の履歴または再確認先
     */
    public String save(long seqUserId, Map<String, String> params, HttpSession session, RedirectAttributes flash) {
        Draft draft;
        try {
            draft = draft(seqUserId, params, session);
            if (draft.confirmed() == null) {
                throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
            }
        } catch (FoodSelectionException e) {
            flash.addFlashAttribute("problem", message(e));
            return "/meals";
        }
        var form = draft.form();
        try {
            if (form.mealId() == null) {
                mealService.create(seqUserId, draft.confirmed());
            } else {
                mealService.update(seqUserId, form.mealId(), form.revision(), draft.confirmed());
            }
            session.removeAttribute(DRAFT);
            flash.addFlashAttribute("notice", "食事を保存しました。");
            return form.mealId() == null && "/meals".equals(form.back())
                    ? "/meals?date=" + draft.confirmed().date() : form.back();
        } catch (FoodSelectionException | DataAccessException | TransactionException e) {
            flash.addFlashAttribute("problem", message(e));
            return "/meals/input?draft=" + keep(seqUserId, session, form, null);
        }
    }

    /**
     * 削除後は同じ期間と区分を再取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param params
     *     画面の入力
     * @param flash
     *     画面間の案内
     * @return 履歴の復帰先
     */
    public String delete(long seqUserId, Map<String, String> params, RedirectAttributes flash) {
        try {
            String redirect = back(params);
            mealService.delete(seqUserId, Long.parseLong(params.get("mealId")), Long.parseLong(params.get("revision")));
            flash.addFlashAttribute("deleted", true);
            flash.addFlashAttribute("notice", "食事を削除しました。");
            return redirect;
        } catch (FoodSelectionException | NumberFormatException | DateTimeParseException
                | DataAccessException | TransactionException e) {
            flash.addFlashAttribute("problem", message(e));
            return "/meals";
        }
    }

    /**
     * 元の食事を上書きする編集と、別の食事にする再利用を分ける。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param params
     *     画面の入力
     * @return 初期値
     */
    private MealForm start(long seqUserId, Map<String, String> params) {
        if (params.containsKey("edit")) {
            var meal = mealService.detail(seqUserId, Long.parseLong(params.get("edit")));
            var rows = meal.items().stream().map(item -> row(item.detailId(), item.food(),
                    item.weightG().toPlainString(), null)).toList();
            return new MealForm(meal.mealId(), meal.revision(), meal.date().toString(), meal.mealType(),
                    meal.memo(), rows, back(params), 0);
        }
        var origin = NutritionPeriod.parse(params.get("nutrition"));
        String destination = origin == null ? "/meals" : origin.path();
        if (params.containsKey("reuse")) {
            long id = Long.parseLong(params.get("reuse"));
            var draft = mealService.reuseToday(seqUserId, id);
            var rows = new ArrayList<Row>();
            for (var candidate : draft.items()) {
                String previous = candidate.previousName() + " "
                        + (candidate.previousEnergy() == null ? "" : candidate.previousEnergy().display());
                String weight = candidate.weightG().toPlainString();
                rows.add(candidate.available() ? row(null, candidate.food(), weight, previous)
                        : new Row(null, candidate.foodNo(), null, candidate.previousName(),
                                null, weight, previous, false));
            }
            return new MealForm(null, null, draft.date().toString(), draft.mealType(), "", rows, destination, 0);
        }
        String date = params.getOrDefault("date", origin == null ? today() : origin.date().toString());
        return new MealForm(null, null, date, "BREAKFAST", "", List.of(), destination, 0);
    }

    /**
     * ブラウザーから受け取る変更を日付・区分・メモと各行の重量に限定する。
     *
     * @param form
     *     直前の入力
     * @param params
     *     画面の入力
     * @return 変更後の入力
     */
    private MealForm entered(MealForm form, Map<String, String> params) {
        var rows = new ArrayList<Row>();
        for (var row : form.rows()) {
            rows.add(row.withWeight(params.getOrDefault("weight" + rows.size(), row.weight())));
        }
        return new MealForm(form.mealId(), form.revision(), params.getOrDefault("date", form.date()),
                params.getOrDefault("mealType", form.mealType()), params.getOrDefault("memo", form.memo()),
                rows, form.back(), form.favoritePage());
    }

    /**
     * 入力中の明細をサーバーで保持した並びで操作する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param form
     *     入力内容
     * @param action
     *     操作名
     * @param params
     *     画面の入力
     * @param model
     *     画面表示用データ
     * @return 操作後の入力
     * @throws FoodSelectionException
     *     操作または対象が無効な場合
     */
    private MealForm change(long seqUserId, MealForm form, String action, Map<String, String> params, Model model) {
        var rows = new ArrayList<>(form.rows());
        int index = Integer.parseInt(params.getOrDefault("index", "0"));
        int page = form.favoritePage();
        switch (action) {
            case "pick", "add" -> {
                if (rows.size() >= 30) {
                    model.addAttribute("problem", "1食に追加できる食品は30件までです。");
                    return form;
                }
                var weight = new BigDecimal(params.getOrDefault("weight_g", "100"));
                var serving = "pick".equals(action)
                        ? foodReferenceService.selected(params.get("food_no"), params.get("selection_hash"), weight)
                        : foodReferenceService.serving(params.get("food_no"), weight);
                rows.add(row(null, serving.food(), serving.weightG().toPlainString(), null));
            }
            case "remove" -> rows.remove(index);
            case "up" -> Collections.swap(rows, index, index - 1);
            case "down" -> Collections.swap(rows, index, index + 1);
            case "favorite" -> {
                var row = rows.get(index);
                mealService.register(seqUserId, row.foodNo());
                model.addAttribute("notice", "よく利用する食品に登録しました。");
                page = 0;
            }
            case "unregister" -> {
                mealService.unregister(seqUserId, params.get("food_no"));
                model.addAttribute("notice", "よく利用する食品から解除しました。");
                page = 0;
            }
            case "favorites" -> page = Math.max(0, index);
            case "confirm", "calculate" -> {
                return form;
            }
            default -> throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
        }
        return new MealForm(form.mealId(), form.revision(), form.date(), form.mealType(), form.memo(),
                rows, form.back(), page);
    }

    /**
     * 重量や食品が無効な場合は確定させず、修正できる状態で明細を表示する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param form
     *     編集中の内容
     * @param confirm
     *     確認画面へ進むか
     * @param session
     *     ログインセッション
     * @param model
     *     画面表示用データ
     */
    private void render(long seqUserId, MealForm form, boolean confirm, HttpSession session, Model model) {
        Input confirmed = null;
        try {
            var input = validate(form, confirm, model);
            if (input != null) {
                var preview = mealService.preview(seqUserId, form.mealId(), form.revision(), input);
                model.addAttribute("preview", preview);
                if (confirm && !model.containsAttribute("problem")) {
                    confirmed = input;
                }
            }
        } catch (FoodSelectionException e) {
            model.addAttribute("problem", message(e));
            if (e.reason() == FoodSelectionException.Reason.FOOD_CHANGED) {
                form = refresh(seqUserId, form, model);
            }
        } catch (DataAccessException | TransactionException e) {
            model.addAttribute("problem", RETRY);
        }
        model.addAttribute("draft", keep(seqUserId, session, form, confirmed));
        model.addAttribute("form", form);
        model.addAttribute("confirm", confirmed != null);
        if (confirmed == null) {
            try {
                model.addAttribute("favorites", mealService.favorites(seqUserId, form.favoritePage()));
            } catch (FoodSelectionException | DataAccessException | TransactionException e) {
                model.addAttribute("favoriteProblem", message(e));
            }
        }
    }

    /**
     * 新規選択分を現在のマスタに引き直し、廃止分を利用者が外すまで保持する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param form
     *     切替前の入力
     * @param model
     *     画面表示用データ
     * @return 再確認する入力
     */
    private MealForm refresh(long seqUserId, MealForm form, Model model) {
        try {
            var rows = new ArrayList<Row>();
            for (var item : form.rows()) {
                if (item.detailId() != null) {
                    rows.add(item);
                    continue;
                }
                var food = foodReferenceService.findCurrent(item.foodNo());
                String previous = item.foodName();
                rows.add(food.map(detail -> new Row(null, item.foodNo(), detail.food().selectionHash(),
                        detail.food().foodName(), detail.food().cookingState(), item.weight(), previous, true))
                        .orElseGet(() -> new Row(null, item.foodNo(), null, item.foodName(),
                                item.cookingState(), item.weight(), previous, false)));
            }
            var updated = new MealForm(form.mealId(), form.revision(), form.date(), form.mealType(),
                    form.memo(), rows, form.back(), form.favoritePage());
            var input = validate(updated, false, model);
            if (input != null) {
                model.addAttribute("preview", mealService.preview(seqUserId, form.mealId(), form.revision(), input));
            }
            return updated;
        } catch (FoodSelectionException | DataAccessException | TransactionException e) {
            model.addAttribute("problem", message(e));
            return form;
        }
    }

    /**
     * 項目ごとに入力エラーを記録し、正常な場合だけ確認用に型を変換する。
     *
     * @param form
     *     入力内容
     * @param confirm
     *     確定へ進むか
     * @param model
     *     画面表示用データ
     * @return 確認可能な入力。不備があればnull
     */
    private Input validate(MealForm form, boolean confirm, Model model) {
        var errors = new LinkedHashMap<String, String>();
        LocalDate date = null;
        try {
            date = LocalDate.parse(form.date());
        } catch (DateTimeParseException e) {
            errors.put("date", "実在する日付を指定してください。");
        }
        if (!MealService.validDate(date)) {
            errors.putIfAbsent("date", "1001年1月1日から今日までの日付を指定してください。");
        }
        if (!TYPES.containsKey(form.mealType())) {
            errors.put("type", "食事区分を選んでください。");
        }
        if (form.memo() != null && form.memo().codePointCount(0, form.memo().length()) > 500) {
            errors.put("memo", "メモは500文字以内で入力してください。");
        }
        if (confirm && form.rows().isEmpty()) {
            errors.put("items", "食品を1件以上追加してください。");
        }
        var items = new ArrayList<Selection>();
        for (int i = 0; i < form.rows().size(); i++) {
            var row = form.rows().get(i);
            var grams = row.weight().matches("[0-9]{1,4}([.][0-9])?") ? new BigDecimal(row.weight()) : null;
            if (!row.available()) {
                errors.put("weight" + i, "廃止された食品です。明細から外して別の食品を選んでください。");
            } else if (!FoodReferenceService.validWeight(grams)) {
                errors.put("weight" + i, "0.1〜9,999.9 g の範囲で小数第1位まで入力してください。");
            } else {
                items.add(new Selection(row.detailId(), row.foodNo(), row.selectionHash(), grams));
            }
        }
        model.addAttribute("errors", errors);
        if (!errors.isEmpty() || items.isEmpty()) {
            return null;
        }
        String memo = "".equals(form.memo()) ? null : form.memo();
        return new Input(date, form.mealType(), memo, items);
    }

    /**
     * 選択した食品を入力行にする。
     *
     * @param detailId
     *     更新対象の明細ID。追加分はnull
     * @param food
     *     食品の表示情報
     * @param weight
     *     重量文字列
     * @param previous
     *     元の食品の説明
     * @return 食品の行
     */
    private Row row(Long detailId, Food food, String weight, String previous) {
        return new Row(detailId, food.foodNo(), food.selectionHash(), food.foodName(), food.cookingState(),
                weight, previous, true);
    }

    /**
     * 現在の画面と本人に結び付いた入力だけを復元する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param params
     *     画面の入力
     * @param session
     *     ログインセッション
     * @return 本人の入力
     * @throws FoodSelectionException
     *     本人の最新の下書きと一致しない場合
     */
    private Draft draft(long seqUserId, Map<String, String> params, HttpSession session) {
        if (session.getAttribute(DRAFT) instanceof Draft draft && draft.seqUserId() == seqUserId
                && draft.id().equals(params.get("draft"))) {
            return draft;
        }
        throw new FoodSelectionException(FoodSelectionException.Reason.INVALID);
    }

    /**
     * 再表示のたびに前画面の識別子を失効させる。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param session
     *     ログインセッション
     * @param form
     *     入力内容
     * @param confirmed
     *     確定可能な値。修正中はnull
     * @return 新しい照合用ID
     */
    private String keep(long seqUserId, HttpSession session, MealForm form, Input confirmed) {
        String id = UUID.randomUUID().toString();
        session.setAttribute(DRAFT, new Draft(seqUserId, id, form, confirmed));
        return id;
    }

    /**
     * 外部URLを受け付けず、検索条件だけから履歴の復帰先を作る。
     *
     * @param params
     *     画面の入力
     * @return 履歴のパス
     */
    private String back(Map<String, String> params) {
        var origin = NutritionPeriod.parse(params.get("nutrition"));
        var builder = UriComponentsBuilder.fromPath("/meals")
                .queryParam("from", LocalDate.parse(params.getOrDefault("from", today())))
                .queryParam("to", LocalDate.parse(params.getOrDefault("to", today())))
                .queryParam("type", params.getOrDefault("type", ""))
                .queryParam("page", Integer.parseInt(params.getOrDefault("page", "0")));
        if (origin != null) {
            builder.queryParam("nutrition", origin.value());
        }
        return builder.build().encode().toUriString();
    }

    /**
     * 日付と食事区分の表示を両画面で揃える。
     *
     * @param model
     *     画面表示用データ
     */
    private void common(Model model) {
        model.addAttribute("today", today());
        model.addAttribute("types", TYPES);
        model.addAttribute("typeOrder", List.of("BREAKFAST", "LUNCH", "DINNER", "SNACK"));
    }

    /**
     * 日本時間の当日を返す。
     *
     * @return 入力欄の日付
     */
    private String today() {
        return LocalDate.now(ZoneId.of("Asia/Tokyo")).toString();
    }

    /**
     * 障害時に利用者の入力や例外の内容を表示しない。
     *
     * @param failure
     *     処理を止めた理由
     * @return 再操作の案内
     */
    private String message(Exception failure) {
        if (failure instanceof DataAccessException || failure instanceof TransactionException) {
            return RETRY;
        }
        if (failure instanceof FoodSelectionException selection) {
            return switch (selection.reason()) {
                case NO_MASTER -> "食品成分表が未登録です。取込後にご利用ください。";
                case FOOD_CHANGED -> "選択した食品が更新されました。食品と成分を再確認してください。";
                case STALE_MEAL -> "別の画面で更新されています。食事履歴から開き直してください。";
                case INVALID -> "対象の食品や食事を確認し、操作し直してください。";
            };
        }
        return "入力した日付や重量を確認してください。";
    }
}
