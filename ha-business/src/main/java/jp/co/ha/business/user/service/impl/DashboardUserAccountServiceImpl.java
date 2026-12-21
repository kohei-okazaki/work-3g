package jp.co.ha.business.user.service.impl;

import static jp.co.ha.business.exception.BusinessErrorCode.USER_REGIST_ERROR;
import static jp.co.ha.business.exception.BusinessErrorCode.USER_UPDATE_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.RUNTIME_ERROR;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.time.LocalDate;
import java.time.Period;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.component.UserWriteTransaction.WriteFailure;
import jp.co.ha.business.db.crud.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingWriteService;
import jp.co.ha.business.db.crud.UserHealthGoalSelectService;
import jp.co.ha.business.db.crud.UserHealthGoalWriteService;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.business.user.service.DashboardUserAccountService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.common.io.encodeanddecode.annotation.Sha256;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 一般利用者の検索、登録と設定変更を担当する業務サービス。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserAccountServiceImpl implements DashboardUserAccountService {

    /** 登録時のAPIキーを生成するハッシュ処理 */
    private final HashEncoder apiKeyEncoder;
    /** 一般ユーザと管理者で共通のパスワード保存処理 */
    private final PasswordEncoder passwordEncoder;
    /** 利用者の登録と更新 */
    private final DashboardUserInfoWriteService dashboardUserInfoWriteService;
    /** ログイン情報の照合や更新前のアカウント情報取得に使用するサービス */
    private final DashboardUserInfoSearchService dashboardUserInfoSearchService;
    /** 出力設定の登録と更新 */
    private final HealthInfoFileSettingWriteService healthInfoFileSettingWriteService;
    /** ユーザの健康情報ファイル設定を取得するサービス */
    private final HealthInfoFileSettingSearchService healthInfoFileSettingSearchService;
    /** 目標の登録と更新 */
    private final UserHealthGoalWriteService userHealthGoalWriteService;
    /** 目標変更時に有効な目標体重を取得するサービス */
    private final UserHealthGoalSelectService userHealthGoalSelectService;
    /** アカウントと関連する設定・目標の更新を同じトランザクションで確定する処理 */
    private final UserWriteTransaction userWriteTransaction;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param apiKeyEncoder
     *     登録時のAPIキーを生成するハッシュ処理
     * @param passwordEncoder
     *     一般ユーザと管理者で共通のパスワード保存処理
     * @param dashboardUserInfoWriteService
     *     利用者の登録と更新
     * @param dashboardUserInfoSearchService
     *     ログイン情報の照合や更新前のアカウント情報取得に使用するサービス
     * @param healthInfoFileSettingWriteService
     *     出力設定の登録と更新
     * @param healthInfoFileSettingSearchService
     *     ユーザの健康情報ファイル設定を取得するサービス
     * @param userHealthGoalWriteService
     *     目標の登録と更新
     * @param userHealthGoalSelectService
     *     目標変更時に有効な目標体重を取得するサービス
     * @param userWriteTransaction
     *     アカウントと関連する設定・目標の更新を同じトランザクションで確定する処理
     */
    public DashboardUserAccountServiceImpl(@Sha256 HashEncoder apiKeyEncoder,
            PasswordEncoder passwordEncoder,
            DashboardUserInfoWriteService dashboardUserInfoWriteService,
            DashboardUserInfoSearchService dashboardUserInfoSearchService,
            HealthInfoFileSettingWriteService healthInfoFileSettingWriteService,
            HealthInfoFileSettingSearchService healthInfoFileSettingSearchService,
            UserHealthGoalWriteService userHealthGoalWriteService,
            UserHealthGoalSelectService userHealthGoalSelectService,
            UserWriteTransaction userWriteTransaction) {
        this.apiKeyEncoder = apiKeyEncoder;
        this.passwordEncoder = passwordEncoder;
        this.dashboardUserInfoWriteService = dashboardUserInfoWriteService;
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
        this.healthInfoFileSettingWriteService = healthInfoFileSettingWriteService;
        this.healthInfoFileSettingSearchService = healthInfoFileSettingSearchService;
        this.userHealthGoalWriteService = userHealthGoalWriteService;
        this.userHealthGoalSelectService = userHealthGoalSelectService;
        this.userWriteTransaction = userWriteTransaction;
    }

    @Override
    public Optional<CompositeUser> findWithSettingsById(Long seqUserId) {
        return dashboardUserInfoSearchService.findWithSettingsById(seqUserId);
    }

    @Override
    public int getAge(LocalDate birthDate) throws BusinessException {

        LocalDate sysDate = DateTimeUtil.getSysDate().toLocalDate();

        if (birthDate.isAfter(sysDate)) {
            throw new BusinessException(RUNTIME_ERROR,
                    "birthDate > システム日付のため、データ不正. birthDate=" + birthDate + ", sysDate="
                            + sysDate);
        }
        return Period.between(birthDate, sysDate).getYears();
    }

    @Override
    public boolean existsByMailAddress(String mailAddress) {
        return dashboardUserInfoSearchService.existsByMailAddress(mailAddress);
    }

    @Override
    public Optional<DashboardUserInfo> findByMailAddress(String mailAddress) throws BaseException {
        return dashboardUserInfoSearchService.findByMailAddress(mailAddress);
    }

    @Override
    public Optional<DashboardUserInfo> findById(Long seqUserId) {
        return dashboardUserInfoSearchService.findById(seqUserId);
    }

    @Override
    public Optional<DashboardUserInfo> findApiUsableById(Long seqUserId) {
        return dashboardUserInfoSearchService.findApiUsableById(seqUserId);
    }

    @Override
    public DashboardUserPassword prepareRegistrationPassword(String password) {
        return DashboardUserPassword.registration(password, passwordEncoder);
    }

    @Override
    public Optional<DashboardUserPassword> preparePasswordChange(Long seqUserId, String current, String password) {
        return dashboardUserInfoSearchService.findById(seqUserId)
                .filter(user -> !user.getDeleteFlag())
                .flatMap(user -> DashboardUserPassword.change(seqUserId, user.getPassword(), current, password,
                        passwordEncoder));
    }

    @Override
    public void register(DashboardUserDto dto) throws BaseException {

        try {
            userWriteTransaction.execute(() -> {
                DashboardUserInfo user = toDashboardUser(dto);
                dashboardUserInfoWriteService.create(user);
                healthInfoFileSettingWriteService.create(toHealthInfoFileSetting(user));
                userHealthGoalWriteService.create(toGoal(user, dto));
                return null;
            });
        } catch (WriteFailure e) {
            throw new BusinessException(USER_REGIST_ERROR, e.getCause());
        }
    }

    @Override
    public void updateSettings(DashboardUserDto dto) throws BaseException {

        try {
            userWriteTransaction.execute(() -> {
                boolean isDelete = dto.getDeleteFlag();
                updateDashboardUser(dto);
                updateHealthInfoFileSetting(dto);
                updateUserHealthGoal(dto, isDelete);
                return null;
            });
        } catch (WriteFailure e) {
            throw new BusinessException(USER_UPDATE_ERROR, e.getCause());
        }
    }

    @Override
    public void updateSelectiveById(DashboardUserInfo entity) {
        dashboardUserInfoWriteService.updateSelectiveById(entity);
    }

    /**
     * 登録可能な属性を転記し、認証情報と初期状態をサーバ側で設定する。
     *
     * @param dto
     *     ユーザ登録DTO
     * @return ユーザ情報Entity
     * @throws BaseException
     *     APIキーの生成に失敗した場合
     */
    private DashboardUserInfo toDashboardUser(DashboardUserDto dto) throws BaseException {

        DashboardUserInfo user = new DashboardUserInfo();

        user.setMailAddress(dto.getMailAddress());
        user.setBirthDate(dto.getBirthDate());
        user.setRemarks(dto.getRemarks());

        user.setPassword(dto.getPassword().forAccount(null, null));
        user.setDeleteFlag(CommonFlag.FALSE.get());
        user.setPasswordExpire(PasswordConfig.NO_EXPIRY);
        user.setApiKey(apiKeyEncoder.encode(user.getPassword(),
                DateTimeUtil.toString(DateTimeUtil.getSysDate(), YYYYMMDDHHMMSS_NOSEP)));
        user.setGenderType(GenderType.of(dto.getGenderType()).getIntValue());

        return user;
    }

    /**
     * 健康情報ファイル設定Entityに変換する
     *
     * @param user
     *     ユーザ情報
     * @return 健康情報ファイル設定
     */
    private HealthInfoFileSetting toHealthInfoFileSetting(DashboardUserInfo user) {
        HealthInfoFileSetting entity = new HealthInfoFileSetting();
        entity.setSeqUserId(user.getSeqUserId());
        entity.setEnclosureCharFlag(CommonFlag.FALSE.get());
        entity.setHeaderFlag(CommonFlag.FALSE.get());
        entity.setFooterFlag(CommonFlag.FALSE.get());
        entity.setMaskFlag(CommonFlag.FALSE.get());
        return entity;
    }

    /**
     * ユーザ健康目標情報Entityに変換する
     *
     * @param user
     *     ユーザ情報
     * @param dto
     *     ユーザ情報DTO
     * @return ユーザ健康目標情報
     */
    private UserHealthGoal toGoal(DashboardUserInfo user, DashboardUserDto dto) {
        UserHealthGoal entity = new UserHealthGoal();
        entity.setSeqUserId(user.getSeqUserId());
        entity.setWeight(dto.getGoalWeight());
        entity.setDeleteFlag(CommonFlag.FALSE.get());
        return entity;
    }

    /**
     * APIキーと有効期限を維持し、本人が編集できる属性を更新する。
     *
     * @param dto
     *     ユーザ情報DTO
     */
    private void updateDashboardUser(DashboardUserDto dto) {

        // ユーザ情報を検索
        DashboardUserInfo currentUser = dashboardUserInfoSearchService.findById(dto.getSeqUserId()).get();

        currentUser.setMailAddress(dto.getMailAddress());
        currentUser.setBirthDate(dto.getBirthDate());
        currentUser.setDeleteFlag(dto.getDeleteFlag());
        currentUser.setRemarks(dto.getRemarks());
        currentUser.setGenderType(GenderType.of(dto.getGenderType()).getIntValue());
        currentUser.setPassword(dto.getPassword().forAccount(dto.getSeqUserId(), currentUser.getPassword()));

        // APIキーと有効期限を維持し、本人が編集できる属性を更新する。
        dashboardUserInfoWriteService.update(currentUser);
    }

    /**
     * 本人の健康情報ファイル設定の出力フラグだけを更新する。
     *
     * @param dto
     *     ユーザ情報DTO
     */
    private void updateHealthInfoFileSetting(DashboardUserDto dto) {

        // 健康情報ファイル設定情報を検索
        HealthInfoFileSetting healthInfoFileSetting = healthInfoFileSettingSearchService
                .findById(dto.getSeqUserId()).get();

        healthInfoFileSetting.setHeaderFlag(dto.getHeaderFlag());
        healthInfoFileSetting.setFooterFlag(dto.getFooterFlag());
        healthInfoFileSetting.setMaskFlag(dto.getMaskFlag());
        healthInfoFileSetting.setEnclosureCharFlag(dto.getEnclosureCharFlag());

        // 本人の健康情報ファイル設定の出力フラグだけを更新する。
        healthInfoFileSettingWriteService.update(healthInfoFileSetting);
    }

    /**
     * 目標体重が変わるときだけ基準体重を取り直す。退会時は有効な目標を無効化する。
     *
     * @param dto
     *     ユーザ情報DTO
     * @param isDelete
     *     削除フラグ
     */
    private void updateUserHealthGoal(DashboardUserDto dto, boolean isDelete) {

        var currentGoal = userHealthGoalSelectService.findEnableById(dto.getSeqUserId());
        if (!isDelete && currentGoal.isPresent()
                && currentGoal.get().getWeight().compareTo(dto.getGoalWeight()) == 0) {
            return;
        }
        currentGoal.ifPresent(userHealthGoalWriteService::updateDeleteFlag);

        if (isDelete) {
            // 削除時は再登録はせず処理終了
            return;
        }

        // 登録
        UserHealthGoal goal = new UserHealthGoal();
        goal.setSeqUserId(dto.getSeqUserId());
        goal.setWeight(dto.getGoalWeight());
        goal.setDeleteFlag(CommonFlag.FALSE.get());

        userHealthGoalWriteService.create(goal);

    }

}
