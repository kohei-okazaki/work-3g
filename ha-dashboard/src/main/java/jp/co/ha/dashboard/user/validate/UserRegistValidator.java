package jp.co.ha.dashboard.user.validate;

import java.util.Objects;

import org.springframework.validation.Errors;

import jp.co.ha.common.web.validator.BaseWebValidator;
import jp.co.ha.dashboard.user.form.UserRegistForm;

/**
 * 新規登録の単項目チェック後にパスワードと確認用の入力を照合する。
 *
 * @version 1.0.0
 */
public class UserRegistValidator extends BaseWebValidator<UserRegistForm> {

    @Override
    protected void validate(UserRegistForm form, Errors errors) {
        if (!Objects.equals(form.getPassword(), form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "validate.message.PasswordMismatch");
        }
    }
}
