package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.*;

import java.io.StringWriter;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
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
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.MailFromDomainNotVerifiedException;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;
import software.amazon.awssdk.services.ses.model.SendEmailResponse;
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
    private static final Logger LOG = LoggerFactory.getLogger(AwsSesComponent.class);
    /** SESへ渡す件名や本文のコンテンツに指定するUTF-8の文字コード。 */
    private static final Charset CHARSET = Charset.UTF_8;

    /** SESクライアントのリージョンとタイムアウト設定。 */
    @Autowired
    private AwsProperties awsProps;
    /** 実行環境に対応するSESクライアントの認証情報を取得するコンポーネント。 */
    @Autowired
    private AwsAuthComponent auth;
    /** メールテンプレートを取得するAWS Systems Manager連携。 */
    @Autowired
    private AwsSystemsManagerComponent ssm;
    /** FreeMarker設定 */
    @Autowired
    private Configuration freemarkerConfig;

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
        ACCOUNT_RECOVERY_TEMPLATE("account-recovery-template.ftl"),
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

        LOG.debug("認証メール送信完了 認証結果=%s".formatted(resultType));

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

            LOG.debug("Amazon SES region=%s, to_mail_address=%s"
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
            LOG.debug("SES response ID=%s".formatted(response.messageId()));

            return EmailSendResultType.SUCCESS;

        } catch (MailFromDomainNotVerifiedException e) {
            throw new SystemException(
                    AWS_SES_MAIL_ADDRESS_VERRIFIED_ERROR,
                    "メールアドレスがSESに認証されていません.管理画面から認証してください", e);
        }
    }

    /**
     * SES用の接続・ソケットタイムアウトを設定したクライアントを生成する
     *
     * @return 接続とソケットのタイムアウトを設定したSESクライアント
     * @throws BaseException
     *     AWSクライアント接続エラー
     */
    private SesClient getSesClient() throws BaseException {

        try {
            Apache5HttpClient.Builder httpClientBuilder = Apache5HttpClient.builder()
                    .connectionTimeout(
                            Duration.ofMillis(awsProps.sesConnnectionTimeout()))
                    .socketTimeout(Duration.ofMillis(awsProps.sesSocketTimeout()));

            return SesClient.builder()
                    .region(awsProps.region())
                    .credentialsProvider(auth.getProvider())
                    .httpClientBuilder(httpClientBuilder)
                    .build();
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
