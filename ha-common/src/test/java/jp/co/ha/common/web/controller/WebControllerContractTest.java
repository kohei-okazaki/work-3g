package jp.co.ha.common.web.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.DirectFieldBindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.ValidateErrorCode;
import jp.co.ha.common.web.form.BaseForm;
import jp.co.ha.common.web.validator.BaseWebValidator;
import jp.co.ha.common.web.view.BaseView;
import jp.co.ha.common.web.view.BreadcrumbView;
import jp.co.ha.common.web.view.BreadcrumbView.Breadcrumb;

/**
 * MVC基底コントローラーの表示先・パンくず連携とフォーム検証の契約を検証する。
 *
 * @version 1.0.0
 */
public class WebControllerContractTest {

    /** 表示の解決時に、順序を維持したパンくずリストがモデルへ渡ることを確認する。 */
    @Test
    void addsBreadcrumbsAndResolvesRedirects() {
        Breadcrumb home = new Breadcrumb();
        home.setViewName("ホーム");
        home.setUrl("/");
        Breadcrumb current = new Breadcrumb();
        current.setViewName("詳細");
        current.setUrl("/health/details");
        current.setCurrent(true);

        BreadcrumbView breadcrumbView = new BreadcrumbView();
        breadcrumbView.addBreadcrumb(home);
        breadcrumbView.addBreadcrumb(current);
        BaseView view = new HealthView(breadcrumbView);
        BaseController controller = new BaseWebController() {
        };
        BaseWebController webController = (BaseWebController) controller;
        ExtendedModelMap model = new ExtendedModelMap();

        assertEquals("health/detail", webController.getView(view));
        assertEquals("health/detail", webController.getView(model, view));
        assertEquals(List.of(home, current), model.getAttribute("breadcrumbList"));
        assertFalse(home.isCurrent());
        assertTrue(current.isCurrent());
        assertEquals("redirect:/health/details", webController.redirectView(view));
    }

    /** 対応するフォームの入力不足を通知し、既存のエラーがある場合は追加検証を行わないことを確認する。 */
    @Test
    void validatesOnlySupportedFormsWithNoExistingErrors() {
        Validator validator = new HealthValidator();
        assertTrue(validator.supports(HealthForm.class));
        assertFalse(validator.supports(String.class));

        HealthForm form = new HealthForm();
        DirectFieldBindingResult errors = new DirectFieldBindingResult(form, "form");
        validator.validate(form, errors);
        assertEquals(1, errors.getErrorCount());
        assertEquals(ValidateErrorCode.REQUIRE.getOuterErrorCode(), errors.getFieldError("weight").getCode());

        validator.validate(form, errors);
        assertEquals(1, errors.getErrorCount());
    }

    /**
     * ウィザードの確認処理がフォーム検証を要求し、アプリケーション例外を呼び出し元に伝えられることを確認する。
     *
     * @throws NoSuchMethodException
     *     ウィザードの確認メソッドが定義されていない場合
     */
    @Test
    void declaresValidationAndFailureInWizardConfirmation() throws NoSuchMethodException {
        var confirm = BaseWizardController.class.getMethod("confirm", Model.class,
                BaseForm.class, BindingResult.class, HttpServletRequest.class);
        assertTrue(confirm.getParameters()[1].isAnnotationPresent(Valid.class));
        assertEquals(List.of(BaseException.class), List.of(confirm.getExceptionTypes()));
    }

    /**
     * 画面名、遷移先、パンくずの実際の適用を確認するためのビュー。
     *
     * @param breadcrumbView
     *     画面遷移時に表示するパンくず
     * @version 1.0.0
     */
    public record HealthView(BreadcrumbView breadcrumbView) implements BaseView {

        @Override
        public String getName() {
            return "health/detail";
        }

        @Override
        public String getRedirectPath() {
            return "/health/details";
        }

        @Override
        public BreadcrumbView getBreadcrumbView() {
            return breadcrumbView;
        }
    }

    /**
     * 入力値を直接読み取る検証用フォーム。
     *
     * @version 1.0.0
     */
    public static class HealthForm implements BaseForm {
        /** 未入力の場合にエラーを返す計測値。 */
        private String weight;
    }

    /**
     * 共通の必須値検証をフォームに適用する。
     *
     * @version 1.0.0
     */
    public static class HealthValidator extends BaseWebValidator<HealthForm> {

        @Override
        protected void validate(HealthForm form, Errors errors) {
            rejectIfEmpty(errors, "weight", "体重");
        }
    }
}
