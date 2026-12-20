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
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import jp.co.ha.common.validator.PasswordValidator;

/**
 * パスワードの用途に応じた入力制約
 *
 * @see jp.co.ha.common.validator.PasswordValidator
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RUNTIME)
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Constraint(validatedBy = PasswordValidator.class)
public @interface Password {

    /**
     * 検証失敗時のエラーメッセージを指定する。
     *
     * @return 違反時に使用するメッセージテンプレート
     */
    String message() default "パスワードは15〜72文字で、推測されやすい値や漏えいした値を避けてください";

    /**
     * 既存パスワードの照合かを指定する。
     *
     * @return 照合用の場合はtrue
     */
    boolean current() default false;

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
