package jp.co.ha.business.db.crud;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.exception.AiHealthLimitException;
import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthReservation;
import jp.co.ha.db.condition.AiHealthSettlement;
import jp.co.ha.db.mapper.AiHealthAnalysisDayMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisMonthMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisSlotMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUsageMapper;
import jp.co.ha.db.mapper.AiHealthAnalysisUserDayMapper;

/**
 * 分析の受付・取消・結果確定・再照合で共有する利用明細と利用枠の書き込みを担う。<br>
 * 本人と分析をロックした呼出元の取引に参加し、条件不一致は取引全体を取り消す。
 *
 * @version 1.0.0
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AiHealthLedgerService {

    /** 月別の予約残と精算済額 */
    private final AiHealthAnalysisMonthMapper aiHealthAnalysisMonthMapper;
    /** 全体の利用日別回数 */
    private final AiHealthAnalysisDayMapper aiHealthAnalysisDayMapper;
    /** 本人の手動実行回数 */
    private final AiHealthAnalysisUserDayMapper aiHealthAnalysisUserDayMapper;
    /** 全体で共有する同時実行枠 */
    private final AiHealthAnalysisSlotMapper aiHealthAnalysisSlotMapper;
    /** 試行別の利用明細 */
    private final AiHealthAnalysisUsageMapper aiHealthAnalysisUsageMapper;

    /**
     * 利用枠と明細の更新先を設定する。
     *
     * @param aiHealthAnalysisMonthMapper
     *     月次枠
     * @param aiHealthAnalysisDayMapper
     *     全体日次枠
     * @param aiHealthAnalysisUserDayMapper
     *     本人日次枠
     * @param aiHealthAnalysisSlotMapper
     *     同時実行枠
     * @param aiHealthAnalysisUsageMapper
     *     試行別明細
     */
    AiHealthLedgerService(AiHealthAnalysisMonthMapper aiHealthAnalysisMonthMapper,
            AiHealthAnalysisDayMapper aiHealthAnalysisDayMapper,
            AiHealthAnalysisUserDayMapper aiHealthAnalysisUserDayMapper,
            AiHealthAnalysisSlotMapper aiHealthAnalysisSlotMapper,
            AiHealthAnalysisUsageMapper aiHealthAnalysisUsageMapper) {
        this.aiHealthAnalysisMonthMapper = aiHealthAnalysisMonthMapper;
        this.aiHealthAnalysisDayMapper = aiHealthAnalysisDayMapper;
        this.aiHealthAnalysisUserDayMapper = aiHealthAnalysisUserDayMapper;
        this.aiHealthAnalysisSlotMapper = aiHealthAnalysisSlotMapper;
        this.aiHealthAnalysisUsageMapper = aiHealthAnalysisUsageMapper;
    }

    /**
     * 月、全体日、本人日、実行枠、試行の順で実通信の予約を記録する。<br>
     * 料金・上限の算出と予約可否の事前判定は呼出元で行う。
     *
     * @param attempt
     *     本人の現行試行
     * @param reservation
     *     適用単価、最大見積額と予約期限
     * @param dailyLimit
     *     全体の日次上限
     * @param manualLimit
     *     本人の手動日次上限
     * @param slotNo
     *     取得する枠番号
     * @return 送信許可と解放に使う取得世代
     * @throws AiHealthLimitException
     *     本人または全体の日次回数が上限に達した場合
     * @throws IllegalStateException
     *     その他の予約条件が満たされない場合
     */
    public long reserve(AiHealthAttempt attempt, AiHealthReservation reservation,
            int dailyLimit, int manualLimit, int slotNo) {
        LocalDate date = reservation.usageDate();
        LocalDate month = date.withDayOfMonth(1);
        requireOne(aiHealthAnalysisMonthMapper.reserve(month, reservation.priceVersion(), reservation.maxUsd()));
        aiHealthAnalysisDayMapper.ensure(date, month);
        reserveDaily(aiHealthAnalysisDayMapper.reserve(date, dailyLimit));
        if (reservation.baseDate() == null) {
            aiHealthAnalysisUserDayMapper.ensure(attempt.seqUserId(), date);
            reserveDaily(aiHealthAnalysisUserDayMapper.reserve(attempt.seqUserId(), date, manualLimit));
        }
        var slot = aiHealthAnalysisSlotMapper.lock(slotNo);
        if (slot == null) {
            throw new IllegalStateException("同時実行枠が未設定です");
        }
        requireOne(aiHealthAnalysisUsageMapper.reserve(attempt, reservation));
        requireOne(aiHealthAnalysisSlotMapper.acquire(slotNo, slot.generation(), attempt,
                reservation.reservedAt(), reservation.reservedUntil()));
        return slot.generation() + 1;
    }

    /**
     * 送信した試行の予約を元の利用月・利用日の消費に振り替える。
     *
     * @param attempt
     *     本人の試行
     * @param settlement
     *     確定した精算内容
     * @throws IllegalStateException
     *     明細が未送信、精算済みまたは予約と不整合の場合
     */
    public void settle(AiHealthAttempt attempt, AiHealthSettlement settlement) {
        closeReservation(attempt, settlement.settledUsd(), true);
        requireOne(aiHealthAnalysisUsageMapper.settle(attempt, settlement));
    }

    /**
     * 未送信の試行だけを取り消す。送信の可能性がある試行の解放は拒否する。
     *
     * @param attempt
     *     本人の試行
     * @param outcome
     *     取消区分
     * @throws IllegalStateException
     *     未送信の予約がない場合
     */
    public void release(AiHealthAttempt attempt, String outcome) {
        closeReservation(attempt, BigDecimal.ZERO, false);
        requireOne(aiHealthAnalysisUsageMapper.release(attempt, outcome));
    }

    /**
     * 本人・全体の日次枠が満杯の場合だけ、翌日の再確認を案内できるようにする。
     *
     * @param count
     *     枠の作成後に条件付きで予約できた行数
     * @throws AiHealthLimitException
     *     残り回数がない場合
     */
    private void reserveDaily(int count) {
        if (count == 0) {
            throw new AiHealthLimitException(false);
        }
        requireOne(count);
    }

    /**
     * 予約時から不変の明細項目だけを読み、予約時と同じ順で枠を更新する。<br>
     * 後続の明細の条件付き更新が競合した場合は枠更新もロールバックする。
     *
     * @param attempt
     *     予約済み試行
     * @param amount
     *     消費額
     * @param consumed
     *     送信した場合はtrue
     * @throws IllegalStateException
     *     所有者・試行・利用枠の不一致の場合
     */
    private void closeReservation(AiHealthAttempt attempt, BigDecimal amount, boolean consumed) {
        var usage = aiHealthAnalysisUsageMapper.find(attempt);
        if (usage == null) {
            throw new IllegalStateException("利用明細を確認できません");
        }
        LocalDate date = usage.usageDate();
        requireOne(aiHealthAnalysisMonthMapper.settle(date.withDayOfMonth(1), usage.maxUsd(), amount));
        requireOne(aiHealthAnalysisDayMapper.settle(date, consumed));
        if (usage.baseDate() == null) {
            requireOne(aiHealthAnalysisUserDayMapper.settle(attempt.seqUserId(), date, consumed));
        }
    }

    /**
     * 条件付き更新が成立しない場合は受付・確定を中断する。
     *
     * @param count
     *     処理件数
     * @throws IllegalStateException
     *     対象が一件でない場合
     */
    private void requireOne(int count) {
        if (count != 1) {
            throw new IllegalStateException("利用枠または試行の更新条件が一致しません");
        }
    }
}
