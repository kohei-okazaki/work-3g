package jp.co.ha.business.recovery;

import jp.co.ha.common.exception.BaseException;

/**
 * メールで照合した対象に対するパスワード再設定を進める。
 *
 * @version 1.0.0
 */
public interface AccountRecoveryService {

    /**
     * 登録アドレスとバージョンが一致する有効なメールリンクを回復権限に交換する。
     *
     * @param userId
     *     リンクが指定する対象ユーザID
     * @param tokenValue
     *     メールリンクから受け取ったトークン
     * @return セッションに格納できる回復権限
     * @throws RecoveryDeniedException
     *     対象またはトークンの照合に失敗した場合
     */
    RecoveryGrant openLink(long userId, String tokenValue);

    /**
     * 入力や確認画面の表示前に現在の対象情報を照合する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    void checkGrant(RecoveryGrant grant);

    /**
     * 確認済みパスワードを登録アドレスに基づいてハッシュ化する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @param password
     *     入力検証を通過した新しいパスワード
     * @return 確認画面の表示情報とサーバだけに保持する保存用ハッシュ
     * @throws BaseException
     *     保存用ハッシュを生成できない場合
     * @throws IllegalStateException
     *     DBから取得した登録アドレスを復号できない場合
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    ConfirmedPassword preparePassword(RecoveryGrant grant, String password) throws BaseException;

    /**
     * ユーザ行とトークン行をロックし、双方に変更を反映できた場合だけ確定する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @param passwordHash
     *     確認時にサーバ側で生成した保存用ハッシュ
     * @throws RecoveryDeniedException
     *     回復状態が無効、または競合によって更新対象が確定しない場合
     */
    void resetPassword(RecoveryGrant grant, String passwordHash);

    /**
     * 確認後の画面表示とDB更新に必要な値を保持する。
     *
     * @param address
     *     画面に表示する登録アドレス
     * @param passwordHash
     *     サーバ側だけで使用する保存用ハッシュ
     *
     * @version 1.0.0
     */
    public record ConfirmedPassword(String address, String passwordHash) {
        @Override
        public String toString() {
            return "ConfirmedPassword";
        }
    }
}
