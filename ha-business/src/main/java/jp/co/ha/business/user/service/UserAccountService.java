package jp.co.ha.business.user.service;

import java.time.LocalDate;
import java.util.Optional;

import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.user.dto.UserDto;
import jp.co.ha.business.user.dto.UserPassword;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 一般利用者の検索、登録と設定変更。
 *
 * @version 1.0.0
 */
public interface UserAccountService {

    /**
     * 指定したユーザIDからユーザ複合Entityを返す
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ複合Entity
     */
    Optional<CompositeUser> getUserBySeqUserId(Long seqUserId);

    /**
     * 年齢を返す
     *
     * @param birthDate
     *     誕生日
     * @return 年齢
     * @throws BusinessException
     *     誕生日 > sydateの場合
     */
    int getAge(LocalDate birthDate) throws BusinessException;

    /**
     * 指定したメールアドレスが有効なユーザとして存在するかどうか判定する<br>
     * <ul>
     * <li>存在する場合、true</li>
     * <li>存在しない場合、false</li>
     * </ul>
     *
     * @param mailAddress
     *     メールアドレス
     * @return 判定結果
     */
    boolean isExistByMailAddress(String mailAddress);

    /**
     * メールアドレスからユーザ情報を検索する
     *
     * @param mailAddress
     *     メールアドレス
     * @return ユーザ情報
     * @throws BaseException
     *     指定したメールアドレスが未登録の場合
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
    UserPassword prepareRegistration(String password);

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
    Optional<UserPassword> prepareChange(Long seqUserId, String current, String password);

    /**
     * ユーザ情報、初期ファイル設定、健康目標を同じトランザクションで登録する。
     *
     * @param dto
     *     ユーザDTO
     * @throws BaseException
     *     登録処理に失敗した場合
     */
    void executeRegistUser(UserDto dto) throws BaseException;

    /**
     * ユーザ情報、ファイル設定、健康目標を同じトランザクションで更新する。
     *
     * @param dto
     *     ユーザDTO
     * @throws BaseException
     *     更新処理に失敗した場合
     */
    void executeUpdateUser(UserDto dto) throws BaseException;

    /**
     * 指定したユーザ情報をseq_user_id指定で更新する
     *
     * @param entity
     *     ユーザ情報
     */
    void updateUserById(DashboardUserInfo entity);

}
