package jp.co.ha.dashboard.breathingcapacity.controller;

import static jp.co.ha.dashboard.view.DashboardView.BREATHING_CAPACITY_CALC;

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

import jp.co.ha.business.component.BreathingCapacityApiComponent;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.dto.BreathingCapacityParam;
import jp.co.ha.business.dto.BreathingCapacityResult;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.dashboard.login.auth.DashboardAuthInfo;
import jp.co.ha.db.entity.User;

/**
 * 健康管理_肺活量計算画面コントローラ
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("breathingcapacity")
public class BreathingCapacityController implements BaseWebController {

    /** 年齢、性別、身長をもとに肺活量を計算するコンポーネント */
    private final BreathingCapacityApiComponent component;
    /** 利用者の性別を取得し、生年月日から年齢を算出するコンポーネント */
    private final UserComponent userComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param component
     *     年齢、性別、身長をもとに肺活量を計算するコンポーネント
     * @param userComponent
     *     利用者の性別を取得し、生年月日から年齢を算出するコンポーネント
     */
    BreathingCapacityController(BreathingCapacityApiComponent component, UserComponent userComponent) {
        this.component = component;
        this.userComponent = userComponent;
    }

    /**
     * Formを返す
     *
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return 登録済みの利用者情報を初期値に反映した肺活量計算フォーム
     * @throws BusinessException
     *     年齢の算出に失敗したとき
     */
    @ModelAttribute("breathingCapacityForm")
    public BreathingCapacityForm setUpForm(HttpServletRequest request)
            throws BusinessException {
        BreathingCapacityForm form = new BreathingCapacityForm();

        Long seqUserId = DashboardAuthInfo.requireUserId(request);
        Optional<User> user = userComponent.findById(seqUserId);

        form.setAge(userComponent.getAge(user.get().getBirthDate()));
        form.setGender(user.get().getGenderType().toString());

        return form;
    }

    /**
     * 肺活量計算前画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @return 肺活量計算画面
     */
    @GetMapping("/index")
    public String index(Model model) {
        return getView(model, BREATHING_CAPACITY_CALC);
    }

    /**
     * 肺活量計算処理後画面
     *
     * @param model
     *     画面の表示に必要な属性を設定するモデル
     * @param form
     *     年齢、性別、身長の肺活量計算条件
     * @param result
     *     入力フォームの検証結果
     * @param request
     *     認証情報を取得する HTTP リクエスト
     * @return 肺活量計算画面
     * @throws BaseException
     *     肺活量計算 API の呼び出しまたは通信ログの処理に失敗した場合
     */
    @PostMapping("/index")
    public String calc(Model model, @Valid BreathingCapacityForm form,
            BindingResult result, HttpServletRequest request) throws BaseException {

        if (result.hasErrors()) {
            return getView(model, BREATHING_CAPACITY_CALC);
        }

        Long seqUserId = DashboardAuthInfo.requireUserId(request);

        Optional<User> user = userComponent.findById(seqUserId);

        BreathingCapacityParam param = new BreathingCapacityParam(form.getAge(),
                GenderType.of(user.get().getGenderType().intValue()), form.getHeight());

        BreathingCapacityResult calcResult = component.calc(param);

        model.addAttribute("calcResult", calcResult);

        return getView(model, BREATHING_CAPACITY_CALC);
    }

    /**
     * 画面で入力する項目だけをバインド対象にする。
     *
     * @param binder
     *     入力フォームのバインダー
     */
    @InitBinder("breathingCapacityForm")
    public void initBinder(WebDataBinder binder) {
        binder.setAllowedFields("age", "height");
    }
}
