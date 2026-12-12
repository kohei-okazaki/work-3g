package jp.co.ha.common.validator;

import java.nio.charset.StandardCharsets;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.common.validator.annotation.Length;

/**
 * 指定された単位と比較方式に従って入力の長さを検証する。
 *
 * @see jp.co.ha.common.validator.annotation.Length
 * @version 1.0.0
 */
public class LengthValidator implements ConstraintValidator<Length, Object> {

    /** 入力の長さと比較する基準値。 */
    private int length;
    /** UTF-8バイト数で長さを計測する指定。 */
    private boolean utf8Bytes;
    /** 入力の長さの一致、上限、下限を指定する比較方式。 */
    private LengthMode mode;

    @Override
    public void initialize(Length annotation) {
        this.length = annotation.length();
        this.mode = annotation.mode();
        this.utf8Bytes = annotation.utf8Bytes();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {

        if (BeanUtil.isNull(value) || StringUtil.isEmpty(value.toString())) {
            return true;
        }

        String text = value.toString();
        int actualLength = utf8Bytes ? text.getBytes(StandardCharsets.UTF_8).length : text.length();

        switch (mode) {
        case EQUAL:
            // 一致
            return actualLength == length;

        case LESS_EQUAL:
            // 以下
            return actualLength <= length;

        case GREATER_EQUAL:
            // 以上
            return actualLength >= length;

        case LESS_THAN:
            // 未満
            return actualLength < length;

        case GREATER_THAN:
            // より大きい
            return actualLength > length;

        default:
            return false;
        }
    }

}
