package jp.co.ha.common.aws;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

import software.amazon.awssdk.regions.Region;

/**
 * AWSクライアントに必要なリージョンとサービス別の接続設定を保持する。
 *
 * @param region
 *     リージョン：設定ファイルで東京を設定
 * @param backet
 *     バケット名：環境毎にバケットを設定
 * @param s3ConnnectionTimeout
 *     S3コネクションタイムアウト：設定ファイルで10秒を設定
 * @param s3SocketTimeout
 *     S3ソケットタイムアウト：設定ファイルで10秒を設定
 * @param sesConnnectionTimeout
 *     SESコネクションタイムアウト：設定ファイルで10秒を設定
 * @param sesSocketTimeout
 *     SESソケットタイムアウト：設定ファイルで10秒を設定
 * @param sesStubFlag
 *     SESスタブフラグ：true:メールを送信しない、false:送信する
 * @param apiLogQueueName
 *     キュー名：環境毎にキュー名を設定
 * @param sqsConnnectionTimeout
 *     SQSコネクションタイムアウト：設定ファイルで10秒を設定
 * @param sqsSocketTimeout
 *     SQSソケットタイムアウト：設定ファイルで10秒を設定
 * @param ssmConnnectionTimeout
 *     SSMコネクションタイムアウト：設定ファイルで10秒を設定
 * @param ssmSocketTimeout
 *     SSMソケットタイムアウト：設定ファイルで10秒を設定
 * @version 1.0.0
 */
@ConfigurationProperties("aws")
@Validated
public record AwsProperties(
        @NotNull Region region,
        @Name("s3.backet") @NotNull String backet,
        @Name("s3.connection.timeout") @NotNull Integer s3ConnnectionTimeout,
        @Name("s3.socket.timeout") @NotNull Integer s3SocketTimeout,
        @Name("ses.connection.timeout") @NotNull Integer sesConnnectionTimeout,
        @Name("ses.socket.timeout") @NotNull Integer sesSocketTimeout,
        @Name("ses.stubflag") @NotNull Boolean sesStubFlag,
        @Name("sqs.queue.api-log") @NotNull String apiLogQueueName,
        @Name("sqs.connection.timeout") @NotNull Integer sqsConnnectionTimeout,
        @Name("sqs.socket.timeout") @NotNull Integer sqsSocketTimeout,
        @Name("ssm.connection.timeout") @NotNull Integer ssmConnnectionTimeout,
        @Name("ssm.socket.timeout") @NotNull Integer ssmSocketTimeout) {
}
