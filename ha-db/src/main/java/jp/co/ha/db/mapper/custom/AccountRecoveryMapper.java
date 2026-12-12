package jp.co.ha.db.mapper.custom;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.custom.RecoveryAccount;
import jp.co.ha.db.entity.custom.RecoveryToken;

/**
 * パスワード再設定に必要なユーザ情報、回復トークンとその消費状態を読み書きする。
 *
 * @version 1.0.0
 */
public interface AccountRecoveryMapper {

    /**
     * 送信対象が1件に確定できるよう、該当する有効なユーザを最大2件取得する。
     *
     * @param address
     *     暗号化された検索用アドレス
     * @return 完全一致したユーザの一覧
     */
    List<RecoveryAccount> findByAddress(@Param("address") String address);

    /**
     * 論理削除されていないユーザの回復に必要な情報を取得する。
     *
     * @param userId
     *     ユーザID
     * @return 有効なアカウント。存在しない場合はnull
     */
    RecoveryAccount findActiveAccount(@Param("userId") long userId);

    /**
     * パスワード更新に先立って対象の有効なユーザ行をロックする。
     *
     * @param userId
     *     ユーザID
     * @return ロックしたアカウント。存在しない場合はnull
     */
    RecoveryAccount lockActiveAccount(@Param("userId") long userId);

    /**
     * ログイン認証済みの保存値が現在も一致する場合に、最新の回復バージョンを取得する。
     *
     * @param userId
     *     認証したユーザID
     * @param passwordHash
     *     認証時に照合した保存用ハッシュ
     * @return ログインに記録する回復バージョン。一致しない場合はnull
     */
    Long findLoginVersion(@Param("userId") long userId,
            @Param("passwordHash") String passwordHash);

    /**
     * セッションの有効性判定に必要な現在の回復バージョンだけを取得する。
     *
     * @param userId
     *     ログインセッションのユーザID
     * @return 現在の回復バージョン。無効なユーザの場合はnull
     */
    Long findCurrentVersion(@Param("userId") long userId);

    /**
     * 平文のリンク情報を含めずに回復トークンを登録する。
     *
     * @param userId
     *     トークンの対象ユーザID
     * @param digest
     *     URLトークンのSHA-256ダイジェスト
     * @param version
     *     発行時の回復バージョン
     * @param addressFingerprint
     *     発行時の登録アドレスの識別値
     * @param issuedAt
     *     発行日をメール件名と共有するシステム日時
     * @return 挿入した行数
     */
    int insertToken(@Param("userId") long userId, @Param("digest") byte[] digest,
            @Param("version") long version,
            @Param("addressFingerprint") String addressFingerprint,
            @Param("issuedAt") LocalDateTime issuedAt);

    /**
     * メールリンクの照合用に対象とダイジェストの両方が一致する回復トークンを取得する。
     *
     * @param userId
     *     リンクの対象ユーザID
     * @param digest
     *     メールに含まれるトークンのダイジェスト
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    RecoveryToken findValidTokenByDigest(@Param("userId") long userId, @Param("digest") byte[] digest);

    /**
     * 回復セッションで使用中のトークンが現在も有効か確認する。
     *
     * @param tokenId
     *     セッションに保持したトークン行ID
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    RecoveryToken findValidToken(@Param("tokenId") long tokenId);

    /**
     * ユーザ行に続いて回復トークン行をロックする。
     *
     * @param tokenId
     *     セッションに保持したトークン行ID
     * @return ロックした未消費の新方式トークン。該当なしの場合はnull
     */
    RecoveryToken lockToken(@Param("tokenId") long tokenId);

    /**
     * 回復バージョンが変わっていない対象のパスワードを更新する。
     *
     * @param userId
     *     対象ユーザID
     * @param version
     *     更新直前の回復バージョン
     * @param passwordHash
     *     確認済みの保存用ハッシュ
     * @return 更新した行数
     */
    int resetPassword(@Param("userId") long userId, @Param("version") long version,
            @Param("passwordHash") String passwordHash);

    /**
     * 対象が一致する有効な未消費トークンに消費日時を設定する。
     *
     * @param tokenId
     *     更新対象のトークン行ID
     * @param userId
     *     更新対象のユーザID
     * @return 更新した行数
     */
    int consumeToken(@Param("tokenId") long tokenId, @Param("userId") long userId);

    /**
     * 送信が明示的に拒否されたメールのトークンを失効させる。
     *
     * @param digest
     *     送信依頼で発行したトークンのダイジェスト
     */
    void revokeUnsentToken(@Param("digest") byte[] digest);

    /**
     * 有効期限を過ぎた新方式トークンを少量ずつ削除する。
     */
    void deleteExpiredTokens();
}
