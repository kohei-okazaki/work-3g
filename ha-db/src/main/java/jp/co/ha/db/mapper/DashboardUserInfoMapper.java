package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * DASHBOARD_USER_INFO の検索・集計・登録・更新・削除を行う。
 *
 * @version 1.0.0
 */
public interface DashboardUserInfoMapper {

    /**
     * 全列を指定して登録し、DBが採番した主キーをrowのseqUserIdに書き戻す。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(DashboardUserInfo row);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(DashboardUserInfo row);

    /**
     * 主キーで指定した行の主キー以外の列を更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKey(DashboardUserInfo row);

    /**
     * 月次グラフ用に、期間内に登録のある日ごとに未削除のユーザを数える。
     *
     * @param from
     *     登録日時の下限（含む）
     * @param to
     *     登録日時の上限（含む）
     * @return 登録日昇順の日別件数
     */
    List<CompositeMonthlyRegData> selectUserByRegDate(
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * 未削除のユーザを数える。IDがnullなら全件を対象とする。
     *
     * @param seqUserId
     *     ユーザID
     * @return 該当件数
     */
    long countActive(@Param("seqUserId") Long seqUserId);

    /**
     * IDで未削除のユーザを取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 検索結果。該当しない場合はnull
     */
    DashboardUserInfo findActiveById(@Param("seqUserId") Long seqUserId);

    /**
     * パスワード期限内の有効なAPI利用者を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param today
     *     判定日
     * @return 検索結果。該当しない場合はnull
     */
    DashboardUserInfo findApiUsableById(@Param("seqUserId") Long seqUserId, @Param("today") LocalDate today);

    /**
     * 暗号化済みメールアドレスに一致する有効なユーザを取得する。
     *
     * @param address
     *     暗号化済みメールアドレス
     * @return 検索結果。該当しない場合はnull
     */
    DashboardUserInfo findActiveByMailAddress(@Param("address") String address);

    /**
     * 暗号化済みメールアドレスに一致する有効なユーザを数える。
     *
     * @param address
     *     暗号化済みメールアドレス
     * @return 該当件数
     */
    long countActiveByMailAddress(@Param("address") String address);

    /**
     * 保存期限を過ぎた論理削除済みの行を削除する。
     *
     * @param updateDate
     *     更新日時の上限（含む）
     * @return 削除件数
     */
    int deleteExpired(@Param("updateDate") LocalDateTime updateDate);

    /**
     * ユーザ情報と健康情報ファイル設定の複合Entityを返す
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報と健康情報ファイル設定の複合Entity
     */
    CompositeUser findActiveDetail(@Param("seqUserId") Long seqUserId);

    /**
     * 未削除の一覧を関連情報とともに取得する。
     *
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<CompositeUser> findActiveDetails(@Param("option") SelectOption option);

    /**
     * ページングされたユーザ情報リストを検索する
     *
     * @return ユーザ情報リスト
     */
    List<CompositeUser> selectAnalysisTarget();

    /**
     * 送信対象が1件に確定できるよう、該当する有効なユーザを最大2件取得する。
     *
     * @param address
     *     検索用の暗号化済みメールアドレス
     * @return 完全一致したユーザの一覧
     */
    List<DashboardUserRecoveryInfo> findByAddress(@Param("address") String address);

    /**
     * 論理削除されていないユーザの回復に必要な情報を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 有効な一般利用者。存在しない場合はnull
     */
    DashboardUserRecoveryInfo findActiveDashboardUser(@Param("seqUserId") long seqUserId);

    /**
     * パスワード更新に先立って対象の有効なユーザ行をロックする。
     *
     * @param seqUserId
     *     ユーザID
     * @return ロックした一般利用者。存在しない場合はnull
     */
    DashboardUserRecoveryInfo lockActiveDashboardUser(@Param("seqUserId") long seqUserId);

    /**
     * 同意行がない初回登録も本人単位で直列化し、認証情報やアドレスを取得しない。
     *
     * @param seqUserId
     *     一般利用者ID
     * @return 有効な本人のID。該当なしはnull
     */
    Long lockActiveSeqUserId(@Param("seqUserId") long seqUserId);

    /**
     * ログイン認証済みの保存値が現在も一致する場合に、最新の回復バージョンを取得する。
     *
     * @param seqUserId
     *     認証したユーザID
     * @param passwordHash
     *     認証時に照合したパスワード（保存用ハッシュ値）
     * @param encryptedAddress
     *     認証時のメールアドレス（暗号化済み）
     * @return ログインに記録する回復バージョン。一致しない場合はnull
     */
    Long findLoginVersion(@Param("seqUserId") long seqUserId,
            @Param("passwordHash") String passwordHash,
            @Param("encryptedAddress") String encryptedAddress);

    /**
     * セッションの有効性判定に必要な現在の回復バージョンだけを取得する。
     *
     * @param seqUserId
     *     ログインセッションのユーザID
     * @return 現在の回復バージョン。無効なユーザの場合はnull
     */
    Long findCurrentVersion(@Param("seqUserId") long seqUserId);

    /**
     * 回復バージョンが変わっていない対象のパスワードを更新する。
     *
     * @param seqUserId
     *     対象ユーザID
     * @param version
     *     更新直前のパスワード再設定の世代
     * @param passwordHash
     *     確認済みのパスワード（保存用ハッシュ値）
     * @return 更新した行数
     */
    int resetPassword(@Param("seqUserId") long seqUserId, @Param("version") long version,
            @Param("passwordHash") String passwordHash);

    /**
     * 退会者を含め本人を固定して分析の後処理と退会を直列化する。
     *
     * @param seqUserId
     *     本人のID
     * @return 退会済みならtrue、行なしはnull
     */
    Boolean lockDeleteFlag(@Param("seqUserId") long seqUserId);
}
