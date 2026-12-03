package jp.co.ha.batch.sqsImport;

import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsSqsComponent;
import jp.co.ha.common.aws.AwsSqsComponent.DequeueResult;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.CollectionUtil;

/**
 * SQSからAPI通信ログを取り込み、取り込み済みのメッセージを削除する。
 *
 * @version 1.0.0
 */
@StepScope
@Component
public class ApiLogSqsImportTasklet implements Tasklet {

    /** 受信できるAPI通信ログがなかったことを記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(ApiLogSqsImportTasklet.class);
    /** 取り込み元のAPI通信ログキュー名を保持する設定 */
    @Autowired
    private AwsProperties awsProps;
    /** API通信ログのメッセージを受信し、取込完了後に削除するコンポーネント */
    @Autowired
    private AwsSqsComponent sqs;
    /** 取り込んだAPI通信ログをデータベースに保存するコンポーネント */
    @Autowired
    private ApiLogComponent component;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext)
            throws Exception {

        // キュー名
        String queueName = awsProps.apiLogQueueName();

        // キュー取得
        while (true) {
            List<DequeueResult<ApiLogQueuePayload>> queueList = sqs
                    .pollQueueBatchWithHandle(queueName, ApiLogQueuePayload.class, 3, 60,
                            10);

            if (CollectionUtil.isEmpty(queueList)) {
                // キューが登録されていない場合
                LOG.debug("queue record not exist.");
                break;
            }

            for (DequeueResult<ApiLogQueuePayload> queueResult : queueList) {
                // API_LOG登録
                component.create(queueResult.payload());
                // キュー削除
                sqs.ackOne(queueName, queueResult.receiptHandle());
            }
        }

        return RepeatStatus.FINISHED;
    }

}
