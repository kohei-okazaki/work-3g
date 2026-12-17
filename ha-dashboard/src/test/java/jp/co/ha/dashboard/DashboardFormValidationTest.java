package jp.co.ha.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Stream;

import jakarta.validation.Validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.validation.BeanPropertyBindingResult;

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
    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("formConstraints")
    void enforcesFormSpecificConstraints(Class<?> type, String property, Object valid,
            Object invalid) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validateValue(type, property, valid).isEmpty());
            assertFalse(validator.validateValue(type, property, invalid).isEmpty());
        }
    }

    /** 空白だけの入力では、既存の必須メッセージだけを表示する。 */
    @Test
    void keepsRequiredMessageForWhitespaceOnlyInput() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validateValue(LoginForm.class,
                    "mailAddress", " ".repeat(65));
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
     * 期間の終了日が開始日より前にある場合だけエラーとし、ID検索では日付を要求しないことを確認する。
     */
    @Test
    void checksDateOrderOnlyForPeriodSearch() {
        var validator = new HealthInfoReferenceValidator();
        var form = new HealthInfoReferenceForm();
        form.setFromHealthInfoRegDate(LocalDate.of(2026, 1, 2));
        form.setToHealthInfoRegDate(LocalDate.of(2026, 1, 1));
        var reversed = new BeanPropertyBindingResult(form, "healthInfoReferenceForm");
        validator.validate(form, reversed);
        assertEquals(ValidateErrorCode.DATE_OVER.getOuterErrorCode(),
                reversed.getFieldError("toHealthInfoRegDate").getCode());

        form.setSeqHealthInfoId("42");
        var byId = new BeanPropertyBindingResult(form, "healthInfoReferenceForm");
        validator.validate(form, byId);
        assertFalse(byId.hasErrors());
    }

    /**
     * 各フォームの利用者に見える入力制約を列挙する。
     *
     * @return 正常値と境界外または入力形式違反の組
     */
    private static Stream<Arguments> formConstraints() {
        return Stream.of(
                arguments(BreathingCapacityForm.class, "age", 150, 151),
                arguments(CalorieCalcForm.class, "lifeWorkMetabolism",
                        BigDecimal.ONE, BigDecimal.ZERO),
                arguments(HealthInfoForm.class, "height", new BigDecimal("300"),
                        new BigDecimal("301")),
                arguments(HealthInfoReferenceForm.class, "seqHealthInfoId", "42", "abc"),
                arguments(InquiryForm.class, "type", "10", ""),
                arguments(LoginForm.class, "mailAddress", "member@example.test",
                        "invalid"),
                arguments(UserRecoveryMailAddressInputForm.class, "mailAddress",
                        "member@example.test", "invalid"),
                arguments(UserRecoveryForm.class, "confirmPassword", "Example123",
                        "例".repeat(8)),
                arguments(UserRegistForm.class, "goalWeight", new BigDecimal("65"),
                        BigDecimal.ZERO),
                arguments(UserSettingForm.class, "deleteFlag", "0", "not-a-flag"));
    }
}
