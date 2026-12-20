package jp.co.ha.dashboard.user.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.user.dto.UserDto;
import jp.co.ha.business.user.service.UserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.dashboard.user.form.UserRegistForm;
import jp.co.ha.dashboard.user.service.UserRegistService;

/**
 * 利用者登録フォームの確認と登録内容の変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class UserRegistServiceImpl implements UserRegistService {

    /** 利用者の照会と登録 */
    private final UserAccountService userAccountService;

    /**
     * 利用者の照会と登録を行う業務サービスを受け取る。
     *
     * @param userAccountService
     *     利用者の照会と登録
     */
    public UserRegistServiceImpl(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @Override
    public boolean isExistByMailAddress(String address) {
        return userAccountService.isExistByMailAddress(address);
    }

    @Override
    public UserDto prepare(UserRegistForm regForm) {
        UserDto dto = new UserDto();
        dto.setMailAddress(regForm.getMailAddress());
        dto.setPassword(userAccountService.prepareRegistration(regForm.getPassword()));
        dto.setRemarks(regForm.getRemarks());
        dto.setGenderType(regForm.getGenderType());
        dto.setBirthDate(regForm.getBirthDate());
        dto.setGoalWeight(regForm.getGoalWeight());

        return dto;
    }

    @Override
    public void register(UserDto dto) throws BaseException {
        userAccountService.executeRegistUser(dto);
    }
}
