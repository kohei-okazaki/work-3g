package jp.co.ha.business.user.service;

import java.time.LocalDate;
import java.util.Optional;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.dto.DashboardUserDto;
import jp.co.ha.business.user.dto.DashboardUserPassword;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * ダッシュボード利用者のアカウントを検索し、登録と設定変更を行う。
 *
 * @version 1.0.0
 */
public interface DashboardUserAccountService {

    /**
     * 未削除の利用者をファイル出力設定、健康目標と一緒に取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 設定を含む利用者情報。該当する利用者がいなければ空
     */
    Optional<CompositeUser> findWithSettingsById(Long seqUserId);

    /**
     * 年齢を返す
     *
     * @param birthDate
     *     誕生日
     * @return 年齢
     * @throws BusinessException
     *     生年月日がシステム日付より後の場合
     */
    int getAge(LocalDate birthDate) throws BusinessException;

    /**
     * 登録先のメールアドレスを未削除の利用者が使っているか確認する。
     *
     * @param mailAddress
     *     メールアドレス
     * @return 使用中の場合はtrue
     */
    boolean existsByMailAddress(String mailAddress);

    /**
     * メールアドレスからユーザ情報を検索する
     *
     * @param mailAddress
     *     メールアドレス
     * @return 未削除の利用者情報。該当する利用者がいなければ空
     * @throws BaseException
     *     利用者の検索に失敗した場合
     */
    Optional<DashboardUserInfo> findByMailAddress(String mailAddress) throws BaseException;

    /**
     * 指定したユーザIDからユーザ情報を検索する
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報
     */
    Optional<DashboardUserInfo> findById(Long seqUserId);

    /**
     * 指定したユーザIDからAPIを利用可能なユーザ情報を検索する<br>
     * 未削除かつパスワード有効期限がシステム日付以降のユーザを対象とする
     *
     * @param seqUserId
     *     ユーザID
     * @return APIを利用可能なユーザ情報
     */
    Optional<DashboardUserInfo> findApiUsableById(Long seqUserId);

    /**
     * 新規登録のパスワードを検証して保存用に変換する。
     *
     * @param password
     *     新規パスワード
     * @return 登録確認結果
     */
    DashboardUserPassword prepareRegistrationPassword(String password);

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
    Optional<DashboardUserPassword> preparePasswordChange(Long seqUserId, String current, String password);

    /**
     * ユーザ情報、初期ファイル設定、健康目標を同じトランザクションで登録する。
     *
     * @param dto
     *     ユーザDTO
     * @throws BaseException
     *     登録処理に失敗した場合
     */
    void register(DashboardUserDto dto) throws BaseException;

    /**
     * ユーザ情報、ファイル設定、健康目標を同じトランザクションで更新する。
     *
     * @param dto
     *     ユーザDTO
     * @throws BaseException
     *     更新処理に失敗した場合
     */
    void updateSettings(DashboardUserDto dto) throws BaseException;

    /**
     * 管理サイトから指定された利用者情報のうち、値が設定された項目だけを更新する。
     *
     * @param entity
     *     ユーザ情報
     */
    void updateSelectiveById(DashboardUserInfo entity);

}
