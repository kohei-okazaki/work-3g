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

import jp.co.ha.common.validator.LengthMode;
import jp.co.ha.common.validator.LengthValidator;

/**
 * 入力の長さをUTF-16コード単位数またはUTF-8バイト数で検証する。
 *
 * @see jp.co.ha.common.validator.LengthValidator
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RUNTIME)
@Repeatable(Lengths.class)
@Target({ METHOD, FIELD, ANNOTATION_TYPE, CONSTRUCTOR, PARAMETER, TYPE_USE })
@Constraint(validatedBy = LengthValidator.class)
public @interface Length {

    /**
     * 入力の長さを比較する基準値を指定する。
     *
     * @return 設定した単位での基準長
     */
    int length();

    /**
     * 文字列をUTF-8で符号化したときのバイト数で検証するかを指定する。
     *
     * @return UTF-8バイト数で検証する場合はtrue、UTF-16コード単位数の場合はfalse
     */
    boolean utf8Bytes() default false;

    /**
     * 入力の長さと基準値を比較する方法を指定する。既定では基準値と一致する場合に許容する。
     *
     * @return 比較方式
     */
    LengthMode mode() default LengthMode.EQUAL;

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
