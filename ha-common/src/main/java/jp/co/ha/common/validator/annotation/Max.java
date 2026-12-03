package jp.co.ha.common.validator.annotation;

import static java.lang.annotation.ElementType.*;
import static java.lang.annotation.RetentionPolicy.*;

import java.lang.annotation.Documented;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import jp.co.ha.common.validator.MaxValidator;

/**
 * 最大値の妥当性チェックアノテーション
 *
 * @see jp.co.ha.common.validator.MaxValidator
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RUNTIME)
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Constraint(validatedBy = MaxValidator.class)
public @interface Max {

    /**
     * 入力が上回ってはならない値を指定する。
     *
     * @return 比較に使用する最大値
     */
    long size();

    /**
     * 境界値と同じ入力を許容するかを指定する。
     *
     * @return 境界値と等しい入力を許容する場合は{@code true}
     */
    boolean isEqual() default true;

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
