package jp.co.ha.business.inquiry.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.db.crud.InquiryManagementSelectService;
import jp.co.ha.business.db.crud.InquiryManagementWriteService;
import jp.co.ha.business.db.crud.InquiryTypeMtSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService.Status;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.entity.InquiryManagement;
import jp.co.ha.db.entity.InquiryTypeMt;

import tools.jackson.databind.json.JsonMapper;

/**
 * 問い合わせの検索、対応者の記録、本文取得と通知失敗時の動作を検証する。
 *
 * @version 1.0.0
 */
public class InquiryManagementServiceImplTest {

    /**
     * 種別は表示順、一覧と件数は指定された検索対象で取得する。
     */
    @Test
    void retrievesTypesAndPendingInquiries() {
        var types = mock(InquiryTypeMtSearchService.class);
        var search = mock(InquiryManagementSelectService.class);
        var inquiries = new InquiryManagementServiceImpl(types, null, search, null, null, null, null);
        var options = new SelectOption.SelectOptionBuilder().limit(10).build();
        var type = new InquiryTypeMt();
        when(types.findAll(any())).thenReturn(List.of(type));
        when(search.count()).thenReturn(7L);
        when(search.countByStatusList("00", "01")).thenReturn(3L);

        assertEquals(List.of(type), inquiries.getInquiryTypeMtList());
        var criteria = ArgumentCaptor.forClass(SelectOption.class);
        verify(types).findAll(criteria.capture());
        assertEquals("DISP_ORDER ASC", criteria.getValue().getOrderBy());
        assertTrue(inquiries.getInquiryList(options).isEmpty());
        verify(search).findAll(options);
        assertEquals(7L, inquiries.count());
        assertEquals(3L, inquiries.countByStatus(Status.NOT_STARTED, Status.IN_PROGRESS));
        assertFalse(inquiries.isExistBySeqInquiryMngId(40L));
        verify(search).isExistBySeqInquiryMngId(40L);
    }

    /**
     * 管理APIの対応状況コードを復元し、問い合わせIDと対応者ログイン情報IDを区別して保存する。
     */
    @Test
    void assignsResponderAndStatusToSelectedInquiry() {
        var update = mock(InquiryManagementWriteService.class);
        var inquiries = new InquiryManagementServiceImpl(null, update, null, null, null, null, null);
        var status = JsonMapper.builder().build().readValue("\"01\"", Status.class);
        assertEquals(Status.IN_PROGRESS, status);
        inquiries.updateStatusById(40L, status, 5L);

        var record = ArgumentCaptor.forClass(InquiryManagement.class);
        verify(update).updateStatusById(record.capture());
        assertEquals(40L, record.getValue().getSeqInquiryMngId());
        assertEquals(5L, record.getValue().getResponderLoginId());
        assertEquals("01", record.getValue().getInquiryStatus());
    }

    /**
     * 本文の全行を読み込み、空ファイルの場合は空文字列を返す。
     *
     * @throws BaseException
     *     本文の取得に失敗した場合
     */
    @Test
    void readsEntireBodyOrEmptyFile() throws BaseException {
        var storage = mock(AwsS3Component.class);
        var inquiries = new InquiryManagementServiceImpl(null, null, null, null, storage, null, null);
        var record = new CompositeInquiry(null, null, null, null, null, null, null, null, "inquiry/test",
                null, null);
        when(storage.getS3ObjectByKey("inquiry/test")).thenReturn(
                new ByteArrayInputStream("確認\r\n依頼".getBytes(StandardCharsets.UTF_8)), InputStream.nullInputStream());

        assertEquals("確認依頼", inquiries.getInquiryBody(record));
        assertEquals("", inquiries.getInquiryBody(record));
    }

    /**
     * 本文取得の途中で読み込みに失敗した場合は部分的な結果を返さない。
     *
     * @throws Exception
     *     入力ストリームの準備に失敗した場合
     */
    @Test
    void reportsUnreadableBodyAsBusinessFailure() throws Exception {
        var storage = mock(AwsS3Component.class);
        var inquiries = new InquiryManagementServiceImpl(null, null, null, null, storage, null, null);
        var record = new CompositeInquiry(null, null, null, null, null, null, null, null, "inquiry/test",
                null, null);
        var input = mock(InputStream.class);
        var failure = new IOException("read failed");
        when(storage.getS3ObjectByKey("inquiry/test")).thenReturn(input);
        when(input.read(any(byte[].class), anyInt(), anyInt())).thenThrow(failure);
        var error = assertThrows(BusinessException.class, () -> inquiries.getInquiryBody(record));
        assertSame(failure, error.getCause());
        verify(input, atLeastOnce()).close();
    }

    /**
     * 管理レコードの登録失敗時には完了通知を送らない。
     */
    @Test
    void skipsSlackAfterDatabaseFailure() {
        var create = mock(InquiryManagementWriteService.class);
        var slack = mock(SlackApiComponent.class);
        var inquiries =
                new InquiryManagementServiceImpl(null, create, null, null, mock(AwsS3Component.class), null, slack);
        var failure = new DataAccessResourceFailureException("insert failed");
        doThrow(failure).when(create).create(any());
        var dto = new InquiryDto(19L, "title", "01", "body");
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class, () -> inquiries.regist(dto)));
        verifyNoInteractions(slack);
    }

    /**
     * 運営宛て通知には設定された宛先と問い合わせ専用テンプレートを使用する。
     *
     * @throws BaseException
     *     メール送信に失敗した場合
     */
    @Test
    void sendsOnlyToConfiguredRecipient() throws BaseException {
        var settings = mock(AwsSystemsManagerComponent.class);
        var mail = mock(AwsSesComponent.class);
        var inquiries = new InquiryManagementServiceImpl(null, null, null, settings, null, mail, null);
        when(settings.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS)).thenReturn("ops@example.test");
        inquiries.sendMail();
        verify(mail).sendMail(eq("ops@example.test"), anyString(),
                eq(AwsSesComponent.MailTemplateKey.INQUIRY_REGIST_TEMPLATE));
        verifyNoMoreInteractions(mail);
    }

    /**
     * 運営宛先を取得できない場合はメールを送信しない。
     *
     * @throws BaseException
     *     設定取得のモックに失敗した場合
     */
    @Test
    void skipsMailWhenRecipientLookupFails() throws BaseException {
        var settings = mock(AwsSystemsManagerComponent.class);
        var mail = mock(AwsSesComponent.class);
        var inquiries = new InquiryManagementServiceImpl(null, null, null, settings, null, mail, null);
        var failure = new SystemException(new IOException("settings unavailable"));
        when(settings.getValue(AwsSystemsManagerComponent.KEY_SYSTEM_MAILADDRESS)).thenThrow(failure);
        assertSame(failure, assertThrows(SystemException.class, inquiries::sendMail));
        verifyNoInteractions(mail);
    }
}
