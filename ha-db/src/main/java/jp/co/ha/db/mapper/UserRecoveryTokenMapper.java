package jp.co.ha.db.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.UserRecoveryToken;
import jp.co.ha.db.entity.custom.RecoveryToken;

/**
 * ユーザ回復トークンの検索・登録を行う。
 *
 * @version 1.0.0
 */
public interface UserRecoveryTokenMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(UserRecoveryToken row);

    /**
     * 発行日時の下限より新しい有効な回復トークンを取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param token
     *     回復トークン
     * @param issuedAfter
     *     発行日時の下限（含まない）
     * @return 検索結果。該当しない場合はnull
     */
    UserRecoveryToken findActiveByUserAndToken(
            @Param("seqUserId") Long seqUserId,
            @Param("token") String token,
            @Param("issuedAfter") LocalDateTime issuedAfter);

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
