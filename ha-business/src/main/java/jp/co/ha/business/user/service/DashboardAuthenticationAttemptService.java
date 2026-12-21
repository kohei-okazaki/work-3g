package jp.co.ha.business.user.service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 全タスクでログイン試行と登録コード発行の上限を共有する。
 *
 * @version 1.0.0
 */
public interface DashboardAuthenticationAttemptService {

    /**
     * パスワードの照合前に試行を予約する。
     *
     * @param address
     *     入力されたメールアドレス
     * @param source
     *     接続元アドレス
     * @return 予約した時間枠の開始時刻。制限超過時は空
     */
    Optional<LocalDateTime> reserveLogin(String address, String source);

    /**
     * 認証成功時に今回の予約だけを戻す。
     *
     * @param address
     *     予約したメールアドレス
     * @param source
     *     予約した接続元
     * @param window
     *     予約時の集計開始時刻
     */
    void releaseLogin(String address, String source, LocalDateTime window);

    /**
     * 登録確認コードの発行要求を集計する。
     *
     * @param address
     *     送信先
     * @param source
     *     接続元
     * @return 発行を許可する場合はtrue
     */
    boolean allowRegistration(String address, String source);
}
