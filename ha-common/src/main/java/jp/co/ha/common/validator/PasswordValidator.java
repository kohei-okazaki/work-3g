package jp.co.ha.common.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import jp.co.ha.common.validator.annotation.Password;

/**
 * フォームのパスワード検証を共通ポリシーに委譲する。
 *
 * @version 1.0.0
 */
public class PasswordValidator implements ConstraintValidator<Password, String> {

    /** 既存パスワードの照合用か */
    private boolean current;

    @Override
    public void initialize(Password constraint) {
        current = constraint.current();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // 必須エラーはNotBlankで表示する。
        return value == null || value.isBlank()
                || (current ? PasswordPolicy.canVerify(value) : PasswordPolicy.accepts(value));
    }
}
