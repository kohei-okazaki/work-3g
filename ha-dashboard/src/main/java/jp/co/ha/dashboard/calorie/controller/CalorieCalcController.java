package jp.co.ha.dashboard.calorie.controller;

import static jp.co.ha.dashboard.view.DashboardView.CALORIE_CALC;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.calorie.service.CalorieCalcService;
import jp.co.ha.dashboard.security.DashboardAuthInfo;

/**
 * 健康管理_カロリー計算画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("caloriecalc")
public class CalorieCalcController implements BaseWebController {

    /** カロリー計算フォームの処理 */
    private final CalorieCalcService calorieCalcService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param calorieCalcService
     *     カロリー計算フォームの処理
     */
    public CalorieCalcController(CalorieCalcService calorieCalcService) {
        this.calorieCalcService = calorieCalcService;
    }

    /**
     * Formを返す
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return 登録済みの利用者情報を初期値に反映したカロリー計算フォーム
     * @throws BusinessException
     *     年齢の算出に失敗したとき
     */
    @ModelAttribute("calorieCalcForm")
    public CalorieCalcForm setUpForm(HttpServletRequest request)
            throws BusinessException {
        return calorieCalcService.initial(DashboardAuthInfo.requireSeqUserId(request));
    }

    /**
     * カロリー計算前画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @return カロリー計算画面
     */
    @GetMapping("/index")
    public String index(Model model) {
        return getView(model, CALORIE_CALC);
    }

    /**
     * カロリー計算後画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param form
     *     年齢、性別、身長、体重などのカロリー計算条件
     * @param result
     *     入力フォームの検証結果
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return カロリー計算後画面
     * @throws BaseException
     *     カロリー計算 API の呼び出しまたは通信ログの処理に失敗した場合
     */
    @PostMapping("/index")
    public String calc(Model model, @Valid CalorieCalcForm form, BindingResult result,
            HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            return getView(model, CALORIE_CALC);
        }

        Long seqUserId = DashboardAuthInfo.requireSeqUserId(request);

        model.addAttribute("calcResult", calorieCalcService.calculate(seqUserId, form));
        return getView(model, CALORIE_CALC);
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("calorieCalcForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("age", "height", "weight", "lifeWorkMetabolism");
    }
}
