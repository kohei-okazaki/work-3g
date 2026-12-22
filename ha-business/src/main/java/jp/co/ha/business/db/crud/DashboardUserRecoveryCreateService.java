package jp.co.ha.business.db.crud;

import java.time.LocalDateTime;

/**
 * 回復トークンと送信依頼を登録し、回復受付の試行を記録する。
 *
 * @version 1.0.0
 */
public interface DashboardUserRecoveryCreateService {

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
    int insertToken(long seqUserId,
            byte[] digest, long version, String addressFingerprint, LocalDateTime issuedAt);

    /**
     * 有効期限付きの回復メール送信依頼を登録する。
     *
     * @param address
     *     検索用の暗号化済みメールアドレス
     * @param lifetimeSeconds
     *     送信依頼を保持する秒数
     */
    void enqueue(String address, long lifetimeSeconds);

    /**
     * 時間窓の試行回数を原子的に加算し、上限を超えたことが分かる値で打ち止めにする。
     *
     * @param action
     *     制限を適用する操作
     * @param key
     *     制限対象の識別値
     * @param window
     *     集計開始時刻（UTC）
     * @param expires
     *     集計期限（UTC）
     * @param ceiling
     *     保存する試行回数の上限
     */
    void countAttempt(String action, byte[] key, LocalDateTime window, LocalDateTime expires, int ceiling);
}
