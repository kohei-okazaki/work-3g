package jp.co.ha.business.db.crud;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.AiHealthAnalysisMapper;

/**
 * 元記録を書き込む取引に参加し、対象期間と比較期間の本文を失効させる。
 *
 * @version 1.0.0
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AiHealthInvalidationService {

    /** 分析本体 */
    private final AiHealthAnalysisMapper analyses;
    /** 日本時間の判定時計 */
    private final Clock clock;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param analyses
     *     分析本体
     * @param clock
     *     日本時間の判定時計
     */
    AiHealthInvalidationService(AiHealthAnalysisMapper analyses, Clock clock) {
        this.analyses = analyses;
        this.clock = clock;
    }

    /**
     * 測定日の変更・論理削除を含め、該当する測定日を失効させる。
     *
     * @param row
     *     登録または更新前後の測定
     */
    public void measurement(HealthInfo row) {
        if (row != null && row.getHealthInfoRegDate() != null) {
            changed(row.getSeqUserId(), row.getHealthInfoRegDate().toLocalDate(), null);
        }
    }

    /**
     * 登録・変更・削除した記録の変更前後の日付で無効化する。
     *
     * @param seqUserId
     *     対象の本人ID
     * @param date
     *     対象日
     * @param previous
     *     日付の変更前。変更がなければnull
     */
    public void changed(long seqUserId, LocalDate date, LocalDate previous) {
        var now = LocalDateTime.now(clock);
        analyses.invalidatePeriod(seqUserId, date, now);
        if (previous != null && !previous.equals(date)) {
            analyses.invalidatePeriod(seqUserId, previous, now);
        }
    }

    /**
     * 旧目標が対象になり得る期間の結果を無効化する。
     *
     * @param seqUserId
     *     対象の本人ID
     * @param from
     *     旧目標の適用開始日。時点不明は全期間
     */
    public void goals(long seqUserId, LocalDate from) {
        analyses.invalidateGoals(seqUserId, from == null ? LocalDate.of(1000, 1, 1) : from, LocalDateTime.now(clock));
    }
}
