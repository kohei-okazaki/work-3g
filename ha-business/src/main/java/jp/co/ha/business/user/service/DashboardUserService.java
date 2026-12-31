package jp.co.ha.business.user.service;

import static jp.co.ha.business.exception.BusinessErrorCode.USER_REGIST_ERROR;
import static jp.co.ha.business.exception.BusinessErrorCode.USER_UPDATE_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.RUNTIME_ERROR;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.service.AiHealthRetentionService;
import jp.co.ha.business.db.crud.AiHealthInvalidationService;
import jp.co.ha.business.component.UserWriteTransaction.WriteFailure;
import jp.co.ha.business.component.UserWriteTransaction;
import jp.co.ha.business.config.PasswordConfig;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.db.crud.DashboardUserInfoWriteService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.HealthInfoFileSettingWriteService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.UserHealthGoalSelectService;
import jp.co.ha.business.db.crud.UserHealthGoalWriteService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.type.GenderType;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 一般利用者の検索、登録と設定変更を担当する業務サービス。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserService {

    /** 一般ユーザと管理者で共通のパスワード保存処理 */
    private final PasswordEncoder passwordEncoder;
    /** 利用者の登録と更新 */
    private final DashboardUserInfoWriteService dashboardUserInfoWriteService;
    /** ログイン情報の照合や更新前の一般利用者情報取得に使用するサービス */
    private final DashboardUserInfoSearchService dashboardUserInfoSearchService;
    /** 出力設定の登録と更新 */
    private final HealthInfoFileSettingWriteService healthInfoFileSettingWriteService;
    /** ユーザの健康情報ファイル設定を取得するサービス */
    private final HealthInfoFileSettingSearchService healthInfoFileSettingSearchService;
    /** 目標の登録と更新 */
    private final UserHealthGoalWriteService userHealthGoalWriteService;
    /** 目標変更時に有効な目標体重を取得するサービス */
    private final UserHealthGoalSelectService userHealthGoalSelectService;
    /** 変更する目標の基準となる最新の記録 */
    private final HealthInfoSearchService healthInfoSearchService;
    /** 一般利用者と関連する設定・目標の更新を同じトランザクションで確定する処理 */
    private final UserWriteTransaction userWriteTransaction;
    /** 退会時の分析失効と未精算額の保全 */
    private final AiHealthRetentionService retentionService;
    /** 健康目標の変更に伴う本文消去 */
    private final AiHealthInvalidationService invalidationService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param passwordEncoder
     *     一般ユーザと管理者で共通のパスワード保存処理
     * @param dashboardUserInfoWriteService
     *     利用者の登録と更新
     * @param dashboardUserInfoSearchService
     *     ログイン情報の照合や更新前の一般利用者情報取得に使用するサービス
     * @param healthInfoFileSettingWriteService
     *     出力設定の登録と更新
     * @param healthInfoFileSettingSearchService
     *     ユーザの健康情報ファイル設定を取得するサービス
     * @param userHealthGoalWriteService
     *     目標の登録と更新
     * @param userHealthGoalSelectService
     *     目標変更時に有効な目標体重を取得するサービス
     * @param healthInfoSearchService
     *     最新の測定値の取得
     * @param retentionService
     *     退会時の分析履歴と料金の処理
     * @param invalidationService
     *     健康目標の変更による無効化
     * @param userWriteTransaction
     *     一般利用者と関連する設定・目標の更新を同じトランザクションで確定する処理
     */
    public DashboardUserService(PasswordEncoder passwordEncoder,
            DashboardUserInfoWriteService dashboardUserInfoWriteService,
            DashboardUserInfoSearchService dashboardUserInfoSearchService,
            HealthInfoFileSettingWriteService healthInfoFileSettingWriteService,
            HealthInfoFileSettingSearchService healthInfoFileSettingSearchService,
            UserHealthGoalWriteService userHealthGoalWriteService,
            UserHealthGoalSelectService userHealthGoalSelectService,
            HealthInfoSearchService healthInfoSearchService,
            AiHealthRetentionService retentionService, AiHealthInvalidationService invalidationService,
            UserWriteTransaction userWriteTransaction) {
        this.passwordEncoder = passwordEncoder;
        this.dashboardUserInfoWriteService = dashboardUserInfoWriteService;
        this.dashboardUserInfoSearchService = dashboardUserInfoSearchService;
        this.healthInfoFileSettingWriteService = healthInfoFileSettingWriteService;
        this.healthInfoFileSettingSearchService = healthInfoFileSettingSearchService;
        this.userHealthGoalWriteService = userHealthGoalWriteService;
        this.userHealthGoalSelectService = userHealthGoalSelectService;
        this.healthInfoSearchService = healthInfoSearchService;
        this.userWriteTransaction = userWriteTransaction;
        this.retentionService = retentionService;
        this.invalidationService = invalidationService;
    }

    /**
     * 未削除の利用者をファイル出力設定、健康目標と一緒に取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 設定を含む利用者情報。該当する利用者がいなければ空
     */
    public Optional<CompositeUser> findWithSettingsById(Long seqUserId) {
        return dashboardUserInfoSearchService.findWithSettingsById(seqUserId);
    }

    /**
     * 年齢を返す
     *
     * @param birthDate
     *     誕生日
     * @return 年齢
     * @throws BusinessException
     *     生年月日がシステム日付より後の場合
     */
    public int getAge(LocalDate birthDate) throws BusinessException {

        LocalDate sysDate = DateTimeUtil.getSysDate().toLocalDate();

        if (birthDate.isAfter(sysDate)) {
            throw new BusinessException(RUNTIME_ERROR,
                    "birthDate > システム日付のため、データ不正. birthDate=" + birthDate + ", sysDate="
                            + sysDate);
        }
        return Period.between(birthDate, sysDate).getYears();
    }

    /**
     * 登録先のメールアドレスを未削除の利用者が使っているか確認する。
     *
     * @param mailAddress
     *     メールアドレス
     * @return 使用中の場合はtrue
     */
    public boolean existsByMailAddress(String mailAddress) {
        return dashboardUserInfoSearchService.existsByMailAddress(mailAddress);
    }

    /**
     * メールアドレスからユーザ情報を検索する
     *
     * @param mailAddress
     *     メールアドレス
     * @return 未削除の利用者情報。該当する利用者がいなければ空
     * @throws BaseException
     *     利用者の検索に失敗した場合
     */
    public Optional<DashboardUserInfo> findByMailAddress(String mailAddress) throws BaseException {
        return dashboardUserInfoSearchService.findByMailAddress(mailAddress);
    }

    /**
     * 指定したユーザIDからユーザ情報を検索する
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報
     */
    public Optional<DashboardUserInfo> findById(Long seqUserId) {
        return dashboardUserInfoSearchService.findById(seqUserId);
    }

    /**
     * 指定したユーザIDからAPIを利用可能なユーザ情報を検索する<br>
     * 未削除かつパスワード有効期限がシステム日付以降のユーザを対象とする
     *
     * @param seqUserId
     *     ユーザID
     * @return APIを利用可能なユーザ情報
     */
    public Optional<DashboardUserInfo> findApiUsableById(Long seqUserId) {
        return dashboardUserInfoSearchService.findApiUsableById(seqUserId);
    }

    /**
     * 新規登録のパスワードを検証して保存用に変換する。
     *
     * @param password
     *     新規パスワード
     * @return 登録確認結果
     */
    public DashboardUserPassword prepareRegistrationPassword(String password) {
        return DashboardUserPassword.registration(password, passwordEncoder);
    }

    /**
     * 現パスワードを照合し、設定変更の準備を行う。
     *
     * @param seqUserId
     *     認証本人のID
     * @param current
     *     現在のパスワード
     * @param password
     *     新しいパスワード
     * @return 本人確認と検証に成功した場合は変更確認結果
     */
    public Optional<DashboardUserPassword> preparePasswordChange(Long seqUserId, String current, String password) {
        return dashboardUserInfoSearchService.findById(seqUserId)
                .filter(user -> !user.getDeleteFlag())
                .flatMap(user -> DashboardUserPassword.change(seqUserId, user.getPassword(), current, password,
                        passwordEncoder));
    }

    /**
     * ユーザ情報、初期ファイル設定、健康目標を同じトランザクションで登録する。
     *
     * @param dto
     *     ユーザDTO
     * @throws BaseException
     *     登録処理に失敗した場合
     */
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

    /**
     * ユーザ情報、ファイル設定、健康目標を同じトランザクションで更新する。
     *
     * @param dto
     *     ユーザDTO
     * @throws BaseException
     *     更新処理に失敗した場合
     */
    public void updateSettings(DashboardUserDto dto) throws BaseException {

        try {
            userWriteTransaction.execute(() -> {
                boolean isDelete = dto.getDeleteFlag();
                updateDashboardUser(dto);
                if (isDelete) {
                    retentionService.withdraw(dto.getSeqUserId());
                }
                updateHealthInfoFileSetting(dto);
                updateUserHealthGoal(dto, isDelete);
                return null;
            });
        } catch (WriteFailure e) {
            throw new BusinessException(USER_UPDATE_ERROR, e.getCause());
        }
    }

    /**
     * 管理サイトから指定された利用者情報のうち、値が設定された項目だけを更新する。
     *
     * @param entity
     *     ユーザ情報
     */
    @Transactional
    public void updateSelectiveById(DashboardUserInfo entity) {
        dashboardUserInfoWriteService.updateSelectiveById(entity);
        if (Boolean.TRUE.equals(entity.getDeleteFlag())) {
            retentionService.withdraw(entity.getSeqUserId());
        }
    }

    /**
     * 登録可能な属性を転記し、認証情報と初期状態をサーバ側で設定する。
     *
     * @param dto
     *     ユーザ登録DTO
     * @return ユーザ情報Entity
     */
    private DashboardUserInfo toDashboardUser(DashboardUserDto dto) {

        DashboardUserInfo user = new DashboardUserInfo();

        user.setMailAddress(dto.getMailAddress());
        user.setBirthDate(dto.getBirthDate());
        user.setRemarks(dto.getRemarks());

        user.setPassword(dto.getPassword().forDashboardUser(null, null));
        user.setDeleteFlag(CommonFlag.FALSE.get());
        user.setPasswordExpire(PasswordConfig.NO_EXPIRY);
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
        currentUser.setPassword(dto.getPassword().forDashboardUser(dto.getSeqUserId(), currentUser.getPassword()));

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
     * 変更した目標だけ最新記録を基準にする。退会時は有効な目標を無効化する。
     *
     * @param dto
     *     ユーザ情報DTO
     * @param isDelete
     *     削除フラグ
     */
    private void updateUserHealthGoal(DashboardUserDto dto, boolean isDelete) {

        var currentGoal = userHealthGoalSelectService.findEnableById(dto.getSeqUserId());
        UserHealthGoal previous = currentGoal.orElseGet(UserHealthGoal::new);
        if (!isDelete && currentGoal.isPresent()
                && same(previous.getWeight(), dto.getGoalWeight())
                && same(previous.getBodyFatPercentage(), dto.getGoalBodyFatPercentage())
                && same(previous.getMuscleMass(), dto.getGoalMuscleMass())
                && same(previous.getWaistCircumference(), dto.getGoalWaistCircumference())) {
            return;
        }
        if (!isDelete) {
            var effective = previous.getRegDate();
            invalidationService.goals(dto.getSeqUserId(), effective == null ? null : effective.toLocalDate());
        }
        currentGoal.ifPresent(userHealthGoalWriteService::updateDeleteFlag);

        if (isDelete) {
            // 削除時は再登録はせず処理終了
            return;
        }

        // 登録
        UserHealthGoal goal = new UserHealthGoal();
        goal.setSeqUserId(dto.getSeqUserId());
        var recent = healthInfoSearchService.findBySeqUserId(dto.getSeqUserId(), new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", SortType.DESC)
                .orderBy("SEQ_HEALTH_INFO_ID", SortType.DESC).limit(1).build());
        var latest = recent.isEmpty() ? new HealthInfo() : recent.getFirst();
        goal.setWeight(dto.getGoalWeight());
        goal.setBaselineWeight(baseline(goal.getWeight(), previous.getWeight(),
                previous.getBaselineWeight(), latest.getWeight()));
        goal.setBodyFatPercentage(dto.getGoalBodyFatPercentage());
        goal.setBaselineBodyFatPercentage(baseline(goal.getBodyFatPercentage(), previous.getBodyFatPercentage(),
                previous.getBaselineBodyFatPercentage(), latest.getBodyFatPercentage()));
        goal.setMuscleMass(dto.getGoalMuscleMass());
        goal.setBaselineMuscleMass(baseline(goal.getMuscleMass(), previous.getMuscleMass(),
                previous.getBaselineMuscleMass(), latest.getMuscleMass()));
        goal.setWaistCircumference(dto.getGoalWaistCircumference());
        goal.setBaselineWaistCircumference(baseline(goal.getWaistCircumference(), previous.getWaistCircumference(),
                previous.getBaselineWaistCircumference(), latest.getWaistCircumference()));
        goal.setDeleteFlag(CommonFlag.FALSE.get());

        userHealthGoalWriteService.create(goal);

    }


    /**
     * 未設定同士および桁数だけの違いを同じ目標として扱う。
     *
     * @param left
     *     旧目標
     * @param right
     *     新目標
     * @return 同じ目標ならtrue
     */
    private static boolean same(BigDecimal left, BigDecimal right) {
        return left == null ? right == null : right != null && left.compareTo(right) == 0;
    }

    /**
     * 目標を変更した時点での最新測定値を保持する。
     *
     * @param target
     *     新目標
     * @param previous
     *     旧目標
     * @param baseline
     *     以前の基準
     * @param latest
     *     最新の実測値
     * @return 基準値。解除時はnull
     */
    private static BigDecimal baseline(BigDecimal target, BigDecimal previous,
            BigDecimal baseline, BigDecimal latest) {
        if (target == null) {
            return null;
        }
        return same(previous, target) ? baseline : latest;
    }
}
