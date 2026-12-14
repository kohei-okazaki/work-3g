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

import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.validator.PatternValidator;

/**
 * 型チェックアノテーション
 *
 * @see jp.co.ha.common.validator.PatternValidator
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RUNTIME)
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Constraint(validatedBy = PatternValidator.class)
public @interface Pattern {

    /**
     * 入力が満たすべき正規表現を指定する。
     *
     * @return 入力との照合に使う正規表現の種別
     */
    RegexType regixPattern();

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
