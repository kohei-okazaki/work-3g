package jp.co.ha.business.aihealth.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.aihealth.dto.AiHealthConsentStatus;
import jp.co.ha.db.entity.AiHealthAnalysisConsent;
import jp.co.ha.db.mapper.AiHealthAnalysisConsentMapper;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * 本人の明示的な同意と定期設定を管理する。生成停止中も設定の確認と利用停止を受け付ける。
 *
 * @version 1.0.0
 */
@Service
@Transactional
public class AiHealthConsentService {

    /** 所有者の有効性と更新順序 */
    private final DashboardUserInfoMapper users;
    /** 最新の同意と定期設定 */
    private final AiHealthAnalysisConsentMapper consents;
    /** 現行の文面版 */
    private final String version;
    /** 日本時間の業務時計 */
    private final Clock clock;

    /**
     * 同意の読取先、文面と時刻を設定する。
     *
     * @param users
     *     一般利用者
     * @param consents
     *     同意
     * @param version
     *     現行版
     * @param clock
     *     業務時計
     */
    AiHealthConsentService(DashboardUserInfoMapper users, AiHealthAnalysisConsentMapper consents,
            @Value("${ai-health.consent-version:}") String version, Clock clock) {
        this.users = users;
        this.consents = consents;
        this.version = version;
        this.clock = clock;
    }

    /**
     * 表示・集計前の利用可否を取得する。行なし・退会・旧版は利用不可とする。
     *
     * @param seqUserId
     *     一般利用者ID
     * @return 現行版に対する同意状態
     */
    @Transactional(readOnly = true)
    public AiHealthConsentStatus find(long seqUserId) {
        return status(consents.find(seqUserId));
    }

    /**
     * 受付・送信許可・結果確定と同じ取引で本人と同意行を順にロックして判定する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @return 退会時も利用不可を返し、未送信分の取消や精算を可能にする
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public AiHealthConsentStatus lock(long seqUserId) {
        return status(users.lockActiveSeqUserId(seqUserId) == null ? null : consents.lock(seqUserId));
    }

    /**
     * 表示した版への明示的な同意を登録する。再同意後も定期は別途有効化する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param displayedVersion
     *     本人が確認した版
     * @param generation
     *     表示時の同意世代。初回はゼロ
     * @throws IllegalStateException
     *     無効な本人、版違い、重複または更新競合の場合
     */
    public void agree(long seqUserId, String displayedVersion, long generation) {
        var current = lock(seqUserId);
        if (!validVersion() || !version.equals(displayedVersion) || current.active()
                || current.consentGeneration() != generation) {
            throw new IllegalStateException("同意文面と利用状態を再確認してください");
        }
        var now = LocalDateTime.now(clock);
        checkUpdated(generation == 0 ? consents.insert(seqUserId, version, now)
                : consents.renew(seqUserId, generation, version, now));
    }

    /**
     * 旧版でも撤回を受け付け、手動と定期を併せて失効させる。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param generation
     *     表示時の同意世代
     * @throws IllegalStateException
     *     未同意、停止済みまたは更新競合の場合
     */
    public void stop(long seqUserId, long generation) {
        var current = lock(seqUserId);
        if (generation <= 0 || current.consentGeneration() != generation) {
            throw new IllegalStateException("停止対象の同意がありません");
        }
        checkUpdated(consents.stop(seqUserId, generation, LocalDateTime.now(clock)));
    }

    /**
     * 現行版への同意中に限り、定期の世代だけを進める。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param generation
     *     表示時の同意世代
     * @param scheduleGeneration
     *     表示時の定期世代
     * @param enabled
     *     有効にする場合はtrue
     * @throws IllegalStateException
     *     同意が無効または更新競合の場合
     */
    public void changeSchedule(long seqUserId, long generation, long scheduleGeneration, boolean enabled) {
        var current = lock(seqUserId);
        if (!current.permits(generation, null) || current.scheduleGeneration() != scheduleGeneration) {
            throw new IllegalStateException("定期設定の同意が無効です");
        }
        if (current.scheduled() != enabled) {
            checkUpdated(consents.changeSchedule(seqUserId, generation, scheduleGeneration, enabled));
        }
    }

    /**
     * 保存した文面版と現在の利用可否を分けて返す。
     *
     * @param row
     *     本人の同意。未登録ならnull
     * @return 利用状態
     */
    private AiHealthConsentStatus status(AiHealthAnalysisConsent row) {
        if (row == null) {
            return new AiHealthConsentStatus(false, false, null, null, null, version, 0, 0);
        }
        boolean active = row.consented() && validVersion() && version.equals(row.consentVersion());
        return new AiHealthConsentStatus(active, active && row.scheduled(), row.consentedAt(), row.stoppedAt(),
                row.consentVersion(), version, row.consentGeneration(), row.scheduleGeneration());
    }

    /**
     * 欠落した文面や保存できない版への同意を禁止する。
     *
     * @return 文面版が設定されていればtrue
     */
    private boolean validVersion() {
        return !version.isBlank() && version.length() <= 64;
    }

    /**
     * 初回登録と世代付き更新の競合を検出する。
     *
     * @param count
     *     更新件数
     * @throws IllegalStateException
     *     登録・変更が成立しなかった場合
     */
    private void checkUpdated(int count) {
        if (count != 1) {
            throw new IllegalStateException("同意の更新条件が一致しません");
        }
    }
}
