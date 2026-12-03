package jp.co.ha.batch.healthcheck;

import static jp.co.ha.batch.healthcheck.BaseHealthCheckApiTasklet.*;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Autowired;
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
    private static final Logger LOG = LoggerFactory
            .getLogger(HealthCheckNotifyTasklet.class);

    /** 障害通知メールの宛先をパラメータストアから取得するコンポーネント */
    @Autowired
    private AwsSystemsManagerComponent ssm;
    /** 障害通知メールをAmazon SESで送信するコンポーネント */
    @Autowired
    private AwsSesComponent ses;
    /** ヘルスチェックの成否をSlackへ通知するコンポーネント */
    @Autowired
    private SlackApiComponent slack;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext)
            throws Exception {

        ExecutionContext executionContext = chunkContext.getStepContext()
                .getStepExecution()
                .getJobExecution()
                .getExecutionContext();

        switch (executionContext.getString(KEY_RESPONSE_TYPE)) {
        case "SUCCESS":
            // 成功の場合
            LOG.debug("%s server up".formatted(executionContext.getString(KEY_API_NAME)));
            slack.send(ContentType.BATCH,
                    "%s server up".formatted(executionContext.getString(KEY_API_NAME)));
            break;
        default:
            // 成功以外の場合
            LOG.error("%s  server down"
                    .formatted(executionContext.getString(KEY_API_NAME)));
            ses.sendMail(ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS),
                    executionContext.getString(KEY_TITLE_TEXT), TEMPLATE_ID);
            slack.send(ContentType.BATCH,
                    "%s server down".formatted(executionContext.getString(KEY_API_NAME)));
            break;
        }

        return RepeatStatus.FINISHED;
    }

}
