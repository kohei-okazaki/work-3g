package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;

import jp.co.ha.business.component.BreathingCapacityApiComponent;
import jp.co.ha.business.component.CalorieApiComponent;
import jp.co.ha.business.component.NewsComponent;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.dto.BreathingCapacityParam;
import jp.co.ha.business.dto.BreathingCapacityResult;
import jp.co.ha.business.dto.CalorieCalcParam;
import jp.co.ha.business.dto.CalorieCalcResult;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.healthInfo.type.GenderType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.dashboard.breathingcapacity.controller.BreathingCapacityController;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.dashboard.calorie.controller.CalorieCalcController;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.healthinfo.controller.HealthInfoFileRegistController;
import jp.co.ha.dashboard.healthinfo.controller.HealthInfoReferenceController;
import jp.co.ha.dashboard.healthinfo.controller.HeathInfoRefDetailController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoFileForm;
import jp.co.ha.dashboard.inquiry.controller.InquiryController;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.controller.LoginController;
import jp.co.ha.dashboard.news.controller.NewsController;
import jp.co.ha.dashboard.user.controller.UserRecoveryController;
import jp.co.ha.dashboard.user.controller.UserRegistController;
import jp.co.ha.dashboard.user.controller.UserSettingController;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.db.entity.User;

/**
 * ダッシュボード画面のフォーム処理、セッション保持と表示モデルを検証する。
 *
 * @version 1.0.0
 */
public class DashboardControllerTest {

    /**
     * ログイン失敗のメッセージを一度だけ画面に表示することを確認する。
     */
    @Test
    void displaysTheLoginErrorOnce() {
        var request = new MockHttpServletRequest();
        request.setParameter("isLogout", "true");
        String errorKey = DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY;
        request.getSession().setAttribute(errorKey, "ログインに失敗しました");
        var model = new ExtendedModelMap();

        assertEquals("login/index", new LoginController().index(model, request));
        assertEquals("true", model.getAttribute("isLogout"));
        assertEquals("ログインに失敗しました", model.getAttribute("errorMessage"));
        assertNull(request.getSession().getAttribute(errorKey));
    }

    /**
     * 不正な計算フォームを再表示し、セッションを新規作成しないことを確認する。
     *
     * @throws BaseException
     *     フォーム処理に失敗した場合
     */
    @Test
    void redisplaysBothCalculationFormsWhenInvalid() throws BaseException {
        var request = new MockHttpServletRequest();
        var calorie = new CalorieCalcForm();
        var breathing = new BreathingCapacityForm();
        assertEquals("caloriecalc/index", new CalorieCalcController().calc(new ExtendedModelMap(),
                calorie, invalid(calorie, "calorieCalcForm"), request));
        assertEquals("breathingcapacity/index", new BreathingCapacityController().calc(
                new ExtendedModelMap(), breathing, invalid(breathing, "breathingCapacityForm"),
                request));
        assertNull(request.getSession(false));
    }

    /**
     * 両計算画面が登録済みの性別とフォームの計測値でリクエストを作ることを確認する。
     *
     * @throws BaseException
     *     計算処理に失敗した場合
     */
    @Test
    void submitsMeasurementsWithTheRegisteredGender() throws BaseException {
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute("seqUserId", 42L);
        var users = mock(UserComponent.class);
        var user = new User();
        user.setGenderType(1);
        when(users.findById(42L)).thenReturn(Optional.of(user));

        BigDecimal height = new BigDecimal("170.5");
        BigDecimal weight = new BigDecimal("62.5");
        BigDecimal activity = new BigDecimal("500");
        var calorie = new CalorieCalcForm();
        calorie.setAge(30);
        calorie.setGender("0");
        calorie.setHeight(height);
        calorie.setWeight(weight);
        calorie.setLifeWorkMetabolism(activity);
        var calorieComponent = mock(CalorieApiComponent.class);
        var calorieResult = new CalorieCalcResult(30, GenderType.FEMALE, height, weight,
                activity, new BigDecimal("1200"), new BigDecimal("1700"));
        when(calorieComponent.calc(new CalorieCalcParam(30, GenderType.FEMALE, height, weight,
                activity))).thenReturn(calorieResult);
        var calorieController = new CalorieCalcController();
        ReflectionTestUtils.setField(calorieController, "sessionComponent", new SessionComponent());
        ReflectionTestUtils.setField(calorieController, "userComponent", users);
        ReflectionTestUtils.setField(calorieController, "calorieCalcComponent", calorieComponent);

        var calorieModel = new ExtendedModelMap();
        assertEquals("caloriecalc/index", calorieController.calc(calorieModel, calorie,
                new BeanPropertyBindingResult(calorie, "calorieCalcForm"), request));
        assertSame(calorieResult, calorieModel.getAttribute("calcResult"));

        var breathing = new BreathingCapacityForm();
        breathing.setAge(30);
        breathing.setGender("0");
        breathing.setHeight(height);
        var breathingComponent = mock(BreathingCapacityApiComponent.class);
        var breathingResult = new BreathingCapacityResult(30, GenderType.FEMALE, height,
                new BigDecimal("3000"), new BigDecimal("90"));
        when(breathingComponent.calc(new BreathingCapacityParam(30, GenderType.FEMALE, height)))
                .thenReturn(breathingResult);
        var breathingController = new BreathingCapacityController();
        ReflectionTestUtils.setField(breathingController, "sessionComponent", new SessionComponent());
        ReflectionTestUtils.setField(breathingController, "userComponent", users);
        ReflectionTestUtils.setField(breathingController, "component", breathingComponent);

        var breathingModel = new ExtendedModelMap();
        assertEquals("breathingcapacity/index", breathingController.calc(breathingModel, breathing,
                new BeanPropertyBindingResult(breathing, "breathingCapacityForm"), request));
        assertSame(breathingResult, breathingModel.getAttribute("calcResult"));
    }

    /**
     * 照会画面の初期状態と不正な詳細IDの扱いを確認する。
     */
    @Test
    void opensTheSearchWithoutResultsAndRejectsMalformedDetailIds() {
        var model = new ExtendedModelMap();
        assertEquals("healthinforeference/index", new HealthInfoReferenceController().index(model));
        assertEquals(false, model.getAttribute("isRefered"));
        var ex = assertThrows(BaseException.class, () -> new HeathInfoRefDetailController()
                .detail(model, Optional.of("abc"), new MockHttpServletRequest()));
        assertEquals(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, ex.getErrorCode());
    }

    /**
     * 健康情報CSVの検証エラーでは入力画面を再表示し、確認処理へ進まないことを確認する。
     *
     * @throws BaseException
     *     フォーム処理に失敗した場合
     */
    @Test
    void rejectsAnInvalidCsvBeforeReadingTheSession() throws BaseException {
        var controller = new HealthInfoFileRegistController();
        var request = new MockHttpServletRequest();
        HealthInfoFileForm form = controller.setUpForm();

        assertEquals("healthinfofile/input", controller.confirm(new ExtendedModelMap(), form,
                invalid(form, "healthInfoFileForm"), request));
        assertNull(request.getSession(false));
    }

    /**
     * 一覧から指定されたページのデータを取得し、ページング情報をモデルへ追加することを確認する。
     *
     * @throws BaseException
     *     お知らせの検索に失敗した場合
     */
    @Test
    void suppliesNewsAndPaginationForTheRequestedPage() throws BaseException {
        var news = mock(NewsComponent.class);
        var settings = mock(SystemProperties.class);
        when(settings.paging()).thenReturn("10");
        var page = PageRequest.of(2, 10);
        when(news.getNewsList(page)).thenReturn(List.of());
        when(news.count()).thenReturn(35L);
        var controller = new NewsController();
        ReflectionTestUtils.setField(controller, "component", news);
        ReflectionTestUtils.setField(controller, "systemConfig", settings);
        var model = new ExtendedModelMap();

        assertEquals("news/list", controller.list(model, "2"));
        assertEquals(List.of(), model.getAttribute("newsList"));
        assertNotNull(model.getAttribute("paging"));
        verify(news).getNewsList(page);
    }

    /**
     * 問い合わせと設定変更の確認画面で入力内容が完了処理用に保持されることを確認する。
     *
     * @throws BaseException
     *     フォームの確認に失敗した場合
     */
    @Test
    void retainsInquiryAndSettingsFormsForConfirmation() throws BaseException {
        var session = new SessionComponent();
        var inquiryController = new InquiryController();
        var settingController = new UserSettingController();
        ReflectionTestUtils.setField(inquiryController, "sessionComponent", session);
        ReflectionTestUtils.setField(settingController, "sessionComponent", session);
        var request = new MockHttpServletRequest();
        var inquiry = inquiryController.setUpForm(request);
        inquiry.setTitle("お問い合わせ");
        var setting = new UserSettingForm();
        setting.setSeqUserId(42L);

        assertEquals("inquiry/confirm", inquiryController.confirm(new ExtendedModelMap(), inquiry,
                new BeanPropertyBindingResult(inquiry, "inquiryForm"), request));
        assertEquals("accountsetting/confirm", settingController.confirm(new ExtendedModelMap(),
                setting, new BeanPropertyBindingResult(setting, "userSettingForm"), request));
        assertSame(inquiry, request.getSession().getAttribute("inquiryForm"));
        assertSame(setting, request.getSession().getAttribute("userSettingForm"));
    }

    /**
     * 登録済みアドレスは確認画面へ遷移させず、重複エラーを示すことを確認する。
     *
     * @throws BaseException
     *     登録情報の確認に失敗した場合
     */
    @Test
    void redisplaysRegistrationWhenTheAddressAlreadyExists() throws BaseException {
        var controller = new UserRegistController();
        var users = mock(UserComponent.class);
        ReflectionTestUtils.setField(controller, "userComponent", users);
        var form = controller.setUpForm();
        form.setMailAddress("member@example.test");
        when(users.isExistByMailAddress(form.getMailAddress())).thenReturn(true);
        var request = new MockHttpServletRequest();
        var model = new ExtendedModelMap();

        assertEquals("accountregist/input", controller.confirm(model, form,
                new BeanPropertyBindingResult(form, "userRegistForm"), request));
        assertEquals("指定されたメールアドレスは既に登録されています",
                model.getAttribute("errorMessage"));
        assertNull(request.getSession(false));
    }

    /**
     * パスワードの確認入力が異なる場合にユーザ情報を読み出さずエラーを表示することを確認する。
     *
     * @throws BaseException
     *     入力内容の確認に失敗した場合
     */
    @Test
    void rejectsDifferentRecoveryPasswords() throws BaseException {
        var controller = new UserRecoveryController();
        var form = controller.userRecoveryForm();
        form.setPassword("Example123");
        form.setConfirmPassword("Different123");
        var model = new ExtendedModelMap();

        assertEquals("accountrecovery/edit", controller.confirm(model, form,
                new BeanPropertyBindingResult(form, "userRecoveryForm"), Optional.of("42")));
        assertEquals("パスワードと確認用パスワードが一致しません", model.getAttribute("errorMessage"));
    }

    /**
     * Spring MVCが入力エラーを記録済みのフォーム状態を作る。
     *
     * @param form
     *     入力に使うフォーム
     * @param name
     *     モデル上のフォーム名
     * @return エラーを含む入力結果
     */
    private BeanPropertyBindingResult invalid(Object form, String name) {
        var result = new BeanPropertyBindingResult(form, name);
        result.reject("invalid");
        return result;
    }
}
