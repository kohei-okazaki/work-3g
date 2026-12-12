package jp.co.ha.common.validator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.util.DateTimeUtil.DateFormatType;
import jp.co.ha.common.validator.annotation.Date;
import jp.co.ha.common.validator.annotation.Decimal;
import jp.co.ha.common.validator.annotation.Flag;
import jp.co.ha.common.validator.annotation.Future;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.validator.annotation.MailAddress;
import jp.co.ha.common.validator.annotation.Past;
import jp.co.ha.common.validator.annotation.Pattern;
import jp.co.ha.common.validator.annotation.Url;
import jp.co.ha.common.validator.annotation.ValidateIgnore;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;

/**
 * Bean Validationが各制約のバリデーターを呼び出し、違反箇所を通知することを検証する。
 *
 * @version 1.0.0
 */
public class ValidationConstraintsTest {

    /** 各制約の境界を満たした入力が受理されることを確認する。 */
    @Test
    void acceptsValidValues() {
        Inputs inputs = new Inputs();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(inputs);
            assertTrue(violations.isEmpty(), violations::toString);
        }
        assertEquals(LengthMode.LESS_EQUAL, LengthMode.of("1"));
    }

    /** 数値の上下限と繰り返し宣言した制約も含め、入力の違反箇所を確認する。 */
    @Test
    void reportsEveryInvalidField() {
        Inputs inputs = new Inputs();
        inputs.required = List.of();
        inputs.date = "2023/02/29";
        inputs.decimal = new BigDecimal("2.50");
        inputs.flag = "2";
        inputs.future = LocalDate.now().minusDays(2);
        inputs.length = "abcde";
        inputs.mail = "bad-address";
        inputs.min = 5;
        inputs.max = 11;
        inputs.past = LocalDate.now().plusDays(2);
        inputs.pattern = "１２";
        inputs.url = "ftp://example.test";
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Set<String> invalid = factory.getValidator().validate(inputs).stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(Collectors.toSet());
            assertEquals(Set.of("required", "date", "decimal", "flag", "future", "length",
                    "mail", "min", "max", "past", "pattern", "url"), invalid);
        }
    }

    /** 実行時の除外指定とアノテーションの除外指定を併用できることを確認する。 */
    @Test
    void honorsIgnoredFieldsAndReportsRemainingErrors() {
        IgnoredInputs inputs = new IgnoredInputs();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            BeanValidator validator = new BeanValidator(factory.getValidator());
            ValidateErrorResult result = validator.validate(inputs);
            assertTrue(result.hasError());
            assertEquals(List.of(new ValidateError("selectable", "入力必須", "")), result.getErrorList());
            assertEquals("selectable", result.getFirst().name());
            assertFalse(validator.validate(inputs, "selectable").hasError());
        }
    }

    /** 標準制約と独自制約を評価し、子クラスから親クラスの順で既存形式に変換する。 */
    @Test
    void preservesFieldOrderConstraintOrderAndErrorValues() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            BeanValidator validator = new BeanValidator(factory.getValidator());
            ValidateErrorResult result = validator.validate(new OrderedInputs());
            assertEquals(List.of(
                    new ValidateError("zCode", "入力必須", "\u3000"),
                    new ValidateError("zCode", "書式 {regixPattern}", "\u3000"),
                    new ValidateError("aText", "長さが不正", "xyz"),
                    new ValidateError("userId", "IDが必須", "")), result.getErrorList());
        }
    }

    /**
     * 子クラスの宣言順と同一フィールド内のエラーの優先順を確認する入力。
     *
     * @version 1.0.0
     */
    public static class OrderedInputs extends ParentInputs {
        /** 必須制約と書式制約の両方に違反する全角空白。 */
        @NotBlank(message = "入力必須")
        @Pattern(regixPattern = RegexType.HALF_NUMBER, message = "書式 {regixPattern}")
        private String zCode = "\u3000";
        /** 標準の文字数制約を超える入力。 */
        @Size(max = 2, message = "長さが不正")
        private String aText = "xyz";
    }

    /**
     * 継承したフィールドのエラー順とnullの変換を確認する入力。
     *
     * @version 1.0.0
     */
    public static class ParentInputs {
        /** 未設定の利用者識別子。 */
        @NotNull(message = "IDが必須")
        private Long userId;
    }

    /**
     * 各制約の境界値と妥当な文字列表現を備える検証用入力。
     *
     * @version 1.0.0
     */
    public static class Inputs {
        /** 必須判定のための要素を含む。 */
        @NotEmpty
        private List<String> required = List.of("value");
        /** 閏日を含む厳密な日付表現。 */
        @Date(formatType = DateFormatType.YYYYMMDD)
        private String date = "2024/02/29";
        /** 二つの範囲の共通部分にある境界値。 */
        @Decimal(min = "1.00", max = "3.00")
        @Decimal(min = "1.50", max = "2.50", maxEqual = false)
        private BigDecimal decimal = new BigDecimal("1.50");
        /** 有効を表すフラグ値。 */
        @Flag
        private String flag = "1";
        /** 検証日に対して十分に未来の日付。 */
        @Future
        private LocalDate future = LocalDate.now().plusDays(2);
        /** 繰り返し宣言の上下限を満たす文字列。 */
        @Length(length = 2, mode = LengthMode.GREATER_EQUAL)
        @Length(length = 4, mode = LengthMode.LESS_EQUAL)
        private String length = "ab";
        /** 書式を満たすテスト用アドレス。 */
        @MailAddress
        private String mail = "unit@example.test";
        /** 排他の下限の直上。 */
        @Min(6)
        private int min = 6;
        /** 包含する上限と一致する値。 */
        @Max(10)
        private int max = 10;
        /** 検証日に対して十分に過去の日付。 */
        @Past
        private LocalDate past = LocalDate.now().minusDays(2);
        /** 半角数字のパターンを満たす値。 */
        @Pattern(regixPattern = RegexType.HALF_NUMBER)
        private String pattern = "12";
        /** 許容スキームのURL。 */
        @Url
        private String url = "https://example.test/example";
    }

    /**
     * 除外指定を比較するための必須項目を持つ入力。
     *
     * @version 1.0.0
     */
    public static class IgnoredInputs {
        /** 常に検証対象から除外する項目。 */
        @NotBlank
        @ValidateIgnore
        private String ignored;
        /** 呼び出し時に除外できる項目。 */
        @NotBlank(message = "入力必須")
        private String selectable;

        /**
         * 常に検証対象外となるテスト入力を取得する。
         *
         * @return 検証時に参照できる除外項目
         */
        public String getIgnored() {
            return ignored;
        }

        /**
         * 検証除外が効いていることを確認するための入力を設定する。
         *
         * @param ignored
         *     除外項目の入力値
         */
        public void setIgnored(String ignored) {
            this.ignored = ignored;
        }

        /**
         * 検証時に除外するか指定できるテスト入力を取得する。
         *
         * @return 呼び出し時に除外できる入力値
         */
        public String getSelectable() {
            return selectable;
        }

        /**
         * テストケースごとに検証対象を切り替える入力を設定する。
         *
         * @param selectable
         *     必須制約の入力値
         */
        public void setSelectable(String selectable) {
            this.selectable = selectable;
        }
    }
}
