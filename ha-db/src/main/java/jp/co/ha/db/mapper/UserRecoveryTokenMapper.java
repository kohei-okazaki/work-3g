package jp.co.ha.db.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.RecoveryToken;
import jp.co.ha.db.entity.UserRecoveryToken;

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
     * トークン作成日時の下限より新しい有効な回復トークンを取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @param token
     *     旧方式のトークン
     * @param issuedAfter
     *     トークン作成日時の下限（含まない）
     * @return 検索結果。該当しない場合はnull
     */
    UserRecoveryToken findActiveByUserAndToken(
            @Param("seqUserId") Long seqUserId,
            @Param("token") String token,
            @Param("issuedAfter") LocalDateTime issuedAfter);

    /**
     * 平文のリンク情報を含めずに回復トークンを登録する。
     *
     * @param seqUserId
     *     トークンの対象ユーザID
     * @param digest
     *     新方式のトークンダイジェスト（URLトークンのSHA-256）
     * @param version
     *     発行時の回復バージョン
     * @param addressFingerprint
     *     発行時の登録アドレスの識別値
     * @param issuedAt
     *     トークン作成日時。日付をメール件名にも使用する
     * @return 挿入した行数
     */
    int insertToken(@Param("seqUserId") long seqUserId, @Param("digest") byte[] digest,
            @Param("version") long version,
            @Param("addressFingerprint") String addressFingerprint,
            @Param("issuedAt") LocalDateTime issuedAt);

    /**
     * メールリンクの照合用に対象とダイジェストの両方が一致する回復トークンを取得する。
     *
     * @param seqUserId
     *     リンクの対象ユーザID
     * @param digest
     *     メールリンクの照合に使う新方式のトークンダイジェスト
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    RecoveryToken findValidTokenByDigest(@Param("seqUserId") long seqUserId, @Param("digest") byte[] digest);

    /**
     * 回復セッションで使用中のトークンが現在も有効か確認する。
     *
     * @param tokenId
     *     セッションに保持した利用者回復トークン情報ID
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    RecoveryToken findValidToken(@Param("tokenId") long tokenId);

    /**
     * ユーザ行に続いて回復トークン行をロックする。
     *
     * @param tokenId
     *     セッションに保持した利用者回復トークン情報ID
     * @return ロックした未消費の新方式トークン。該当なしの場合はnull
     */
    RecoveryToken lockToken(@Param("tokenId") long tokenId);

    /**
     * 対象が一致する有効な未消費トークンに消費日時を設定する。
     *
     * @param tokenId
     *     更新対象の利用者回復トークン情報ID
     * @param seqUserId
     *     更新対象のユーザID
     * @return 更新した行数
     */
    int consumeToken(@Param("tokenId") long tokenId, @Param("seqUserId") long seqUserId);

    /**
     * 送信が明示的に拒否されたメールのトークンを失効させる。
     *
     * @param digest
     *     送信依頼で発行した新方式のトークンダイジェスト
     */
    void revokeUnsentToken(@Param("digest") byte[] digest);

    /**
     * 有効期限を過ぎた新方式トークンを少量ずつ削除する。
     */
    void deleteExpiredTokens();
}
