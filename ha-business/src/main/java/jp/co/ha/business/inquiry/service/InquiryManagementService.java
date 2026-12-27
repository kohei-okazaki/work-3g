package jp.co.ha.business.inquiry.service;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.Arrays;
import java.util.List;
import java.util.StringJoiner;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.InquiryManagementSelectService;
import jp.co.ha.business.db.crud.InquiryManagementWriteService;
import jp.co.ha.business.db.crud.InquiryTypeMtSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.db.SelectOption.SortType;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryTypeMt;

import jp.co.ha.common.type.BaseEnum;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 問い合わせの登録、照会と対応管理を担当する業務サービス。
 *
 * @version 1.0.0
 */
@Service
public class InquiryManagementService {

    /** 問い合わせ種別を画面の表示順で取得するための検索条件 */
    private static final SelectOption SELECT_OPTION = new SelectOptionBuilder()
            .orderBy("DISP_ORDER", SortType.ASC)
            .build();
    /** 問い合わせ本文をSlackで共有する際のファイルタイトル */
    private static final String SLACK_TITLE_REGIST = "問い合わせ登録";
    /** 問い合わせ完了メールの件名 */
    private static final String SLACK_TITLE_OCCURED = "inquiry/";

    /** 問い合わせフォームに表示する種別の選択肢を取得するサービス */
    private final InquiryTypeMtSearchService inquiryTypeMtSearchService;
    /** 管理情報の書き込み */
    private final InquiryManagementWriteService inquiryManagementWriteService;
    /** 管理画面の問い合わせ一覧、件数、存在確認に使う検索サービス */
    private final InquiryManagementSelectService inquiryManagementSelectService;
    /** 問い合わせ完了メールの送信先をParameter Storeから取得するコンポーネント */
    private final AwsSystemsManagerComponent ssm;
    /** 問い合わせ本文をS3に保存し、詳細表示時に読み出すコンポーネント */
    private final AwsS3Component s3;
    /** 問い合わせ完了メールを送信するコンポーネント */
    private final AwsSesComponent ses;
    /** 問い合わせ登録時に本文をSlackへ通知するコンポーネント */
    private final SlackApiComponent slack;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param inquiryTypeMtSearchService
     *     問い合わせフォームに表示する種別の選択肢を取得するサービス
     * @param inquiryManagementWriteService
     *     管理情報の書き込み
     * @param inquiryManagementSelectService
     *     管理画面の問い合わせ一覧、件数、存在確認に使う検索サービス
     * @param ssm
     *     問い合わせ完了メールの送信先をParameter Storeから取得するコンポーネント
     * @param s3
     *     問い合わせ本文をS3に保存し、詳細表示時に読み出すコンポーネント
     * @param ses
     *     問い合わせ完了メールを送信するコンポーネント
     * @param slack
     *     問い合わせ登録時に本文をSlackへ通知するコンポーネント
     */
    InquiryManagementService(InquiryTypeMtSearchService inquiryTypeMtSearchService,
            InquiryManagementWriteService inquiryManagementWriteService,
            InquiryManagementSelectService inquiryManagementSelectService,
            AwsSystemsManagerComponent ssm,
            AwsS3Component s3,
            AwsSesComponent ses,
            SlackApiComponent slack) {
        this.inquiryTypeMtSearchService = inquiryTypeMtSearchService;
        this.inquiryManagementWriteService = inquiryManagementWriteService;
        this.inquiryManagementSelectService = inquiryManagementSelectService;
        this.ssm = ssm;
        this.s3 = s3;
        this.ses = ses;
        this.slack = slack;
    }

    /**
     * 問い合わせ種別リストを返す
     *
     * @return 問い合わせ種別リスト
     */
    public List<InquiryTypeMt> getInquiryTypeMtList() {
        return inquiryTypeMtSearchService.findAll(SELECT_OPTION);
    }

    /**
     * 問い合わせ管理情報を登録する
     *
     * @param dto
     *     問い合わせDto
     * @throws BaseException
     *     問い合わせ情報の登録に失敗した場合
     * @throws jp.co.ha.common.exception.SystemRuntimeException
     *     登録した問い合わせ本文のSlack共有に失敗した場合
     */
    public void regist(InquiryDto dto) throws BaseException {

        // S3登録
        String s3Key = new StringJoiner(StringUtil.THRASH)
                .add(AwsS3Component.AwsS3Key.INQUIRY.getValue())
                .add(String.valueOf(dto.seqUserId()))
                .add(DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                        YYYYMMDDHHMMSS_NOSEP))
                .toString();
        s3.putFile(s3Key, dto.body());

        // DB登録
        InquiryManagement entity = new InquiryManagement();
        entity.setSeqUserId(dto.seqUserId());
        entity.setS3Key(s3Key);
        entity.setInquiryStatus(Status.NOT_STARTED.getValue());
        entity.setInquiryType(dto.type());
        entity.setTitle(dto.title());
        entity.setDeleteFlag(false);
        inquiryManagementWriteService.create(entity);

        // Slack通知
        slack.sendFile(SlackApiComponent.ContentType.DASHBOARD, dto.body().getBytes(),
                s3Key, SLACK_TITLE_REGIST,
                "問い合わせユーザID=%s, S3キー=%sを登録".formatted(dto.seqUserId(), s3Key));
    }

    /**
     * 問い合わせ完了メールを送信する
     *
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    public void sendMail() throws BaseException {
        ses.sendMail(ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS),
                SLACK_TITLE_OCCURED,
                AwsSesComponent.MailTemplateKey.INQUIRY_REGIST_TEMPLATE);
    }

    /**
     * 問い合わせ情報一覧を取得する
     *
     * @param selectOption
     *     検索オプション
     * @return 問い合わせ情報一覧
     */
    public List<CompositeInquiry> getInquiryList(SelectOption selectOption) {
        return inquiryManagementSelectService.findAll(selectOption);
    }

    /**
     * 問い合わせ情報の総件数を取得する
     *
     * @return 総件数
     */
    public long count() {
        return inquiryManagementSelectService.count();
    }

    /**
     * 指定した問い合わせIDが存在するか判定する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @return 判定結果
     */
    public boolean isExistBySeqInquiryMngId(Long seqInquiryMngId) {
        return inquiryManagementSelectService.isExistBySeqInquiryMngId(seqInquiryMngId);
    }

    /**
     * 問い合わせ管理情報のステータスを更新する
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @param status
     *     問い合わせステータス
     * @param seqRootLoginInfoId
     *     対応者ログイン情報IDに設定する管理者サイトユーザログイン情報ID
     */
    public void updateStatusById(Long seqInquiryMngId, Status status,
            Long seqRootLoginInfoId) {
        InquiryManagement entity = new InquiryManagement();
        entity.setSeqInquiryMngId(seqInquiryMngId);
        entity.setInquiryStatus(status.getValue());
        entity.setResponderLoginId(seqRootLoginInfoId);
        inquiryManagementWriteService.updateStatusById(entity);
    }

    /**
     * S3の問い合わせ内容を返す
     *
     * @param entity
     *     問い合わせ情報
     * @return 問い合わせ内容
     * @throws BaseException
     *     S3からデータの取得に失敗した場合
     */
    public String getInquiryBody(CompositeInquiry entity) throws BaseException {

        try (InputStream is = s3.getS3ObjectByKey(entity.s3Key());
                Reader r = new InputStreamReader(is);
                BufferedReader br = new BufferedReader(r)) {
            StringBuilder sb = new StringBuilder();
            String line = null;

            while ((line = br.readLine()) != null) {
                sb.append(line);
            }

            return sb.toString();
        } catch (IOException e) {
            throw new BusinessException(e);
        }

    }

    /**
     * 指定した問い合わせステータスの件数を取得
     *
     * @param statuses
     *     問い合わせステータス
     * @return 件数
     */
    public long countByStatus(Status... statuses) {
        return inquiryManagementSelectService.countByStatusList(statuses == null ? null
                : Arrays.stream(statuses).map(Status::getValue).toArray(String[]::new));
    }

    /**
     * 問い合わせステータスの列挙体
     *
     * @version 1.0.0
     */
    @JsonDeserialize(using = InquiryStatusDeserializer.class)
    public static enum Status implements BaseEnum {

        /** 00：未対応 */
        NOT_STARTED("00"),
        /** 01：対応中 */
        IN_PROGRESS("01"),
        /** 02：完了 */
        COMPLETED("02"),;

        /**
         * 問い合わせの対応状況を検索・更新するための状態コードを保持する。
         *
         * @param value
         *     問い合わせ対応状況のコード
         */
        private Status(String value) {
            this.value = value;
        }

        /** 問い合わせ対応状況のコード */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された対応状況コードから問い合わせ対応状況を検索する。
         *
         * @param value
         *     検索する対応状況コード
         * @return 一致する問い合わせ対応状況。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static Status of(String value) {
            return BaseEnum.of(Status.class, value);
        }
    }

    /**
     * JSONの問い合わせステータスのデシリアライズクラス<br>
     * 文字列型のJSONをJavaのクラスに変換する
     *
     * @version 1.0.0
     */
    public static class InquiryStatusDeserializer extends ValueDeserializer<Status> {

        @Override
        public Status deserialize(JsonParser parser, DeserializationContext ctxt)
                throws JacksonException {
            return Status.of(parser.getValueAsString());
        }

    }

    /**
     * 問い合わせ種別の列挙体
     *
     * @version 1.0.0
     */
    public static enum Type implements BaseEnum {

        /** 00：未対応 */
        NOT_STARTED("00"),
        /** 01：対応中 */
        IN_PROGRESS("01"),
        /** 02：完了 */
        COMPLETED("02"),;

        /**
         * 問い合わせフォームの選択肢と種別マスタを対応付けるコードを保持する。
         *
         * @param value
         *     問い合わせ種別マスタのコード
         */
        private Type(String value) {
            this.value = value;
        }

        /** 問い合わせ種別マスタのコード */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された問い合わせ種別コードから問い合わせ種別を検索する。
         *
         * @param value
         *     検索する問い合わせ種別コード
         * @return 一致する問い合わせ種別。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static Type of(String value) {
            return BaseEnum.of(Type.class, value);
        }

    }
}
