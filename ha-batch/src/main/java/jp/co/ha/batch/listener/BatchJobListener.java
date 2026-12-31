package jp.co.ha.batch.listener;

import static jp.co.ha.common.exception.CommonErrorCode.UNEXPECTED_ERROR;

import java.util.StringJoiner;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameter;
import org.springframework.batch.core.listener.JobExecutionListener;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.exception.BaseAppError;
import jp.co.ha.common.exception.BaseErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.StringUtil;

/**
 * ジョブの実行状況を記録し、終了結果と失敗時の詳細をSlackへ通知する。
 *
 * @version 1.0.0
 */
@Component
public class BatchJobListener implements JobExecutionListener {

    /** ジョブの開始・終了と実行パラメータを記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(BatchJobListener.class);
    /** ジョブ実行ID、ジョブ名、実行ステータスの出力書式 */
    private static final String MESSAGE_FORMAT = "id=%s, name=%s, status=%s";
    /** ジョブの終了結果と失敗時の例外を通知するコンポーネント */
    private final SlackApiComponent slack;
    /** エラーコードに対応するジョブ通知文を取得するメッセージソース */
    private final MessageSource messageSource;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param slack
     *     ジョブの終了結果と失敗時の例外を通知するコンポーネント
     * @param messageSource
     *     エラーコードに対応するジョブ通知文を取得するメッセージソース
     */
    public BatchJobListener(SlackApiComponent slack, MessageSource messageSource) {
        this.slack = slack;
        this.messageSource = messageSource;
    }

    @Override
    public void beforeJob(JobExecution jobExecution) {

        StringJoiner sj = new StringJoiner(StringUtil.COMMA);
        sj.add("start JOB. " + MESSAGE_FORMAT.formatted(jobExecution.getId(),
                jobExecution.getJobInstance().getJobName(), jobExecution.getStatus()));
        for (JobParameter<?> parameter : jobExecution.getJobParameters().parameters()) {
            sj.add("{key=" + parameter.name() + ", val=" + parameter.value() + "}");
        }
        logger.debug(sj.toString());
    }

    @Override
    public void afterJob(JobExecution jobExecution) {

        String message = MESSAGE_FORMAT.formatted(jobExecution.getId(),
                jobExecution.getJobInstance().getJobName(), jobExecution.getStatus());
        var parameters = jobExecution.getJobParameters();
        // 定期処理と日次の子ジョブは、失敗時のみ ECS 停止監視から通知する。
        if (parameters.getString("scheduledTime") != null || "scheduled".equals(parameters.getString("run.id"))) {
            logger.info("end scheduled JOB. " + message);
            return;
        }
        if (BatchStatus.FAILED == jobExecution.getStatus()) {
            for (Throwable t : jobExecution.getAllFailureExceptions()) {
                BaseAppError error = getAppError(t);

                StringBuilder errorMessage = new StringBuilder()
                        .append(messageSource.getMessage(
                                error.getErrorCode().getOuterErrorCode(), null,
                                LocaleContextHolder.getLocale()))
                        .append("(")
                        .append(error.getErrorCode().getOuterErrorCode())
                        .append(")");
                message += (", error_message=" + errorMessage.toString());
                slack.send(ContentType.BATCH, message);

                slack.sendError(ContentType.BATCH, t);
            }
        }

        // Slackに通知
        slack.send(ContentType.BATCH, message);
        // ログ出力
        logger.debug("end JOB. message=%s".formatted(message));
    }

    /**
     * アプリケーション例外クラスを返す
     *
     * @param t
     *     例外
     * @return アプリケーション例外
     */
    private BaseAppError getAppError(Throwable t) {
        BaseAppError error = null;
        if (t instanceof BaseAppError) {
            error = (BaseAppError) t;
        } else {
            BaseErrorCode errorCode = UNEXPECTED_ERROR;
            String detail = messageSource.getMessage(
                    errorCode.getOuterErrorCode(), null, LocaleContextHolder.getLocale());
            error = new SystemException(errorCode, detail);
        }

        return error;
    }

}
