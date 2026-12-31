package jp.co.ha.db.mapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.condition.AiHealthAttempt;
import jp.co.ha.db.condition.AiHealthHistoryCondition;
import jp.co.ha.db.dto.AiHealthAnalysisResult;
import jp.co.ha.db.dto.AiHealthAnalysisState;
import jp.co.ha.db.dto.AiHealthExecution;
import jp.co.ha.db.dto.AiHealthHistoryRow;
import jp.co.ha.db.entity.AiHealthAnalysis;

/**
 * 本人の分析の受付・重複制御・状態遷移・成功履歴と期限管理を担う。
 *
 * @version 1.0.0
 */
public interface AiHealthAnalysisMapper {

    /**
     * 同意世代が有効な本人の分析を受け付け、分析IDを採番する。
     *
     * @param analysis
     *     受付条件
     * @return 処理件数
     */
    int insert(AiHealthAnalysis analysis);

    /**
     * 起動元を区別せず同じ分析条件の現在の試行をロックする。
     *
     * @param analysis
     *     受付条件
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisState lockDuplicate(AiHealthAnalysis analysis);

    /**
     * 本人・同意のロック後に現行試行の実行条件を取り直す。
     *
     * @param attempt
     *     本人と試行
     * @return 処理中の試行。世代違い・失効・処理終了時はnull
     */
    AiHealthExecution lockAttempt(AiHealthAttempt attempt);

    /**
     * 本人の最新の実行状態を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param analysisId
     *     分析ID
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisState findState(@Param("seqUserId") long seqUserId, @Param("analysisId") long analysisId);

    /**
     * 再実行の許可を得た同一条件の行を新しい試行に進める。未確定の試行は残す。
     *
     * @param analysis
     *     受付条件
     * @param analysisId
     *     分析ID
     * @param attemptNo
     *     試行番号
     * @return 処理件数
     */
    int retry(@Param("analysis") AiHealthAnalysis analysis, @Param("analysisId") long analysisId,
            @Param("attemptNo") int attemptNo);

    /**
     * 同意が継続し失効していない試行に、検証済みの回答だけを保存する。実通信は同じ取引で先に精算する。
     *
     * @param attempt
     *     所有者と試行
     * @param expectedStatus
     *     更新前の状態
     * @param resultJson
     *     検証済み分析結果
     * @param now
     *     判定日時
     * @param expireAt
     *     保持期限
     * @return 処理件数
     */
    int succeed(@Param("attempt") AiHealthAttempt attempt, @Param("expectedStatus") String expectedStatus,
            @Param("resultJson") String resultJson, @Param("now") LocalDateTime now,
            @Param("expireAt") LocalDateTime expireAt);

    /**
     * 本文を保存せず、未確定・失敗・見送りのいずれかへ遷移する。
     *
     * @param attempt
     *     所有者と試行
     * @param expectedStatus
     *     更新前の状態
     * @param status
     *     実行状態
     * @param errorCode
     *     エラー区分
     * @param now
     *     判定日時
     * @param expireAt
     *     保持期限
     * @return 処理件数
     */
    int recordFailure(@Param("attempt") AiHealthAttempt attempt, @Param("expectedStatus") String expectedStatus,
            @Param("status") String status, @Param("errorCode") String errorCode,
            @Param("now") LocalDateTime now, @Param("expireAt") LocalDateTime expireAt);

    /**
     * 期限を迎えた実行または未確定の試行を回収順に取得する。
     *
     * @param status
     *     実行状態
     * @param now
     *     判定日時
     * @param limit
     *     取得件数の上限
     * @return 条件に一致する一覧
     */
    List<AiHealthAnalysisState> findExpiredAttempts(@Param("status") String status,
            @Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 現行文面に同意している本人の最新成功結果をモード別に取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param stub
     *     スタブ識別
     * @param consentVersion
     *     同意文面版
     * @param now
     *     判定日時
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisResult findLatest(@Param("seqUserId") long seqUserId, @Param("stub") boolean stub,
            @Param("consentVersion") String consentVersion, @Param("now") LocalDateTime now);

    /**
     * 本人の有効な成功結果と対応する試行の利用量を取得する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param analysisId
     *     分析ID
     * @param stub
     *     スタブ識別
     * @param now
     *     判定日時
     * @return 該当行。該当なしはnull
     */
    AiHealthAnalysisResult findDetail(@Param("seqUserId") long seqUserId, @Param("analysisId") long analysisId,
            @Param("stub") boolean stub, @Param("now") LocalDateTime now);

    /**
     * 履歴一覧と同じ条件で成功結果を数える。
     *
     * @param condition
     *     本人の履歴検索条件
     * @return 該当件数
     */
    long countHistory(AiHealthHistoryCondition condition);

    /**
     * 本人の有効な成功結果を完了日時と分析IDの降順で取得する。
     *
     * @param condition
     *     本人の履歴検索条件
     * @return 保存時の入力識別値を含む照合用の一覧
     */
    List<AiHealthHistoryRow> findHistory(AiHealthHistoryCondition condition);

    /**
     * 変更した日を対象期間または直前の比較期間に含む本人の分析を無効化する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param date
     *     変更した記録の日付
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int invalidatePeriod(@Param("seqUserId") long seqUserId, @Param("date") LocalDate date,
            @Param("now") LocalDateTime now);

    /**
     * 退会した本人の本文と入力識別値を消去し、遅れて届く結果を失効させる。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int eraseWithdrawn(@Param("seqUserId") long seqUserId, @Param("now") LocalDateTime now);

    /**
     * 会計照合で本体が必要な場合も期限到達時に本文を消去する。
     *
     * @param now
     *     判定日時
     * @param limit
     *     取得件数の上限
     * @return 処理件数
     */
    int eraseExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 試行の参照がなく、期限切れまたは退会済みである本人の確定行を削除する。
     *
     * @param seqUserId
     *     一般利用者ID
     * @param now
     *     判定日時
     * @return 処理件数
     */
    int deleteExpired(@Param("seqUserId") long seqUserId, @Param("now") LocalDateTime now);

    /**
     * 失効後・退会後を含め同じ試行を再読取し、精算と復旧を直列化する。
     *
     * @param attempt
     *     対象試行
     * @return 同じ試行の状態。世代が変わった場合はnull
     */
    AiHealthAnalysisState lockState(AiHealthAttempt attempt);

    /**
     * 本人の別条件の実行中も検出する。
     *
     * @param seqUserId
     *     本人のID
     * @return 処理中の分析ID。実行なしはnull
     */
    Long findProcessing(@Param("seqUserId") long seqUserId);

    /**
     * 実行モードと有効期間を限定して本人向けの状態を取得する。
     *
     * @param seqUserId
     *     本人のID
     * @param analysisId
     *     分析ID
     * @param stub
     *     スタブを照会するか
     * @param now
     *     判定日時
     * @return 照会可能な状態
     */
    AiHealthAnalysisState findVisibleState(@Param("seqUserId") long seqUserId, @Param("analysisId") long analysisId,
            @Param("stub") boolean stub, @Param("now") LocalDateTime now);

    /**
     * 本人の現在の集計と保存時の入力を照合する。
     *
     * @param seqUserId
     *     本人のID
     * @param analysisId
     *     分析ID
     * @param digest
     *     再集計した入力識別値
     * @return 一致する場合はtrue
     */
    boolean matchesInput(@Param("seqUserId") long seqUserId, @Param("analysisId") long analysisId,
            @Param("digest") String digest);

    /**
     * 目標の変更が影響する終了日以降の本文を無効化する。
     *
     * @param seqUserId
     *     本人のID
     * @param from
     *     影響を受ける最初の終了日
     * @param now
     *     判定日時
     * @return 無効化件数
     */
    int invalidateGoals(@Param("seqUserId") long seqUserId, @Param("from") LocalDate from,
            @Param("now") LocalDateTime now);

    /**
     * 退会時に精算が必要な試行をロックする。
     *
     * @param seqUserId
     *     本人のID
     * @return 未完了の分析
     */
    List<AiHealthAnalysisState> findUnfinished(@Param("seqUserId") long seqUserId);

    /**
     * 退会または期限到達の候補を本人単位で分割取得する。
     *
     * @param now
     *     判定日時
     * @param threshold
     *     明細の最終削除日
     * @param after
     *     前回の最終ID
     * @param limit
     *     最大取得件数
     * @return 処理対象の本人ID
     */
    List<Long> findPurgeOwners(@Param("now") LocalDateTime now, @Param("threshold") LocalDate threshold,
            @Param("after") long after, @Param("limit") int limit);
}
