package jp.co.ha.batch.healthcheck;

import static jp.co.ha.batch.healthcheck.BaseHealthCheckApiTasklet.KEY_API_NAME;
import static jp.co.ha.batch.healthcheck.BaseHealthCheckApiTasklet.KEY_RESPONSE_TYPE;
import static jp.co.ha.batch.healthcheck.BaseHealthCheckApiTasklet.KEY_TITLE_TEXT;
import static jp.co.ha.batch.healthcheck.BaseHealthCheckApiTasklet.TEMPLATE_ID;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * ヘルスチェック結果をSlackへ通知し、失敗時はメールでも知らせる。
 * 
 * @version 1.0.0
 */
@StepScope
@Component
public class HealthCheckNotifyTasklet implements Tasklet {

    /** ヘルスチェックの成否を記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(HealthCheckNotifyTasklet.class);

    /** 障害通知メールの宛先をパラメータストアから取得するコンポーネント */
    private final AwsSystemsManagerComponent ssm;
    /** 障害通知メールをAmazon SESで送信するコンポーネント */
    private final AwsSesComponent ses;
    /** ヘルスチェックの成否をSlackへ通知するコンポーネント */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param ssm
     *     障害通知メールの宛先をパラメータストアから取得するコンポーネント
     * @param ses
     *     障害通知メールをAmazon SESで送信するコンポーネント
     * @param slack
     *     ヘルスチェックの成否をSlackへ通知するコンポーネント
     */
    public HealthCheckNotifyTasklet(AwsSystemsManagerComponent ssm,
            AwsSesComponent ses,
            SlackApiComponent slack) {
        this.ssm = ssm;
        this.ses = ses;
        this.slack = slack;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext)
            throws Exception {

        var job = chunkContext.getStepContext().getStepExecution().getJobExecution();
        ExecutionContext executionContext = job.getExecutionContext();
        boolean manual = job.getJobParameters().getString("scheduledTime") == null;

        switch (executionContext.getString(KEY_RESPONSE_TYPE)) {
        case "SUCCESS":
            // 成功の場合
            logger.debug("%s server up".formatted(executionContext.getString(KEY_API_NAME)));
            if (manual) {
                slack.send(ContentType.BATCH,
                        "%s server up".formatted(executionContext.getString(KEY_API_NAME)));
            }
            break;
        default:
            // 成功以外の場合
            logger.error("%s  server down"
                    .formatted(executionContext.getString(KEY_API_NAME)));
            ses.sendMail(
                    ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS),
                    executionContext.getString(KEY_TITLE_TEXT), TEMPLATE_ID);
            if (manual) {
                slack.send(ContentType.BATCH,
                        "%s server down".formatted(executionContext.getString(KEY_API_NAME)));
            }
            break;
        }

        return RepeatStatus.FINISHED;
    }

}
