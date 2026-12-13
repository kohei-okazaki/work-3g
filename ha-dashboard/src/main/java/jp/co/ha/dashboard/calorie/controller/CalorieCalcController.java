package jp.co.ha.dashboard.calorie.controller;

import static jp.co.ha.dashboard.view.DashboardView.CALORIE_CALC;

import java.util.Optional;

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

import jp.co.ha.business.component.CalorieApiComponent;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.dto.CalorieCalcParam;
import jp.co.ha.business.dto.CalorieCalcResult;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.login.auth.DashboardAuthInfo;
import jp.co.ha.db.entity.User;

/**
 * 健康管理_カロリー計算画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("caloriecalc")
public class CalorieCalcController implements BaseWebController {

    /** 測定値や活動量の入力をカロリー計算 API に渡すコンポーネント */
    private final CalorieApiComponent calorieCalcComponent;
    /** 利用者の性別を取得し、生年月日から年齢を算出するコンポーネント */
    private final UserComponent userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param calorieCalcComponent
     *     測定値や活動量の入力をカロリー計算 API に渡すコンポーネント
     * @param userComponent
     *     利用者の性別を取得し、生年月日から年齢を算出するコンポーネント
     */
    CalorieCalcController(CalorieApiComponent calorieCalcComponent, UserComponent userComponent) {
        this.calorieCalcComponent = calorieCalcComponent;
        this.userComponent = userComponent;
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

        CalorieCalcForm form = new CalorieCalcForm();

        Long seqUserId = DashboardAuthInfo.requireUserId(request);
        Optional<User> user = userComponent.findById(seqUserId);

        form.setAge(userComponent.getAge(user.get().getBirthDate()));
        form.setGender(user.get().getGenderType().toString());

        return form;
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

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        Optional<User> user = userComponent.findById(seqUserId);

        CalorieCalcParam param = new CalorieCalcParam(form.getAge(),
                GenderType.of(user.get().getGenderType().intValue()), form.getHeight(),
                form.getWeight(), form.getLifeWorkMetabolism());

        CalorieCalcResult calcResult = calorieCalcComponent.calc(param);

        model.addAttribute("calcResult", calcResult);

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
