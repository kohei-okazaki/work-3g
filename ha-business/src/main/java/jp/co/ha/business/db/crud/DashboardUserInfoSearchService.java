package jp.co.ha.business.db.crud;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * ダッシュボード利用者のアカウントを検索、集計する。
 *
 * @version 1.0.0
 */
public interface DashboardUserInfoSearchService {

    /**
     * ユーザIDからユーザ情報を検索する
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
     * 未削除の利用者をファイル出力設定、健康目標と一緒に取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 設定を含む利用者情報。該当する利用者がいなければ空
     */
    Optional<CompositeUser> findWithSettingsById(Long seqUserId);

    /**
     * メールアドレスからユーザ情報を検索する
     *
     * @param mailAddress
     *     メールアドレス
     * @return ユーザ情報
     */
    Optional<DashboardUserInfo> findByMailAddress(String mailAddress);

    /**
     * 指定したメールアドレスを未削除の利用者が使っているか確認する。
     *
     * @param mailAddress
     *     メールアドレス
     * @return 使用中の場合はtrue
     */
    boolean existsByMailAddress(String mailAddress);

    /**
     * ユーザ情報と健康情報ファイル設定の複合Entityのリストを検索する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return ユーザ情報と健康情報ファイル設定の複合Entityのリスト
     */
    List<CompositeUser> findAll(SelectOption selectOption);

    /**
     * 対象月のダッシュボード利用者の登録件数を日別に集計する。
     *
     * @param from
     *     登録日時(開始)
     * @param to
     *     登録日時(終了)
     * @return 日別登録件数
     */
    List<CompositeMonthlyRegData> findMonthly(LocalDateTime from, LocalDateTime to);

    /**
     * 指定されたユーザIDと一致するユーザ情報の件数を返す
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報の件数
     */
    long countBySeqUserId(Long seqUserId);

}
