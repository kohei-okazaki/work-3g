package jp.co.ha.business.recovery.service;

import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.dto.ConfirmedPassword;

/**
 * メールで照合した対象に対するパスワード再設定を進める。
 *
 * @version 1.0.0
 */
public interface DashboardUserRecoveryService {

    /**
     * 登録アドレスとバージョンが一致する有効なメールリンクを回復権限に交換する。
     *
     * @param seqUserId
     *     リンクが指定する対象ユーザID
     * @param tokenValue
     *     メールリンクから受け取ったトークン
     * @return セッションに格納できる回復権限
     * @throws RecoveryDeniedException
     *     対象またはトークンの照合に失敗した場合
     */
    RecoveryGrant openLink(long seqUserId, String tokenValue);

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
     * 確認済みの新しいパスワードを登録時と同じ方式でハッシュ化する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @param password
     *     入力検証を通過した新しいパスワード
     * @return 確認画面の表示情報とサーバだけに保持する保存用ハッシュ
     * @throws IllegalStateException
     *     DBから取得した登録アドレスを復号できない場合
     * @throws RecoveryDeniedException
     *     回復権限が無効な場合
     */
    ConfirmedPassword preparePassword(RecoveryGrant grant, String password);

    /**
     * ユーザ行とトークン行をロックし、双方に変更を反映できた場合だけ確定する。
     *
     * @param grant
     *     セッションに保持した回復権限
     * @param passwordHash
     *     確認時にサーバ側で生成した保存用ハッシュ
     * @throws RecoveryDeniedException
     *     保存形式または回復状態が無効、あるいは競合によって更新対象が確定しない場合
     */
    void resetPassword(RecoveryGrant grant, String passwordHash);
}
