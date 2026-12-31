package jp.co.ha.batch.aihealth;

import static jp.co.ha.batch.base.BatchConfigConst.AI_HEALTH_ANALYSIS_STEP_NAME;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.AbstractStep;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.AiHealthJobParametersValidator;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService;
import jp.co.ha.business.aihealth.service.AiHealthAnalysisService.Outcome;
import jp.co.ha.business.aihealth.service.AiHealthRecoveryService;
import jp.co.ha.business.aihealth.service.AiHealthScheduleService;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.db.entity.AiHealthAnalysisJob;

/**
 * 業務DBの取引を開始せず、定期分析を逐次実行する。再開時も送信の判断は共通業務に委ねる。
 *
 * @version 1.0.0
 */
@Component(AI_HEALTH_ANALYSIS_STEP_NAME)
public class AiHealthAnalysisStep extends AbstractStep {

    /** 本文や本人IDを含まない件数と終了理由の記録先 */
    private static final Logger logger = LoggerFactory.getLogger(AiHealthAnalysisStep.class);
    /** 通信枠の競合時だけ待つ秒数 */
    private static final int WAIT_SECONDS = 5;
    /** 期間ごとの実行権と候補抽出 */
    private final AiHealthScheduleService scheduleService;
    /** 未完了の試行の復旧 */
    private final AiHealthRecoveryService recoveryService;
    /** 手動・定期共通の実行窓口 */
    private final AiHealthAnalysisService analysisService;

    /**
     * ジョブの管理情報と業務処理を分けて受け取る。
     *
     * @param repository
     *     Spring Batchの管理情報
     * @param scheduleService
     *     定期実行の制御
     * @param recoveryService
     *     中断した試行の確認
     * @param analysisService
     *     共通の分析処理
     */
    public AiHealthAnalysisStep(JobRepository repository, AiHealthScheduleService scheduleService,
            AiHealthRecoveryService recoveryService, AiHealthAnalysisService analysisService) {
        super(repository);
        setName(AI_HEALTH_ANALYSIS_STEP_NAME);
        this.scheduleService = scheduleService;
        this.recoveryService = recoveryService;
        this.analysisService = analysisService;
    }

    @Override
    protected void doExecute(StepExecution step) {
        var parameters = step.getJobParameters();
        var counts = new AiHealthAnalysisCounts();
        AiHealthAnalysisJob job = null;
        try {
            job = scheduleService.acquire(parameters.getString("analysisType"),
                    AiHealthJobParametersValidator.baseDate(parameters), parameters.getString("run.id"));
            recoveryService.recoverExpired();
            var candidates = scheduleService.candidates(job);
            counts.start(candidates.isEmpty() ? 0 : candidates.getFirst().totalCount());
            for (var candidate : candidates) {
                if (step.isTerminateOnly() || Thread.currentThread().isInterrupted()) {
                    counts.abort("INTERRUPTED");
                    break;
                }
                counts.record(analyze(candidate.seqUserId(), job));
                counts.write(step);
                getJobRepository().updateExecutionContext(step);
                if (counts.stopped()) {
                    break;
                }
                scheduleService.save(job, counts.processed(), "RUNNING");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            step.addFailureException(interrupted);
            counts.abort("INTERRUPTED");
        } catch (RuntimeException failure) {
            // 例外本文や SQL を終了説明に展開せず、原因は実行中の Step に保持する。
            step.addFailureException(failure);
            counts.abort("SYSTEM_ERROR");
        }
        if (job != null) {
            try {
                scheduleService.save(job, counts.processed(), counts.status());
            } catch (RuntimeException failure) {
                step.addFailureException(failure);
                counts.abort("PROGRESS_ERROR");
            }
        }
        counts.write(step);
        String summary = "AI_HEALTH_ANALYSIS jobExecutionId=" + step.getJobExecutionId()
                + " analysisType=" + parameters.getString("analysisType") + " " + counts;
        if ("FAILED".equals(counts.status())) {
            step.upgradeStatus(BatchStatus.FAILED);
            step.setExitStatus(ExitStatus.FAILED.addExitDescription(summary));
            logger.error(summary);
        } else {
            step.setExitStatus(ExitStatus.COMPLETED.addExitDescription(summary));
            if ("LIMIT".equals(counts.status())) {
                logger.warn(summary);
            } else {
                logger.info(summary);
            }
        }
    }

    /**
     * 送信前の予約が取り消され、かつ他の実行が通信枠を使用中の場合だけ取引外で待機する。
     *
     * @param seqUserId
     *     候補の一般利用者ID
     * @param job
     *     取得済みの実行権
     * @return この利用者の結果
     * @throws InterruptedException
     *     待機中に停止が要求された場合
     */
    private Outcome analyze(long seqUserId, AiHealthAnalysisJob job) throws InterruptedException {
        var outcome = analysisService.scheduled(seqUserId, job);
        for (int waited = 0; waited < WAIT_SECONDS && "RESERVATION_REJECTED".equals(outcome.errorCode())
                && scheduleService.slotBusy(); waited++) {
            Thread.sleep(1000);
            outcome = analysisService.scheduled(seqUserId, job);
        }
        return outcome;
    }
}
