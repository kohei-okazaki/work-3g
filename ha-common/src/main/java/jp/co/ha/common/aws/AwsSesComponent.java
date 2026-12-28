package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.AWS_CLIENT_CONNECT_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_SES_MAIL_ADDRESS_VERRIFIED_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.MAIL_TEMPLATE_REQUIED_ERROR;

import java.io.StringWriter;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;

import org.springframework.stereotype.Component;

import freemarker.template.Configuration;
import freemarker.template.Template;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.BaseEnum;
import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.StringUtil;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.retries.StandardRetryStrategy;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.MailFromDomainNotVerifiedException;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendEmailResponse;
import software.amazon.awssdk.services.ses.model.SesException;
import software.amazon.awssdk.services.ses.model.VerifyEmailIdentityRequest;
import software.amazon.awssdk.services.ses.model.VerifyEmailIdentityResponse;

/**
 * AWS-Simple Email ServiceのComponent
 *
 * @version 1.0.0
 */
@Component
public class AwsSesComponent {

    /** メールアドレスの認証とメール送信の結果を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(AwsSesComponent.class);
    /** SESへ渡す件名や本文のコンテンツに指定するUTF-8の文字コード。 */
    private static final Charset CHARSET = Charset.UTF_8;

    /** SESクライアントのリージョンとタイムアウト設定。 */
    private final AwsProperties awsProps;
    /** 実行環境に対応するSESクライアントの認証情報を取得するコンポーネント。 */
    private final AwsAuthComponent awsAuthComponent;
    /** メールテンプレートを取得するAWS Systems Manager連携。 */
    private final AwsSystemsManagerComponent ssm;
    /** FreeMarker設定 */
    private final Configuration freemarkerConfig;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param awsProps
     *     SESクライアントのリージョンとタイムアウト設定。
     * @param awsAuthComponent
     *     実行環境に対応するSESクライアントの認証情報を取得するコンポーネント。
     * @param ssm
     *     メールテンプレートを取得するAWS Systems Manager連携。
     * @param freemarkerConfig
     *     メール本文の生成に使用するFreeMarkerのテンプレート設定
     */
    AwsSesComponent(AwsProperties awsProps, AwsAuthComponent awsAuthComponent,
            AwsSystemsManagerComponent ssm, Configuration freemarkerConfig) {
        this.awsProps = awsProps;
        this.awsAuthComponent = awsAuthComponent;
        this.ssm = ssm;
        this.freemarkerConfig = freemarkerConfig;
    }

    /**
     * 認証結果区分
     *
     * @version 1.0.0
     */
    public static enum VerifyResultType implements BaseEnum {

        /** 認証済 */
        AUTHED("0"),
        /** 未認証 */
        STILL("1");

        /** メールアドレスの検証結果のコード。 */
        private String value;

        /**
         * メールアドレスの検証結果に対応するコードを設定する。
         *
         * @param value
         *     アドレスが検証済みかどうかを表すコード
         */
        private VerifyResultType(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * メールアドレスの検証結果コードに対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static VerifyResultType of(String value) {
            return BaseEnum.of(VerifyResultType.class, value);
        }

    }

    /**
     * Eメール送信結果区分
     *
     * @version 1.0.0
     */
    public static enum EmailSendResultType implements BaseEnum {

        /** 送信成功 */
        SUCCESS("0"),
        /** 送信失敗 */
        FAILED("1"),
        /** 未送信 */
        NOT_SEND("2");

        /** メール送信結果のコード。 */
        private String value;

        /**
         * メール送信の結果に対応するコードを設定する。
         *
         * @param value
         *     メールの送信状態を識別するコード
         */
        private EmailSendResultType(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * メールの送信結果コードに対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static EmailSendResultType of(String value) {
            return BaseEnum.of(EmailSendResultType.class, value);
        }
    }

    /**
     * メールキー
     * 
     * @version 1.0.0
     */
    public static enum MailTemplateKey implements BaseEnum {

        /** 健康管理アプリパスワード再設定メールのテンプレートキー */
        DASHBOARD_USER_RECOVERY_TEMPLATE("dashboard-user-recovery-template.ftl"),
        /** 新規登録のメール本人確認 */
        REGISTRATION_TEMPLATE("registration-template.ftl"),
        /** 健康管理ヘルスチェックのテンプレートキー */
        HEALTHINFO_CHECK_TEMPLATE("health-check-template.ftl"),
        /** 健康情報登録完了メールのテンプレートキー */
        HEALTHINFO_REGIST_TEMPLATE("healthinfo-regist-template.ftl"),
        /** 問い合わせ完了通知メールのテンプレートキー */
        INQUIRY_REGIST_TEMPLATE("inquiry-regist-template.ftl");

        /**
         * メールの用途ごとにテンプレートを検索するキーを設定する。
         *
         * @param value
         *     メールテンプレートを検索するキー
         */
        private MailTemplateKey(String value) {
            this.value = value;
        }

        /** Systems Managerでメールテンプレートを検索するキー。 */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

    }

    /**
     * Eメールアドレスの検証を行う
     *
     * @param mailAddress
     *     検証用Eメールアドレス
     * @return 認証結果
     * @throws BaseException
     *     AWSクライアント接続に失敗した場合
     */
    public VerifyResultType verifyEmailAddress(String mailAddress)
            throws BaseException {

        VerifyEmailIdentityRequest request = VerifyEmailIdentityRequest.builder()
                .emailAddress(mailAddress)
                .build();

        VerifyEmailIdentityResponse response = getSesClient()
                .verifyEmailIdentity(request);

        VerifyResultType resultType = StringUtil
                .isEmpty(response.responseMetadata().requestId())
                        ? VerifyResultType.STILL
                        : VerifyResultType.AUTHED;

        logger.debug("認証メール送信完了 認証結果=%s".formatted(resultType));

        return resultType;

    }

    /**
     * Eメールを送信する
     *
     * @param to
     *     宛先メールアドレス
     * @param titleText
     *     メール件名
     * @param templateId
     *     テンプレートID
     * @return Eメール送信結果区分
     * @throws BaseException
     *     メール送信に失敗した場合
     * @see #sendMail(String, String, String, Map)
     */
    public EmailSendResultType sendMail(String to, String titleText,
            MailTemplateKey templateId) throws BaseException {
        return sendMail(to, titleText, templateId, Collections.emptyMap());
    }

    /**
     * Eメールを送信する
     *
     * @param to
     *     宛先メールアドレス
     * @param titleText
     *     メール件名
     * @param templateKey
     *     メールテンプレートキー
     * @param bodyMap
     *     メール本文を置換するmap
     * @return Eメール送信結果区分
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    public EmailSendResultType sendMail(String to, String titleText,
            MailTemplateKey templateKey, Map<String, String> bodyMap)
            throws BaseException {
        return sendMail(to, titleText, templateKey.getValue(), bodyMap);
    }

    /**
     * Eメールを送信する
     *
     * @param to
     *     宛先メールアドレス
     * @param titleText
     *     メール件名
     * @param templateId
     *     テンプレートID
     * @param bodyMap
     *     メール本文を置換するmap
     * @return Eメール送信結果区分
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    public EmailSendResultType sendMail(String to, String titleText, String templateId,
            Map<String, String> bodyMap) throws BaseException {

        if (awsProps.sesStubFlag()) {
            return EmailSendResultType.NOT_SEND;
        }

        try (SesClient sesClient = getSesClient()) {

            logger.debug("Amazon SES region=%s, to_mail_address=%s"
                    .formatted(awsProps.region().id(), to));

            Destination destination = Destination.builder()
                    .toAddresses(to)
                    .bccAddresses(ssm
                            .getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS))
                    .build();

            Body body = getBody(templateId, bodyMap);
            Message message = Message.builder()
                    .subject(getContent(titleText))
                    .body(body)
                    .build();

            SendEmailRequest request = SendEmailRequest.builder()
                    .source(ssm
                            .getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS))
                    .destination(destination)
                    .message(message)
                    .build();

            SendEmailResponse response = sesClient.sendEmail(request);
            logger.debug("SES response ID=%s".formatted(response.messageId()));

            return EmailSendResultType.SUCCESS;

        } catch (MailFromDomainNotVerifiedException e) {
            throw new SystemException(
                    AWS_SES_MAIL_ADDRESS_VERRIFIED_ERROR,
                    "メールアドレスがSESに認証されていません.管理画面から認証してください", e);
        }
    }

    /**
     * 回復メールを登録先だけに送信し、受付可否をキューの判断に必要な区分で返す。<br>
     * 送信可否が不明な通信失敗に対してSDKが同じリンクを再送しないよう、呼び出しを1回に制限する。
     *
     * @param to
     *     照合済みの登録メールアドレス
     * @param title
     *     回復メールの件名
     * @param parameters
     *     回復テンプレートに渡すリンクの組み立て情報
     * @return 受理、明示的な拒否、再試行可能な拒否、または成否不明
     */
    public RecoveryDeliveryResult sendDashboardUserRecoveryMail(String to, String title,
            Map<String, String> parameters) {
        return sendPrivateMail(to, title, MailTemplateKey.DASHBOARD_USER_RECOVERY_TEMPLATE, parameters);
    }

    /**
     * 登録確認コードを申請先だけに送る。
     *
     * @param to
     *     登録申請先
     * @param code
     *     一度だけ使える確認コード
     * @return 送信結果
     */
    public RecoveryDeliveryResult sendRegistrationCode(String to, String code) {
        return sendPrivateMail(to, "ユーザ登録の確認コード", MailTemplateKey.REGISTRATION_TEMPLATE,
                Map.of("code", code));
    }

    /**
     * BCCや宛先ログを使わず、認証用メールを本人だけに送信する。
     *
     * @param to
     *     宛先
     * @param title
     *     件名
     * @param template
     *     認証用テンプレート
     * @param parameters
     *     本文の置換値
     * @return 送信結果
     */
    private RecoveryDeliveryResult sendPrivateMail(String to, String title,
            MailTemplateKey template, Map<String, String> parameters) {
        if (awsProps.sesStubFlag()) {
            return RecoveryDeliveryResult.REJECTED;
        }

        SendEmailRequest request;
        SesClient client;
        try {
            String sender = ssm
                    .getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS);
            request = SendEmailRequest.builder()
                    .source(sender)
                    .destination(Destination.builder().toAddresses(to).build())
                    .message(Message.builder().subject(getContent(title))
                            .body(getBody(template.getValue(), parameters))
                            .build())
                    .build();
            client = getSesClient(true);
        } catch (@SuppressWarnings("unused") BaseException | RuntimeException e) {
            return RecoveryDeliveryResult.REJECTED;
        }

        try (client) {
            client.sendEmail(request);
            return RecoveryDeliveryResult.ACCEPTED;
        } catch (SesException e) {
            return classifyRecoveryRejection(e);
        } catch (@SuppressWarnings("unused") RuntimeException e) {
            return RecoveryDeliveryResult.UNKNOWN;
        }
    }

    /**
     * SESが受理していないと判断できる応答だけを再試行候補にする。
     *
     * @param error
     *     SESが返したサービスエラー
     * @return 回復メールの扱いに必要な応答の区分
     */
    private RecoveryDeliveryResult classifyRecoveryRejection(SesException error) {
        if (error.isThrottlingException()) {
            return RecoveryDeliveryResult.RETRYABLE_REJECTION;
        }
        String code = error.awsErrorDetails() == null ? ""
                : error.awsErrorDetails().errorCode();
        if (error.statusCode() >= 400 && error.statusCode() < 500
                && error.statusCode() != 408
                && !"RequestTimeout".equals(code)
                && !"RequestTimeoutException".equals(code)) {
            return RecoveryDeliveryResult.REJECTED;
        }
        return RecoveryDeliveryResult.UNKNOWN;
    }

    /**
     * 回復トークンを取り消すか、別の送信を行うかを決めるための送信結果。
     *
     * @version 1.0.0
     */
    public enum RecoveryDeliveryResult {
        /** SESが送信要求を受理した状態 */
        ACCEPTED,
        /** SESが処理を拒否し、送信枠が空いた後に再試行可能な状態 */
        RETRYABLE_REJECTION,
        /** 送信されていないことが分かり、同じ依頼の再試行を行わない状態 */
        REJECTED,
        /** 通信切断などでSESが受理したか確認できない状態 */
        UNKNOWN
    }

    /**
     * SES用の接続・ソケットタイムアウトを設定したクライアントを生成する
     *
     * @return 接続とソケットのタイムアウトを設定したSESクライアント
     * @throws BaseException
     *     AWSクライアント接続エラー
     */
    private SesClient getSesClient() throws BaseException {
        return getSesClient(false);
    }

    /**
     * SESクライアントを、回復メールに必要な再試行制御を選んで初期化する。
     *
     * @param singleAttempt
     *     SDKによる外部送信の自動再試行を無効にする場合はtrue
     * @return 送信時に使用するSESクライアント
     * @throws BaseException
     *     クライアントを初期化できない場合
     */
    private SesClient getSesClient(boolean singleAttempt) throws BaseException {
        try {
            Apache5HttpClient.Builder httpClientBuilder = Apache5HttpClient.builder()
                    .connectionTimeout(
                            Duration.ofMillis(awsProps.sesConnnectionTimeout()))
                    .socketTimeout(Duration.ofMillis(awsProps.sesSocketTimeout()));

            var builder = SesClient.builder()
                    .region(awsProps.region())
                    .credentialsProvider(awsAuthComponent.getProvider())
                    .httpClientBuilder(httpClientBuilder);
            if (singleAttempt) {
                builder.overrideConfiguration(ClientOverrideConfiguration.builder()
                        .retryStrategy(
                                StandardRetryStrategy.builder().maxAttempts(1).build())
                        .apiCallTimeout(Duration.ofSeconds(20))
                        .build());
            }
            return builder.build();
        } catch (Exception e) {
            throw new SystemException(AWS_CLIENT_CONNECT_ERROR, e);
        }
    }

    /**
     * {@linkplain Content}を返す
     *
     * @param text
     *     本文
     * @return UTF-8で送信するメールの文面
     */
    private Content getContent(String text) {
        return Content.builder()
                .charset(CHARSET.getValue())
                .data(text)
                .build();
    }

    /**
     * {@linkplain Body}を返す
     *
     * @param templateId
     *     テンプレートID
     * @param bodyMap
     *     メール本文の置換用Map
     * @return テンプレートのプレースホルダーを置換したメール本文
     * @throws BaseException
     *     メールテンプレートの取得に失敗した場合
     */
    private Body getBody(String templateId, Map<String, String> bodyMap)
            throws BaseException {

        if (StringUtil.isEmpty(templateId)) {
            // テンプレートIDが未指定の場合
            throw new SystemException(MAIL_TEMPLATE_REQUIED_ERROR,
                    "メールテンプレートIDが未指定です。templateId=%s".formatted(templateId));
        }

        try {
            StringWriter stringWriter = new StringWriter();

            Template template = freemarkerConfig.getTemplate(templateId);
            template.process(bodyMap, stringWriter);

            return Body.builder()
                    .html(getContent(stringWriter.toString()))
                    .build();

        } catch (Exception e) {
            throw new SystemException(e);
        }

    }

}
