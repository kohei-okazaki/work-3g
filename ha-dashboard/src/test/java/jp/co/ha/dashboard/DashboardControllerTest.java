package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;

import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityParam;
import jp.co.ha.business.breathingcapacity.dto.BreathingCapacityResult;
import jp.co.ha.business.breathingcapacity.service.BreathingCapacityCalculationService;
import jp.co.ha.business.calorie.dto.CalorieCalcParam;
import jp.co.ha.business.calorie.dto.CalorieCalcResult;
import jp.co.ha.business.calorie.service.CalorieCalculationService;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.healthinfo.service.impl.HealthSubmissionServiceImpl;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.impl.InquiryWorkflowServiceImpl;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.business.user.service.DashboardUserRegistrationService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.dashboard.breathingcapacity.controller.BreathingCapacityController;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.dashboard.breathingcapacity.service.impl.BreathingCapacityServiceImpl;
import jp.co.ha.dashboard.calorie.controller.CalorieCalcController;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.calorie.service.impl.CalorieCalcServiceImpl;
import jp.co.ha.dashboard.healthinfo.controller.HealthInfoFileRegistController;
import jp.co.ha.dashboard.healthinfo.controller.HealthInfoRefDetailController;
import jp.co.ha.dashboard.healthinfo.controller.HealthInfoReferenceController;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoFileForm;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthFileStorageServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoCsvUploadServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoFileRegistServiceImpl;
import jp.co.ha.dashboard.inquiry.controller.InquiryController;
import jp.co.ha.dashboard.inquiry.service.impl.InquiryServiceImpl;
import jp.co.ha.dashboard.login.auth.DashboardAuthenticationFailureHandler;
import jp.co.ha.dashboard.login.controller.LoginController;
import jp.co.ha.dashboard.news.controller.NewsController;
import jp.co.ha.dashboard.news.service.impl.NewsServiceImpl;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.user.controller.UserRegistController;
import jp.co.ha.dashboard.user.controller.UserSettingController;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.dashboard.user.service.impl.UserRegistServiceImpl;
import jp.co.ha.dashboard.user.service.impl.UserSettingServiceImpl;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.InquiryTypeMt;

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

        assertEquals("login/index",
                createBean(LoginController.class, (Object) null).index(model,
                        request));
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
        assertEquals("caloriecalc/index",
                createBean(CalorieCalcController.class, new CalorieCalcServiceImpl(null, null))
                        .calc(new ExtendedModelMap(),
                                calorie, invalid(calorie, "calorieCalcForm"), request));
        assertEquals("breathingcapacity/index",
                createBean(BreathingCapacityController.class,
                        new BreathingCapacityServiceImpl(null, null)).calc(
                        new ExtendedModelMap(), breathing,
                        invalid(breathing, "breathingCapacityForm"),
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
        var principal = new DashboardAuthInfo(42L, 1L, Instant.now());
        request.setUserPrincipal(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()));
        var users = mock(DashboardUserService.class);
        var user = new DashboardUserInfo();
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
        var calorieComponent = mock(CalorieCalculationService.class);
        var calorieResult = new CalorieCalcResult(30, GenderType.FEMALE, height, weight,
                activity, new BigDecimal("1200"), new BigDecimal("1700"));
        when(calorieComponent
                .calc(new CalorieCalcParam(30, GenderType.FEMALE, height, weight,
                        activity))).thenReturn(calorieResult);
        var calorieController = createBean(CalorieCalcController.class,
                new CalorieCalcServiceImpl(calorieComponent, users));

        var calorieModel = new ExtendedModelMap();
        assertEquals("caloriecalc/index", calorieController.calc(calorieModel, calorie,
                new BeanPropertyBindingResult(calorie, "calorieCalcForm"), request));
        assertSame(calorieResult, calorieModel.getAttribute("calcResult"));

        var breathing = new BreathingCapacityForm();
        breathing.setAge(30);
        breathing.setGender("0");
        breathing.setHeight(height);
        var breathingComponent = mock(BreathingCapacityCalculationService.class);
        var breathingResult = new BreathingCapacityResult(30, GenderType.FEMALE, height,
                new BigDecimal("3000"), new BigDecimal("90"));
        when(breathingComponent
                .calc(new BreathingCapacityParam(30, GenderType.FEMALE, height)))
                        .thenReturn(breathingResult);
        var breathingController = createBean(BreathingCapacityController.class,
                new BreathingCapacityServiceImpl(breathingComponent, users));

        var breathingModel = new ExtendedModelMap();
        assertEquals("breathingcapacity/index",
                breathingController.calc(breathingModel, breathing,
                        new BeanPropertyBindingResult(breathing, "breathingCapacityForm"),
                        request));
        assertSame(breathingResult, breathingModel.getAttribute("calcResult"));
    }

    /**
     * 照会画面の初期状態と不正な詳細IDの扱いを確認する。
     */
    @Test
    void opensTheSearchWithoutResultsAndRejectsMalformedDetailIds() {
        var model = new ExtendedModelMap();
        assertEquals("healthinforeference/index",
                createBean(HealthInfoReferenceController.class, null, null).index(model));
        assertEquals(false, model.getAttribute("isRefered"));
        var ex = assertThrows(BaseException.class,
                () -> createBean(HealthInfoRefDetailController.class, (Object) null)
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
        var controller = createBean(HealthInfoFileRegistController.class, null, null);
        var request = new MockHttpServletRequest();
        HealthInfoFileForm form = controller.setUpForm();

        assertEquals("healthinfofile/input",
                controller.confirm(new ExtendedModelMap(), form,
                        invalid(form, "healthInfoFileForm"), request));
        assertNull(request.getSession(false));
    }

    /**
     * 本人と他人の行が混在するCSVは一時保存も登録もしない。
     *
     * @throws BaseException
     *     CSVの読込に失敗した場合
     */
    @Test
    void rejectsMixedOwnersBeforeStorage() throws BaseException {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var storage = mock(AwsS3Component.class);
            var healthInfoFileRegistService = createBean(HealthInfoFileRegistServiceImpl.class,
                    new HealthSubmissionServiceImpl(null, null, null, null),
                    new BeanValidator(factory.getValidator()), new HealthInfoCsvUploadServiceImpl(),
                    createBean(HealthFileStorageServiceImpl.class, storage));
            var controller = createBean(HealthInfoFileRegistController.class,
                    healthInfoFileRegistService, new SessionComponent());
            var request = new MockHttpServletRequest();
            var principal = new DashboardAuthInfo(42L, 1L, Instant.now());
            request.setUserPrincipal(UsernamePasswordAuthenticationToken.authenticated(
                    principal, null, principal.getAuthorities()));
            var form = controller.setUpForm();
            form.setMultipartFile(
                    new MockMultipartFile("multipartFile", "test.csv", "text/csv",
                            "42,170,65\n43,170,65\n".getBytes(StandardCharsets.UTF_8)));
            var errors = new BeanPropertyBindingResult(form, "healthInfoFileForm");
            assertEquals("healthinfofile/input",
                    controller.confirm(new ExtendedModelMap(), form, errors, request));
            var error = errors.getFieldError("multipartFile");
            assertNotNull(error);
            assertEquals("validate.message.CsvUserIdMismatch", error.getCode());
            assertArrayEquals(new Object[] { 2 }, error.getArguments());
            verifyNoInteractions(storage);
            assertNull(request.getSession(false));
        }
    }

    /**
     * 一覧から指定されたページのデータを取得し、ページング情報をモデルへ追加することを確認する。
     *
     * @throws BaseException
     *     お知らせの検索に失敗した場合
     */
    @Test
    void suppliesNewsAndPaginationForTheRequestedPage() throws BaseException {
        var news = mock(NewsPublicationService.class);
        var settings = mock(SystemProperties.class);
        when(settings.paging()).thenReturn("10");
        var page = PageRequest.of(2, 10);
        when(news.getNewsList(page)).thenReturn(List.of());
        when(news.count()).thenReturn(35L);
        var controller = createBean(NewsController.class, createBean(NewsServiceImpl.class, news), settings);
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
        var inquiries = mock(InquiryManagementService.class);
        var category = new InquiryTypeMt();
        category.setInquiryType("00");
        category.setName("不具合");
        when(inquiries.getInquiryTypeMtList()).thenReturn(List.of(category));
        var inquiryController = createBean(InquiryController.class, session,
                new InquiryServiceImpl(inquiries, new InquiryWorkflowServiceImpl(inquiries)));
        var dashboardUserService = mock(DashboardUserService.class);
        var encoder = new PasswordConfig().passwordEncoder();
        when(dashboardUserService.preparePasswordChange(42L, "old", "Example123-テスト用入力"))
                .thenReturn(DashboardUserPassword.change(42L, encoder.encode("old"), "old", "Example123-テスト用入力", encoder));
        var settingController = createBean(UserSettingController.class,
                new UserSettingServiceImpl(dashboardUserService), session, new MockHttpServletResponse());
        var request = new MockHttpServletRequest();
        var inquiry = inquiryController.setUpForm(request);
        inquiry.setTitle("お問い合わせ");
        inquiry.setType("00");
        var model = new ExtendedModelMap();
        var principal = new DashboardAuthInfo(42L, 1L, Instant.now());
        request.setUserPrincipal(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()));
        var setting = new UserSettingForm();
        setting.setPassword("Example123-テスト用入力");
        setting.setCurrentPassword("old");
        setting.setDeleteFlag("0");
        setting.setHeaderFlag("0");
        setting.setFooterFlag("0");
        setting.setMaskFlag("0");
        setting.setEnclosureCharFlag("0");

        assertEquals("inquiry/confirm",
                inquiryController.confirm(model, inquiry,
                        new BeanPropertyBindingResult(inquiry, "inquiryForm"), request));
        assertEquals("不具合", model.getAttribute("typeName"));
        assertEquals("00", inquiry.getType());
        assertEquals("dashboard-user/setting/confirm",
                settingController.confirm(new ExtendedModelMap(),
                        setting,
                        new BeanPropertyBindingResult(setting, "userSettingForm"),
                        request));
        assertSame(inquiry, request.getSession().getAttribute("inquiryForm"));
        assertInstanceOf(DashboardUserDto.class, request.getSession().getAttribute("userSettingForm"));
        assertNull(setting.getPassword());
        assertNull(setting.getCurrentPassword());
    }

    /**
     * 再確認の失敗後は確定を直接要求しても、以前の確認内容も今回の入力も登録できない。
     *
     * @throws BaseException
     *     登録情報の確認に失敗した場合
     */
    @Test
    void rejectsCompletionAfterFailedRegistrationConfirmation() throws BaseException {
        var users = mock(DashboardUserRegistrationService.class);
        var controller = createBean(UserRegistController.class, new UserRegistServiceImpl(users),
                new SessionComponent());
        var request = new MockHttpServletRequest();
        request.getSession().setAttribute("userRegistForm", controller.setUpForm());
        var form = controller.setUpForm();
        var model = new ExtendedModelMap();

        assertEquals("dashboard-user/regist/input", controller.confirm(model, form,
                invalid(form, "userRegistForm"), request));
        var ex = assertThrows(BaseException.class, () -> controller.complete(model, form, request));
        assertEquals(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, ex.getErrorCode());
        verifyNoInteractions(users);
    }

    /**
     * 確認コードの送信失敗時は登録状態を示さず、確定対象を保持しない。
     *
     * @throws BaseException
     *     登録情報の確認に失敗した場合
     */
    @Test
    void redisplaysRegistrationIfCodeCannotBeSent() throws BaseException {
        var users = mock(DashboardUserRegistrationService.class);
        var controller = createBean(UserRegistController.class, new UserRegistServiceImpl(users), null);
        var form = controller.setUpForm();
        form.setMailAddress("member@example.test");
        var request = new MockHttpServletRequest();
        var model = new ExtendedModelMap();

        assertEquals("dashboard-user/regist/input", controller.confirm(model, form,
                new BeanPropertyBindingResult(form, "userRegistForm"), request));
        assertEquals("確認コードを送信できませんでした。時間をおいてお試しください。",
                model.getAttribute("errorMessage"));
        assertNull(request.getSession(false));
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

    /**
     * 画面用の Bean を、検証で使用する依存関係を渡して生成する。
     *
     * @param <T>
     *     Beanの型
     * @param beanType
     *     検証対象のBean
     * @param dependencies
     *     コンストラクタに渡す依存関係
     * @return 指定した依存関係で初期化したBean
     */
    private <T> T createBean(Class<T> beanType, Object... dependencies) {
        return instantiateClass(getResolvableConstructor(beanType), dependencies);
    }

}
