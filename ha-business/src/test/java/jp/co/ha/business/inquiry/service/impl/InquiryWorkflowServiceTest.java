package jp.co.ha.business.inquiry.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.inquiry.dto.InquiryDto;
import jp.co.ha.business.inquiry.service.InquiryManagementService;
import jp.co.ha.business.inquiry.service.InquiryManagementService.Status;

/**
 * 問い合わせの受付と状態変更の回帰テスト。
 *
 * @version 1.0.0
 */
public class InquiryWorkflowServiceTest {

    /**
     * 登録に成功してから担当者にメールを送る。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void submitsBeforeMail() throws Exception {
        var inquiries = mock(InquiryManagementService.class);
        var workflow = new InquiryWorkflowServiceImpl(inquiries);
        var dto = new InquiryDto(5L, "題名", "01", "本文");
        workflow.submit(dto);
        var actions = inOrder(inquiries);
        actions.verify(inquiries).regist(dto);
        actions.verify(inquiries).sendMail();
    }

    /**
     * 存在する問い合わせに限り応答者を記録する。
     *
     * @throws Exception
     *     業務処理に失敗した場合
     */
    @Test
    void updatesOnlyExistingInquiries() throws Exception {
        var inquiries = mock(InquiryManagementService.class);
        var workflow = new InquiryWorkflowServiceImpl(inquiries);
        when(inquiries.isExistBySeqInquiryMngId(42L)).thenReturn(true);
        assertFalse(workflow.respond(41L, Status.COMPLETED, 7L));
        assertTrue(workflow.respond(42L, Status.COMPLETED, 7L));
        verify(inquiries, never()).updateStatusById(eq(41L), any(), any());
        verify(inquiries).updateStatusById(42L, Status.COMPLETED, 7L);
        when(inquiries.countByStatus(Status.NOT_STARTED)).thenReturn(3L);
        when(inquiries.countByStatus(Status.COMPLETED)).thenReturn(5L);
        assertEquals(3L, workflow.countByStatus("99"));
        assertEquals(5L, workflow.countByStatus("02"));
    }

}
