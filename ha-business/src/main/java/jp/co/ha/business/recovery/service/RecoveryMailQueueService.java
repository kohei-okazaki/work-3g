package jp.co.ha.business.recovery.service;

import java.time.LocalDateTime;
import java.util.Optional;

import jp.co.ha.common.aws.AwsSesComponent.RecoveryDeliveryResult;

/**
 * 回復メールの申請を受け付け、送信依頼の状態と結果を管理する。
 *
 * @version 1.0.0
 */
public interface RecoveryMailQueueService {

    /**
     * 登録有無を調べず、発行制限を通過した申請をキューに保存する。
     *
     * @param address
     *     入力形式が正しい検索用アドレス
     * @param source
     *     サーブレットが取得した接続元
     * @throws IllegalStateException
     *     送信依頼に保存するアドレスを暗号化できない場合
     */
    void requestMail(String address, String source);

    /**
     * 接続元によるリンク照合を、全タスクで共有する上限に照らして判定する。
     *
     * @param source
     *     サーブレットが取得した接続元
     * @return 照合を続けられる場合はtrue
     */
    boolean allowLinkCheck(String source);

    /**
     * 排他的に取得した依頼の送信開始状態とトークンを同時に確定する。
     *
     * @return 確定した送信情報。送信すべき依頼がなければ空
     * @throws IllegalStateException
     *     送信開始と同時に回復トークンを登録できない場合
     */
    Optional<Delivery> prepareNext();

    /**
     * 確実な拒否でだけトークンを取り消し、再試行可能な依頼を戻す。
     *
     * @param delivery
     *     送信した依頼と発行済みトークンの情報
     * @param result
     *     SESへの送信結果
     */
    void finish(Delivery delivery, RecoveryDeliveryResult result);

    /**
     * 不要になった依頼、制限記録、トークンを少量ずつ削除する。
     *
     * @return 送信開始後に結果が不明なまま期限切れになった依頼数
     */
    int cleanExpired();

    /**
     * DBの確定後に外部へ一度だけ送信する内容を渡す。
     *
     * @param requestId
     *     確定済みの回復メール送信依頼ID
     * @param userId
     *     対象ユーザID
     * @param address
     *     照合済みの登録アドレス
     * @param token
     *     DBにダイジェストを登録済みのメールトークン
     * @param attempts
     *     今回を含めた送信試行回数
     * @param issuedAt
     *     メール件名に使うトークンの発行日時
     *
     * @version 1.0.0
     */
    public record Delivery(long requestId, long userId, String address, String token, int attempts,
            LocalDateTime issuedAt) {
        @Override
        public String toString() {
            return "RecoveryMailDelivery[requestId=" + requestId + ", attempts=" + attempts + "]";
        }
    }
}
