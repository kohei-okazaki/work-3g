package jp.co.ha.common.validator.annotation;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.CONSTRUCTOR;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Inherited;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import jp.co.ha.common.validator.DecimalValidator;

/**
 * 数値の最小/最大値妥当性チェックアノテーション
 *
 * @see jp.co.ha.common.validator.DecimalValidator
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RUNTIME)
@Repeatable(Decimals.class)
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Constraint(validatedBy = DecimalValidator.class)
public @interface Decimal {

    /**
     * 入力を検証する最小値を指定する。
     *
     * @return {@link java.math.BigDecimal}に変換して比較する下限値
     */
    String min() default "-999999999";

    /**
     * 入力を検証する最大値を指定する。
     *
     * @return {@link java.math.BigDecimal}に変換して比較する上限値
     */
    String max() default "999999999";

    /**
     * 最小値と同じ入力を許容するかを指定する。
     *
     * @return 最小値と等しい入力を許容する場合は{@code true}
     */
    boolean minEqual() default true;

    /**
     * 最大値と同じ入力を許容するかを指定する。
     *
     * @return 最大値と等しい入力を許容する場合は{@code true}
     */
    boolean maxEqual() default true;

    /**
     * 検証失敗時のエラーメッセージを指定する。
     *
     * @return 違反時に使用するメッセージテンプレート
     */
    String message() default "";

    /**
     * 制約を適用する検証グループを指定する。
     *
     * @return 制約を有効にする検証グループの型
     */
    Class<?>[] groups() default {};

    /**
     * 入力制約に補足情報を関連付ける。
     *
     * @return 違反情報から参照できるペイロードの型
     */
    Class<? extends Payload>[] payload() default {};
}
