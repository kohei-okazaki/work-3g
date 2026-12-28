package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.AWS_CLIENT_CONNECT_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_SQS_ACK_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_SQS_ENQUEUE_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_SQS_POLL_ERROR;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Component;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.CollectionUtil;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import tools.jackson.databind.json.JsonMapper;

/**
 * AWS-Simple Queue ServiceのComponent
 *
 * @version 1.0.0
 */
@Component
public class AwsSqsComponent {

    /** SQSの送受信およびメッセージの削除を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(AwsSqsComponent.class);
    /** SQSメッセージのペイロードとJSONを相互に変換するマッパー。 */
    private final JsonMapper mapper;
    /** SQSクライアントのリージョンとタイムアウト設定。 */
    private final AwsProperties awsProps;
    /** 実行環境に対応するSQSクライアントの認証情報を取得するコンポーネント。 */
    private final AwsAuthComponent awsAuthComponent;

    /**
     * メッセージのJSON変換とSQSクライアントの依存関係を初期化する。
     *
     * @param mapper
     *     SQSメッセージのJSON変換に使用するマッパー
     * @param awsProps
     *     SQSクライアントのリージョンとタイムアウト設定。
     * @param awsAuthComponent
     *     実行環境に対応するSQSクライアントの認証情報を取得するコンポーネント。
     */
    AwsSqsComponent(JsonMapper mapper, AwsProperties awsProps, AwsAuthComponent awsAuthComponent) {
        this.mapper = mapper;
        this.awsProps = awsProps;
        this.awsAuthComponent = awsAuthComponent;
    }

    /**
     * メッセージ本文をJSONに変換し、スタンダードキューに送信する。
     *
     * @param queueName
     *     キュー名
     * @param payload
     *     JSONに変換して送信するメッセージ本文
     * @throws BaseException
     *     JSON変換、キューURLの取得、またはメッセージ送信に失敗した場合
     */
    public void enqueue(String queueName, Object payload) throws BaseException {
        this.enqueue(queueName, payload, null);
    }

    /**
     * メッセージ本文をJSONに変換してキューに送信する。FIFOキューではグループIDを指定する。
     *
     * @param queueName
     *     キュー名
     * @param payload
     *     JSONに変換して送信するメッセージ本文
     * @param groupId
     *     FIFOキューで順序を維持するメッセージグループのID。スタンダードキューの場合は{@code null}
     * @throws BaseException
     *     JSON変換、キューURLの取得、またはメッセージ送信に失敗した場合
     */
    public void enqueue(String queueName, Object payload, String groupId)
            throws BaseException {
        try {
            String strPayload = mapper.writeValueAsString(payload);
            SqsClient sqs = getSqsClient();
            String queueUrl = sqs
                    .getQueueUrl(
                            GetQueueUrlRequest.builder()
                                    .queueName(queueName).build())
                    .queueUrl();
            logger.debug("queueUrl=%s, queuename=%s".formatted(queueUrl, queueName));

            SendMessageRequest.Builder builder = SendMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .messageBody(strPayload);
            if (Objects.nonNull(groupId)) {
                // 順序担保時のグループ用
                builder.messageGroupId(groupId)
                        // 一意にする
                        .messageDeduplicationId(UUID.randomUUID().toString());
            }
            // キュー送信
            sqs.sendMessage(builder.build());
        } catch (Exception e) {
            throw new SystemException(AWS_SQS_ENQUEUE_ERROR, e);
        }
    }

    /**
     * キューからメッセージを受信し、本文と削除用ハンドルを取得する。
     *
     * @param <T>
     *     JSONから復元するメッセージ本文の型
     * @param queueName
     *     キュー名
     * @param clazz
     *     JSONからメッセージ本文を復元する対象クラス
     * @param waitTimeSecond
     *     ロングポーリングでメッセージの到着を待つ時間（秒）
     * @param visibilityTimeout
     *     受信したメッセージを他の受信側から不可視にする時間（秒）
     * @param maxSize
     *     1回の受信で取得するメッセージの最大件数
     * @return 受信したメッセージの一覧。受信できなかった場合は空のリスト
     * @throws BaseException
     *     キューURLの取得、メッセージ受信、または本文のJSON変換に失敗した場合
     */
    public <T> List<DequeueResult<T>> pollQueueBatchWithHandle(String queueName,
            Class<T> clazz, int waitTimeSecond, int visibilityTimeout, int maxSize)
            throws BaseException {

        try {
            SqsClient sqs = getSqsClient();

            String queueUrl = sqs
                    .getQueueUrl(
                            GetQueueUrlRequest.builder().queueName(queueName).build())
                    .queueUrl();

            ReceiveMessageResponse response = sqs.receiveMessage(r -> r
                    .queueUrl(queueUrl)
                    // ロングポーリングでメッセージの到着を待つ
                    .waitTimeSeconds(waitTimeSecond)
                    // 処理中の再配信防止
                    .visibilityTimeout(visibilityTimeout)
                    // 最大処理件数
                    .maxNumberOfMessages(maxSize));

            if (CollectionUtil.isEmpty(response.messages())) {
                return Arrays.asList();
            }

            List<DequeueResult<T>> resultList = new ArrayList<>();
            for (Message message : response.messages()) {
                logger.debug("body = " + message.body());
                T payload = mapper.readValue(message.body(), clazz);
                resultList.add(new DequeueResult<>(payload, message.receiptHandle(),
                        message.messageId()));
            }

            return resultList;

        } catch (Exception e) {
            throw new SystemException(AWS_SQS_POLL_ERROR, e);
        }
    }

    /**
     * キューからメッセージを受信し、JSONから復元した本文を取得する。
     *
     * @param <T>
     *     JSONから復元するメッセージ本文の型
     * @param queueName
     *     キュー名
     * @param clazz
     *     JSONからメッセージ本文を復元する対象クラス
     * @param waitTimeSecond
     *     ロングポーリングでメッセージの到着を待つ時間（秒）
     * @param visibilityTimeout
     *     受信したメッセージを他の受信側から不可視にする時間（秒）
     * @param maxSize
     *     1回の受信で取得するメッセージの最大件数
     * @return 受信したメッセージの一覧。受信できなかった場合は空のリスト
     * @throws BaseException
     *     キューURLの取得、メッセージ受信、または本文のJSON変換に失敗した場合
     */
    public <T> List<T> pollQueueBatch(String queueName,
            Class<T> clazz, int waitTimeSecond, int visibilityTimeout, int maxSize)
            throws BaseException {

        try {
            SqsClient sqs = getSqsClient();

            String queueUrl = sqs
                    .getQueueUrl(
                            GetQueueUrlRequest.builder().queueName(queueName).build())
                    .queueUrl();

            ReceiveMessageResponse response = sqs.receiveMessage(r -> r
                    .queueUrl(queueUrl)
                    // ロングポーリングでメッセージの到着を待つ
                    .waitTimeSeconds(waitTimeSecond)
                    // 処理中の再配信防止
                    .visibilityTimeout(visibilityTimeout)
                    // 最大処理件数
                    .maxNumberOfMessages(maxSize));

            if (CollectionUtil.isEmpty(response.messages())) {
                return Arrays.asList();
            }

            List<T> resultList = new ArrayList<>();
            for (Message message : response.messages()) {
                T payload = mapper.readValue(message.body(), clazz);
                resultList.add(payload);
            }

            return resultList;

        } catch (Exception e) {
            throw new SystemException(AWS_SQS_POLL_ERROR, e);
        }
    }

    /**
     * 受信時のレシートハンドルを使い、処理済みのメッセージを削除する。
     *
     * @param queueName
     *     キュー名
     * @param receiptHandle
     *     SQSが受信時に返したメッセージ削除用のハンドル
     * @throws BaseException
     *     キューURLの取得またはメッセージ削除に失敗した場合
     */
    public void ackOne(String queueName, String receiptHandle)
            throws BaseException {
        try {
            SqsClient sqs = getSqsClient();
            String queueUrl = sqs.getQueueUrl(GetQueueUrlRequest.builder()
                    .queueName(queueName).build()).queueUrl();

            sqs.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .receiptHandle(receiptHandle)
                    .build());
            logger.debug("delete queue, queueUrl=%s".formatted(queueUrl));
        } catch (Exception e) {
            throw new SystemException(AWS_SQS_ACK_ERROR, e);
        }
    }

    /**
     * SQS用の接続・ソケットタイムアウトを設定したクライアントを生成する
     *
     * @return 接続とソケットのタイムアウトを設定したSQSクライアント
     * @throws BaseException
     *     AWSクライアント接続エラー
     */
    private SqsClient getSqsClient() throws BaseException {

        try {
            Apache5HttpClient.Builder httpClientBuilder = Apache5HttpClient.builder()
                    .connectionTimeout(
                            Duration.ofMillis(awsProps.sqsConnnectionTimeout()))
                    .socketTimeout(Duration.ofMillis(awsProps.sqsSocketTimeout()));

            return SqsClient.builder()
                    .region(awsProps.region())
                    .credentialsProvider(awsAuthComponent.getProvider())
                    .httpClientBuilder(httpClientBuilder)
                    .build();
        } catch (Exception e) {
            throw new SystemException(AWS_CLIENT_CONNECT_ERROR, e);
        }
    }

    /**
     * 受信したメッセージ本文と、識別や削除に必要な情報を保持する。
     *
     * @version 1.0.0
     * @param payload
     *     JSONから復元したメッセージの本文
     * @param receiptHandle
     *     SQSが受信時に返したメッセージ削除用のハンドル
     * @param messageId
     *     SQSが付与したメッセージ識別子
     * @param <T>
     *     JSONから復元したメッセージ本文の型
     */
    public static record DequeueResult<T>(T payload, String receiptHandle,
            String messageId) {
    }
}
