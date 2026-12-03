package jp.co.ha.business.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.aws.AwsProperties;
import software.amazon.awssdk.regions.Region;

/**
 * 業務モジュールの外部設定を読み込み、利用側に渡す設定 Bean を組み立てる。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({
        BusinessPropertyConfig.ReferenceFileSettings.class,
        BusinessPropertyConfig.HealthInfoSettings.class,
        BusinessPropertyConfig.RootApiSettings.class,
        BusinessPropertyConfig.AwsSettings.class
})
public class BusinessPropertyConfig {

    /**
     * 健康情報で使う参照ファイルの格納先と各サービスの接続先をまとめる。
     *
     * @param referenceFile
     *     参照ファイル設定
     * @param healthInfo
     *     健康情報サービス設定
     * @param rootApi
     *     管理者用 API 設定
     * @return 業務処理が参照する健康情報設定
     */
    @Bean
    HealthInfoProperties healthInfoProperties(
            ReferenceFileSettings referenceFile, HealthInfoSettings healthInfo,
            RootApiSettings rootApi) {
        return new HealthInfoProperties(
                referenceFile.path(),
                healthInfo.nodeApiUrl(),
                healthInfo.dashboardUrl(),
                healthInfo.apiUrl(),
                rootApi.url(),
                healthInfo.trackApiUrl(),
                healthInfo.trackApiDbMigrateFlg());
    }

    /**
     * 接続設定を現在の AWS クライアント共通設定に変換する。
     *
     * @param settings
     *     AWS の外部設定
     * @return AWS クライアントが参照する設定
     */
    @Bean
    AwsProperties awsProperties(AwsSettings settings) {
        var s3 = settings.s3();
        var ses = settings.ses();
        var sqs = settings.sqs();
        var ssm = settings.ssm();
        return new AwsProperties(
                Region.of(settings.region()),
                s3.backet(),
                s3.connectionTimeout(),
                s3.socketTimeout(),
                ses.connectionTimeout(),
                ses.socketTimeout(),
                ses.stubflag(),
                sqs.apiLogQueueName(),
                sqs.connectionTimeout(),
                sqs.socketTimeout(),
                ssm.connectionTimeout(),
                ssm.socketTimeout());
    }

    /**
     * 照会ファイルの保存先を取り込む。
     *
     * @param path
     *     照会ファイルの格納パス
     * @version 1.0.0
     */
    @ConfigurationProperties("reference.file")
    @Validated
    record ReferenceFileSettings(@NotNull String path) {
    }

    /**
     * 既存の健康情報サービス設定を読み込む。
     *
     * @param nodeApiUrl
     *     Node API の基底 URL
     * @param dashboardUrl
     *     健康情報ダッシュボードの基底 URL
     * @param apiUrl
     *     健康情報 API の基底 URL
     * @param trackApiUrl
     *     健康情報蓄積 API の基底 URL
     * @param trackApiDbMigrateFlg
     *     健康情報蓄積 API の DB 移行フラグ
     * @version 1.0.0
     */
    @ConfigurationProperties("healthinfo")
    @Validated
    record HealthInfoSettings(
            @Name("node.api.url") @NotNull String nodeApiUrl,
            @Name("dashboard.url") @NotNull String dashboardUrl,
            @Name("api.url") @NotNull String apiUrl,
            @Name("track.api.url") @NotNull String trackApiUrl,
            @Name("track.api.db.migrate.flg") @NotNull Boolean trackApiDbMigrateFlg) {
    }

    /**
     * 管理者用 API の接続先を読み込む。
     *
     * @param url
     *     管理者用 API の基底 URL
     * @version 1.0.0
     */
    @ConfigurationProperties("root.api")
    @Validated
    record RootApiSettings(@NotNull String url) {
    }

    /**
     * AWS の共通リージョン設定とサービス別の設定を読み込む。
     *
     * @param region
     *     リージョン識別子
     * @param s3
     *     ファイル保管用の接続設定
     * @param ses
     *     メール送信用の接続設定
     * @param sqs
     *     キュー利用時の接続設定
     * @param ssm
     *     パラメーター取得時の接続設定
     * @version 1.0.0
     */
    @ConfigurationProperties("aws")
    @Validated
    record AwsSettings(
            @NotNull String region,
            @Valid @NotNull S3Settings s3,
            @Valid @NotNull SesSettings ses,
            @Valid @NotNull SqsSettings sqs,
            @Valid @NotNull ConnectionSettings ssm) {
    }

    /**
     * ファイルの保管先と S3 接続時の制限時間を保持する。
     *
     * @param backet
     *     既存の設定キー `aws.s3.backet` から読み込むバケット名
     * @param connectionTimeout
     *     接続確立までの制限時間（ミリ秒）
     * @param socketTimeout
     *     ソケットの待機制限時間（ミリ秒）
     * @version 1.0.0
     */
    record S3Settings(
            @NotNull String backet,
            @Name("connection.timeout") @NotNull Integer connectionTimeout,
            @Name("socket.timeout") @NotNull Integer socketTimeout) {
    }

    /**
     * メール送信処理で使うスタブ設定と SES 接続時の制限時間を保持する。
     *
     * @param stubflag
     *     実際のメール送信を省略するか
     * @param connectionTimeout
     *     接続確立までの制限時間（ミリ秒）
     * @param socketTimeout
     *     ソケットの待機制限時間（ミリ秒）
     * @version 1.0.0
     */
    record SesSettings(
            @NotNull Boolean stubflag,
            @Name("connection.timeout") @NotNull Integer connectionTimeout,
            @Name("socket.timeout") @NotNull Integer socketTimeout) {
    }

    /**
     * API ログのキューと SQS 接続時の制限時間を保持する。
     *
     * @param apiLogQueueName
     *     API 通信ログのキュー名
     * @param connectionTimeout
     *     接続確立までの制限時間（ミリ秒）
     * @param socketTimeout
     *     ソケットの待機制限時間（ミリ秒）
     * @version 1.0.0
     */
    record SqsSettings(
            @Name("queue.api-log") @NotNull String apiLogQueueName,
            @Name("connection.timeout") @NotNull Integer connectionTimeout,
            @Name("socket.timeout") @NotNull Integer socketTimeout) {
    }

    /**
     * パラメーター取得時の接続とソケットの制限時間を保持する。
     *
     * @param connectionTimeout
     *     接続確立までの制限時間（ミリ秒）
     * @param socketTimeout
     *     ソケットの待機制限時間（ミリ秒）
     * @version 1.0.0
     */
    record ConnectionSettings(
            @Name("connection.timeout") @NotNull Integer connectionTimeout,
            @Name("socket.timeout") @NotNull Integer socketTimeout) {
    }
}
