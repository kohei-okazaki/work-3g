package jp.co.ha.root.contents.inquiry.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.component.InquiryComponent;
import jp.co.ha.business.component.InquiryComponent.Status;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;
import jp.co.ha.root.contents.inquiry.request.InquiryNoticeApiRequest;
import jp.co.ha.root.contents.inquiry.service.InquiryService;
import jp.co.ha.root.contents.inquiry.service.InquiryServiceImpl;
import jp.co.ha.root.type.RootApiResult;

/**
 * 問い合わせの通知件数と担当者によるステータス更新を検証する。
 *
 * @version 1.0.0
 */
public class InquiryActionApiTest {

    /**
     * 通知件数は指定ステータスを使い、不明な値は未対応件数を返す。
     *
     * @param code
     *     通知APIへ指定するステータスコード
     * @param status
     *     実際に件数を取得するステータス
     */
    @ParameterizedTest
    @CsvSource({ "00,NOT_STARTED", "01,IN_PROGRESS", "02,COMPLETED", "99,NOT_STARTED" })
    void countsRequestedStatusOrFallsBackToNotStarted(String code, Status status) {
        InquiryComponent component = mock(InquiryComponent.class);
        when(component.countByStatus(status)).thenReturn(6L);
        InquiryNoticeApiController controller = new InquiryNoticeApiController();
        ReflectionTestUtils.setField(controller, "service", service(component));

        var response = controller.notice(new InquiryNoticeApiRequest(), code);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        assertEquals(6L, response.getBody().getCount());
        verify(component).countByStatus(status);
    }

    /**
     * 指定した問い合わせへ担当者IDと新ステータスを渡す。
     *
     * @throws BaseException
     *     問い合わせの更新に失敗した場合
     */
    @Test
    void dispatchesStatusUpdateForTheMatchedInquiry() throws BaseException {
        InquiryComponent component = mock(InquiryComponent.class);
        when(component.isExistBySeqInquiryMngId(31L)).thenReturn(true);
        InquiryEditApiController controller = new InquiryEditApiController();
        ReflectionTestUtils.setField(controller, "service", service(component));
        InquiryEditApiRequest request = new InquiryEditApiRequest();
        request.setStatus(Status.COMPLETED);
        request.setSeqRootLoginInfoId(42L);

        var response = controller.edit(31L, request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(RootApiResult.SUCCESS, response.getBody().getRootApiResult());
        verify(component).updateStatusById(31L, Status.COMPLETED, 42L);
    }

    /**
     * 未登録の問い合わせを編集しようとしたときは存在確認だけを実行する。
     *
     * @throws BaseException
     *     問い合わせの更新に失敗した場合
     */
    @Test
    void rejectsUpdateForMissingInquiry() throws BaseException {
        InquiryComponent component = mock(InquiryComponent.class);
        InquiryEditApiController controller = new InquiryEditApiController();
        ReflectionTestUtils.setField(controller, "service", service(component));

        var response = controller.edit(31L, new InquiryEditApiRequest());

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(RootApiResult.FAILURE, response.getBody().getRootApiResult());
        assertEquals("inquriy_management is not found. seq_inquriy_mng_id=31",
                response.getBody().getErrorList().getFirst().getMessage());
        verify(component).isExistBySeqInquiryMngId(31L);
        verifyNoMoreInteractions(component);
    }

    /**
     * 永続化と本文の取得を外部へ接続せずに実サービスを使う。
     *
     * @param component
     *     問い合わせの永続化モック
     * @return コントローラーに接続する問い合わせサービス
     */
    private InquiryService service(InquiryComponent component) {
        InquiryService service = new InquiryServiceImpl();
        ReflectionTestUtils.setField(service, "component", component);
        return service;
    }
}
