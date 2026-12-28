package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.springframework.web.bind.WebDataBinder;

import jp.co.ha.common.exception.ValidateErrorCode;
import jp.co.ha.dashboard.breathingcapacity.form.BreathingCapacityForm;
import jp.co.ha.dashboard.calorie.form.CalorieCalcForm;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoFileForm;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoForm;
import jp.co.ha.dashboard.healthinfo.form.HealthInfoReferenceForm;
import jp.co.ha.dashboard.healthinfo.validate.HealthInfoFileInputValidator;
import jp.co.ha.dashboard.healthinfo.validate.HealthInfoReferenceValidator;
import jp.co.ha.dashboard.inquiry.form.InquiryForm;
import jp.co.ha.dashboard.login.form.LoginForm;
import jp.co.ha.dashboard.user.form.UserRecoveryForm;
import jp.co.ha.dashboard.user.form.UserRecoveryMailAddressInputForm;
import jp.co.ha.dashboard.user.form.UserRegistForm;
import jp.co.ha.dashboard.user.form.UserSettingForm;
import jp.co.ha.dashboard.user.validate.UserRegistValidator;

/**
 * ダッシュボードの各フォームに適用される入力値と相関条件を検証する。
 *
 * @version 1.0.0
 */
public class DashboardFormValidationTest {

    /**
     * フォーム型ごとに受理する値と、制約違反になる値を確認する。
     *
     * @param type
     *     検証するフォーム型
     * @param property
     *     制約を検証するフィールド
     * @param valid
     *     受理するサンプル値
     * @param invalid
     *     制約違反のサンプル値
     */
    @ParameterizedTest(name = "{index} {0}.{1}")
    @MethodSource("formConstraints")
    void enforcesFormSpecificConstraints(Class<?> type, String property, Object valid,
            Object invalid) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validateValue(type, property, valid).isEmpty());
            assertFalse(validator.validateValue(type, property, invalid).isEmpty());
        }
    }

    /**
     * 新規登録では単項目の制約を優先し、有効なパスワード同士だけを完全一致で照合する。
     *
     * @param password
     *     登録するパスワード
     * @param confirmation
     *     確認用の入力
     * @param passwordError
     *     パスワードの期待エラーコード（正常時はnull）
     * @param confirmationError
     *     確認用の期待エラーコード（正常時はnull）
     */
    @ParameterizedTest(name = "登録パスワードの検証 {index}")
    @CsvSource({
            "Example-テスト用入力01, Example-テスト用入力01, ,",
            "Example-テスト用入力01, Example-テスト用入力02, , validate.message.PasswordMismatch",
            "Example-テスト用入力01, example-テスト用入力01, , validate.message.PasswordMismatch",
            "Example-テスト用入力01, '', , NotBlank",
            "'', Example-テスト用入力01, NotBlank,",
            "'', '', NotBlank, NotBlank",
            ", , NotBlank, NotBlank",
            "'Example-テスト用入力01 ', Example-テスト用入力01, , validate.message.PasswordMismatch",
            "Example-テスト用入力01, 全角, , Password",
            "a, Example-テスト用入力01, Password,",
            "1234567890123456, 1234567890123456, Password, Password"
    })
    void checksRegistrationPasswords(String password, String confirmation,
            String passwordError, String confirmationError) {
        var form = new UserRegistForm();
        form.setMailAddress("new@example.test");
        form.setPassword(password);
        form.setConfirmPassword(confirmation);
        form.setGenderType("0");
        form.setBirthDate(LocalDate.of(2000, 1, 1));
        form.setGoalWeight(BigDecimal.TEN);

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var binder = new WebDataBinder(form, "userRegistForm");
            binder.addValidators(new SpringValidatorAdapter(factory.getValidator()),
                    new UserRegistValidator());
            binder.validate();
            var result = binder.getBindingResult();
            assertEquals((passwordError == null ? 0 : 1) + (confirmationError == null ? 0 : 1),
                    result.getErrorCount());
            if (passwordError != null) {
                assertEquals(passwordError, result.getFieldError("password").getCode());
            }
            if (confirmationError != null) {
                assertEquals(confirmationError, result.getFieldError("confirmPassword").getCode());
            }
        }
    }

    /**
     * 計算画面の年齢の両端と前後を検証し、負数では半角数字制約と範囲制約を区別する。
     *
     * @param age
     *     入力した年齢
     * @param expected
     *     違反する制約名を辞書順に並べた一覧
     */
    @ParameterizedTest
    @CsvSource({ ", NotNull", "-1, 'Decimal,Pattern'", "0, ''", "1, ''",
            "149, ''", "150, ''", "151, Decimal" })
    void checksAgeLimits(Integer age, String expected) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            for (var type : List.of(CalorieCalcForm.class, BreathingCapacityForm.class)) {
                var violations = factory.getValidator().validateValue(type, "age", age);
                var constraints = violations.stream()
                        .map(v -> v.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName())
                        .sorted().toList();
                assertEquals(expected, String.join(",", constraints), type.getSimpleName());
            }
        }
    }

    /**
     * 備考の長さは日本語も1文字として数え、登録・設定ともに256文字まで許可する。
     *
     * @param length
     *     備考の文字数
     * @param valid
     *     文字数制約を満たすかどうか
     */
    @ParameterizedTest
    @CsvSource({ "255, true", "256, true", "257, false" })
    void checksRemarksLength(int length, boolean valid) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            for (var type : List.of(UserRegistForm.class, UserSettingForm.class)) {
                var violations = factory.getValidator().validateValue(type, "remarks", "あ".repeat(length));
                assertEquals(valid, violations.isEmpty(), type.getSimpleName());
            }
        }
    }

    /**
     * 未設定、空文字、空白だけの入力では、既存の必須メッセージだけを表示する。
     *
     * @param address
     *     未入力とみなすメールアドレス
     */
    @ParameterizedTest(name = "メールアドレス未入力 {index}")
    @MethodSource("missingAddresses")
    void keepsRequiredMessageForMissingInput(String address) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validateValue(LoginForm.class,
                    "mailAddress", address);
            assertEquals(1, violations.size());
            assertEquals("メールアドレスが未入力です", violations.iterator().next().getMessage());
        }
    }

    /**
     * アップロード画面でファイル指定の有無に応じてエラーを返すことを確認する。
     */
    @Test
    void requiresAFileForCsvUpload() {
        var validator = new HealthInfoFileInputValidator();
        var form = new HealthInfoFileForm();
        var missing = new BeanPropertyBindingResult(form, "healthInfoFileForm");
        validator.validate(form, missing);
        assertEquals(ValidateErrorCode.REQUIRE.getOuterErrorCode(),
                missing.getFieldError("multipartFile").getCode());

        form.setMultipartFile(new MockMultipartFile("multipartFile", new byte[] { 1 }));
        var supplied = new BeanPropertyBindingResult(form, "healthInfoFileForm");
        validator.validate(form, supplied);
        assertFalse(supplied.hasErrors());
    }

    /**
     * 期間検索だけ終了日を必須とし、開始日と同日以降を許可する。ID検索でも開始日は必須とする。
     *
     * @param id
     *     指定時に日付より優先する健康情報ID
     * @param flag
     *     期間指定は0、単日指定は1
     * @param from
     *     開始日
     * @param to
     *     終了日
     * @param field
     *     エラー項目（正常時はnull）
     * @param code
     *     必須または日付順のエラーコード（正常時はnull）
     */
    @ParameterizedTest
    @CsvSource({
            ",   0, 2026-01-02, 2026-01-01, toHealthInfoRegDate, validate.message.DateOver",
            ",   0, 2026-01-02, 2026-01-02, ,",
            ",   0, 2026-01-02, 2026-01-03, ,",
            ",   0, 2026-01-02, , toHealthInfoRegDate, validate.message.NotEmpty",
            ",   1, 2026-01-02, , ,",
            "42, 0, 2026-01-02, 2026-01-01, ,",
            "42, 0, 2026-01-02, , ,",
            "42, 0, , , fromHealthInfoRegDate, NotNull"
    })
    void checksDateOrderOnlyForPeriodSearch(String id, String flag, LocalDate from,
            LocalDate to, String field, String code) {
        var form = new HealthInfoReferenceForm();
        form.setSeqHealthInfoId(id);
        form.setHealthInfoRegDateSelectFlag(flag);
        form.setFromHealthInfoRegDate(from);
        form.setToHealthInfoRegDate(to);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var binder = new WebDataBinder(form, "healthInfoReferenceForm");
            binder.addValidators(new SpringValidatorAdapter(factory.getValidator()),
                    new HealthInfoReferenceValidator());
            binder.validate();
            var result = binder.getBindingResult();
            assertEquals(field == null ? 0 : 1, result.getErrorCount());
            if (field != null) {
                assertEquals(field, result.getFieldError().getField());
                assertEquals(code, result.getFieldError().getCode());
            }
        }
    }

    /**
     * 必須チェックと文字数チェックの優先順位を確認するため、上限を超える空白も含める。
     *
     * @return 未設定、空文字と空白のみのメールアドレス
     */
    private static Stream<String> missingAddresses() {
        return Stream.of(null, "", " ", "\t", " \t ", " ".repeat(65));
    }

    /**
     * 各フォームの利用者に見える入力制約を列挙する。
     *
     * @return 正常値と境界外または入力形式違反の組
     */
    private static Stream<Arguments> formConstraints() {
        String addressAtLimit = "a".repeat(51) + "@example.test";
        return Stream.of(
                arguments(BreathingCapacityForm.class, "age", 150, 151),
                arguments(CalorieCalcForm.class, "lifeWorkMetabolism",
                        BigDecimal.ONE, BigDecimal.ZERO),
                arguments(CalorieCalcForm.class, "lifeWorkMetabolism",
                        new BigDecimal("10000"), new BigDecimal("10000.001")),
                arguments(HealthInfoForm.class, "height", new BigDecimal("300"),
                        new BigDecimal("301")),
                arguments(HealthInfoReferenceForm.class, "seqHealthInfoId", "42", "abc"),
                arguments(HealthInfoReferenceForm.class, "seqHealthInfoId", "1", "１"),
                arguments(HealthInfoReferenceForm.class, "seqHealthInfoId", "12345678", "123456789"),
                arguments(HealthInfoReferenceForm.class, "seqHealthInfoId", "00000001", "1.0"),
                arguments(HealthInfoReferenceForm.class, "seqHealthInfoId", "12", " 12 "),
                arguments(InquiryForm.class, "type", "10", ""),
                arguments(LoginForm.class, "mailAddress", "member@example.test",
                        "invalid"),
                arguments(UserRegistForm.class, "mailAddress", addressAtLimit, "a" + addressAtLimit),
                arguments(UserRegistForm.class, "mailAddress", "a@example.test", "a@example"),
                arguments(UserRecoveryMailAddressInputForm.class, "mailAddress",
                        "member@example.test", "invalid"),
                arguments(UserRecoveryForm.class, "confirmPassword", "Example-テスト用入力01",
                        "例".repeat(8)),
                arguments(UserRegistForm.class, "goalWeight", new BigDecimal("65"),
                        BigDecimal.ZERO),
                arguments(UserRegistForm.class, "goalWeight", new BigDecimal("999"),
                        new BigDecimal("999.001")),
                arguments(UserSettingForm.class, "goalWeight", BigDecimal.ONE,
                        new BigDecimal("0.999")),
                arguments(UserSettingForm.class, "goalWeight", new BigDecimal("999"),
                        new BigDecimal("1000")),
                arguments(UserSettingForm.class, "deleteFlag", "0", "not-a-flag"));
    }
}
