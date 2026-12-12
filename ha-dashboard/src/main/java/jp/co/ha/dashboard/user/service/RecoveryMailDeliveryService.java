package jp.co.ha.dashboard.user.service;

/**
 * 回復メールの非同期送信と期限切れの回復用データの削除を行う。
 *
 * @version 1.0.0
 */
public interface RecoveryMailDeliveryService {

    /**
     * 取得できた依頼を処理する。トークンと送信開始状態を確定してからSESを呼び出す。
     */
    void sendNext();

    /**
     * 保持期限を過ぎたデータを処理し、中断した送信の件数を集計可能にする。
     */
    void cleanExpired();
}
