package jp.co.ha.business.db.crud.read;

import java.time.LocalDateTime;
import java.util.List;

import jp.co.ha.db.entity.custom.RecoveryAccount;
import jp.co.ha.db.entity.custom.RecoveryMailRequest;
import jp.co.ha.db.entity.custom.RecoveryToken;

/**
 * 回復処理で使用するユーザ情報、トークンと送信依頼を取得する。
 * 行ロックを伴う検索は呼び出し元のトランザクション内で実行する。
 *
 * @version 1.0.0
 */
public interface AccountRecoverySearchService {

    /**
     * 送信対象が1件に確定できるよう、該当する有効なユーザを最大2件取得する。
     *
     * @param address
     *     暗号化された検索用アドレス
     * @return 完全一致したユーザの一覧
     */
    List<RecoveryAccount> findByAddress(String address);

    /**
     * 論理削除されていないユーザの回復に必要な情報を取得する。
     *
     * @param userId
     *     ユーザID
     * @return 有効なアカウント。存在しない場合はnull
     */
    RecoveryAccount findActiveAccount(long userId);

    /**
     * パスワード更新に先立って対象の有効なユーザ行をロックする。
     *
     * @param userId
     *     ユーザID
     * @return ロックしたアカウント。存在しない場合はnull
     */
    RecoveryAccount lockActiveAccount(long userId);

    /**
     * ログイン認証済みの保存値が現在も一致する場合に、最新の回復バージョンを取得する。
     *
     * @param userId
     *     認証したユーザID
     * @param passwordHash
     *     認証時に照合した保存用ハッシュ
     * @return ログインに記録する回復バージョン。一致しない場合はnull
     */
    Long findLoginVersion(long userId, String passwordHash);

    /**
     * セッションの有効性判定に必要な現在の回復バージョンだけを取得する。
     *
     * @param userId
     *     ログインセッションのユーザID
     * @return 現在の回復バージョン。無効なユーザの場合はnull
     */
    Long findCurrentVersion(long userId);

    /**
     * メールリンクの照合用に対象とダイジェストの両方が一致する回復トークンを取得する。
     *
     * @param userId
     *     リンクの対象ユーザID
     * @param digest
     *     メールに含まれるトークンのダイジェスト
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    RecoveryToken findValidTokenByDigest(long userId, byte[] digest);

    /**
     * 回復セッションで使用中のトークンが現在も有効か確認する。
     *
     * @param tokenId
     *     セッションに保持したトークン行ID
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    RecoveryToken findValidToken(long tokenId);

    /**
     * ユーザ行に続いて回復トークン行をロックする。
     *
     * @param tokenId
     *     セッションに保持したトークン行ID
     * @return ロックした未消費の新方式トークン。該当なしの場合はnull
     */
    RecoveryToken lockToken(long tokenId);

    /**
     * 送信を開始できる依頼を1件ロックし、他の処理が保持する行は読み飛ばす。
     *
     * @return 取得できた送信依頼。該当なしの場合はnull
     */
    RecoveryMailRequest lockNextRequest();

    /**
     * 加算と同じトランザクションで現在の試行回数を取得する。
     *
     * @param action
     *     制限する操作
     * @param key
     *     対象の識別値
     * @param window
     *     集計開始時刻
     * @return 現在の試行回数
     */
    int getAttempts(String action, byte[] key, LocalDateTime window);
}
