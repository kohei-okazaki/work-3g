package jp.co.ha.business.db.crud;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.db.dto.DashboardUserRecoveryInfo;
import jp.co.ha.db.dto.RecoveryMailRequest;
import jp.co.ha.db.dto.RecoveryToken;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;
import jp.co.ha.db.mapper.UserRecoveryMailRequestMapper;
import jp.co.ha.db.mapper.UserRecoveryThrottleMapper;
import jp.co.ha.db.mapper.UserRecoveryTokenMapper;

/**
 * 回復処理で使用するユーザ情報、トークンと送信依頼を取得する。<br>
 * 行ロックを伴う検索は呼び出し元のトランザクション内で実行する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserRecoverySearchService {

    /** メールアドレスの照合に使用する暗号処理 */
    private final Crypter crypter;
    /** 回復対象ユーザを操作する。 */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;
    /** 回復トークンを操作する。 */
    private final UserRecoveryTokenMapper tokenMapper;
    /** 回復メール送信依頼を操作する。 */
    private final UserRecoveryMailRequestMapper mailMapper;
    /** 回復操作の試行制限を操作する。 */
    private final UserRecoveryThrottleMapper throttleMapper;

    /**
     * 回復処理に使用するMapperを設定する。
     *
     * @param crypter
     *     ログイン名を保存形式に変換する暗号処理
     * @param dashboardUserInfoMapper
     *     回復対象ユーザのMapper
     * @param tokenMapper
     *     回復トークンのMapper
     * @param mailMapper
     *     回復メール送信依頼のMapper
     * @param throttleMapper
     *     回復操作の試行制限のMapper
     */
    DashboardUserRecoverySearchService(@Qualifier("aesCrypter") Crypter crypter,
            DashboardUserInfoMapper dashboardUserInfoMapper,
            UserRecoveryTokenMapper tokenMapper,
            UserRecoveryMailRequestMapper mailMapper,
            UserRecoveryThrottleMapper throttleMapper) {
        this.crypter = crypter;
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
        this.tokenMapper = tokenMapper;
        this.mailMapper = mailMapper;
        this.throttleMapper = throttleMapper;
    }

    /**
     * 送信対象が1件に確定できるよう、該当する有効なユーザを最大2件取得する。
     *
     * @param address
     *     検索用の暗号化済みメールアドレス
     * @return 完全一致したユーザの一覧
     */
    public List<DashboardUserRecoveryInfo> findByAddress(String address) {
        return dashboardUserInfoMapper.findByAddress(address);
    }

    /**
     * 論理削除されていないユーザの回復に必要な情報を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 有効な一般利用者。存在しない場合はnull
     */
    public DashboardUserRecoveryInfo findActiveDashboardUser(long seqUserId) {
        return dashboardUserInfoMapper.findActiveDashboardUser(seqUserId);
    }

    /**
     * パスワード更新に先立って対象の有効なユーザ行をロックする。
     *
     * @param seqUserId
     *     ユーザID
     * @return ロックした一般利用者。存在しない場合はnull
     */
    public DashboardUserRecoveryInfo lockActiveDashboardUser(long seqUserId) {
        return dashboardUserInfoMapper.lockActiveDashboardUser(seqUserId);
    }

    /**
     * ログイン認証済みの保存値が現在も一致する場合に、最新の回復バージョンを取得する。
     *
     * @param seqUserId
     *     認証したユーザID
     * @param passwordHash
     *     認証時に照合したパスワード（保存用ハッシュ値）
     * @param mailAddress
     *     認証時のメールアドレス
     * @return ログインに記録する回復バージョン。一致しない場合はnull
     */
    public Long findLoginVersion(long seqUserId, String passwordHash, String mailAddress) {
        return dashboardUserInfoMapper.findLoginVersion(seqUserId, passwordHash, crypter.encrypt(mailAddress));
    }

    /**
     * セッションの有効性判定に必要な現在の回復バージョンだけを取得する。
     *
     * @param seqUserId
     *     ログインセッションのユーザID
     * @return 現在の回復バージョン。無効なユーザの場合はnull
     */
    public Long findCurrentVersion(long seqUserId) {
        return dashboardUserInfoMapper.findCurrentVersion(seqUserId);
    }

    /**
     * メールリンクの照合用に対象とダイジェストの両方が一致する回復トークンを取得する。
     *
     * @param seqUserId
     *     リンクの対象ユーザID
     * @param digest
     *     メールリンクの照合に使う新方式のトークンダイジェスト
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    public RecoveryToken findValidTokenByDigest(long seqUserId, byte[] digest) {
        return tokenMapper.findValidTokenByDigest(seqUserId, digest);
    }

    /**
     * 回復セッションで使用中のトークンが現在も有効か確認する。
     *
     * @param tokenId
     *     セッションに保持した利用者回復トークン情報ID
     * @return 現在有効な未消費のトークン。該当なしの場合はnull
     */
    public RecoveryToken findValidToken(long tokenId) {
        return tokenMapper.findValidToken(tokenId);
    }

    /**
     * ユーザ行に続いて回復トークン行をロックする。
     *
     * @param tokenId
     *     セッションに保持した利用者回復トークン情報ID
     * @return ロックした未消費の新方式トークン。該当なしの場合はnull
     */
    public RecoveryToken lockToken(long tokenId) {
        return tokenMapper.lockToken(tokenId);
    }

    /**
     * 送信を開始できる依頼を1件ロックし、他の処理が保持する行は読み飛ばす。
     *
     * @return 取得できた送信依頼。該当なしの場合はnull
     */
    public RecoveryMailRequest lockNextRequest() {
        return mailMapper.lockNextRequest();
    }

    /**
     * 加算と同じトランザクションで現在の試行回数を取得する。
     *
     * @param action
     *     制限を適用する操作
     * @param key
     *     制限対象の識別値
     * @param window
     *     集計開始時刻（UTC）
     * @return 現在の試行回数
     */
    public int getAttempts(String action, byte[] key, LocalDateTime window) {
        return throttleMapper.getAttempts(action, key, window);
    }
}
