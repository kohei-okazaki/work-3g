package jp.co.ha.business.inquiry.service.impl;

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
import jp.co.ha.business.inquiry.service.InquiryManagementService;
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

/**
 * 問い合わせの登録、照会と対応管理を担当する業務サービス。
 *
 * @version 1.0.0
 */
@Service
public class InquiryManagementServiceImpl implements InquiryManagementService {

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
    InquiryManagementServiceImpl(InquiryTypeMtSearchService inquiryTypeMtSearchService,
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

    @Override
    public List<InquiryTypeMt> getInquiryTypeMtList() {
        return inquiryTypeMtSearchService.findAll(SELECT_OPTION);
    }

    @Override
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

    @Override
    public void sendMail() throws BaseException {
        ses.sendMail(ssm.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS),
                SLACK_TITLE_OCCURED,
                AwsSesComponent.MailTemplateKey.INQUIRY_REGIST_TEMPLATE);
    }

    @Override
    public List<CompositeInquiry> getInquiryList(SelectOption selectOption) {
        return inquiryManagementSelectService.findAll(selectOption);
    }

    @Override
    public long count() {
        return inquiryManagementSelectService.count();
    }

    @Override
    public boolean isExistBySeqInquiryMngId(Long seqInquiryMngId) {
        return inquiryManagementSelectService.isExistBySeqInquiryMngId(seqInquiryMngId);
    }

    @Override
    public void updateStatusById(Long seqInquiryMngId, Status status,
            Long seqRootLoginInfoId) {
        InquiryManagement entity = new InquiryManagement();
        entity.setSeqInquiryMngId(seqInquiryMngId);
        entity.setInquiryStatus(status.getValue());
        entity.setResponderLoginId(seqRootLoginInfoId);
        inquiryManagementWriteService.updateStatusById(entity);
    }

    @Override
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

    @Override
    public long countByStatus(Status... statuses) {
        return inquiryManagementSelectService.countByStatusList(statuses == null ? null
                : Arrays.stream(statuses).map(Status::getValue).toArray(String[]::new));
    }
}
