package jp.co.ha.root.base;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.format.DateTimeParseException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.NoHandlerFoundException;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.dashboarduser.service.impl.DashboardUserEditServiceImpl;
import jp.co.ha.business.db.crud.RootUserNoteInfoSearchService;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.root.contents.dashboarduser.controller.DashboardUserEditApiController;
import jp.co.ha.root.contents.dashboarduser.service.impl.DashboardUserEditApiServiceImpl;
import jp.co.ha.root.contents.note.controller.NoteListApiController;
import jp.co.ha.root.contents.note.service.impl.NoteServiceTestFactory;
import jp.co.ha.root.type.RootApiResult;

import tools.jackson.databind.exc.InvalidFormatException;

/**
 * 管理者APIに共通する入力エラーのHTTPステータスとJSON形式を検証する。
 *
 * @version 1.0.0
 */
public class BaseRootApiControllerTest {

    /**
     * 数値項目の変換失敗を型にかかわらず同じ入力エラーとして返す。
     *
     * @param type
     *     変換先の数値型
     */
    @ParameterizedTest
    @ValueSource(classes = { BigDecimal.class, Integer.class, Long.class, Double.class })
    void reportsMalformedNumber(Class<?> type) {
        var slack = mock(SlackApiComponent.class);
        var controller =
                new DashboardUserEditApiController(null, slack, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(null)));
        var cause = mock(InvalidFormatException.class);
        doReturn(type).when(cause).getTargetType();
        var failure = new HttpMessageNotReadableException("invalid", cause,
                mock(HttpInputMessage.class));

        var response = controller.handleHttpMessageNotReadable(failure);
        assertEquals(400, response.getStatusCode().value());
        var body = assertInstanceOf(BaseRootApiResponse.class, response.getBody());
        assertEquals(RootApiResult.FAILURE, body.getRootApiResult());
        assertEquals("number format error. Please use numeric value.",
                body.getErrorList().getFirst().getMessage());
        verify(slack).sendError(ContentType.ROOT, failure);
    }

    /**
     * 日付や数値以外の変換失敗では入力内容を返さない。
     */
    @Test
    void hidesUnsupportedFormatDetails() {
        var slack = mock(SlackApiComponent.class);
        var controller =
                new DashboardUserEditApiController(null, slack, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(null)));
        var cause = mock(InvalidFormatException.class);
        doReturn(Boolean.class).when(cause).getTargetType();
        var failure = new HttpMessageNotReadableException("internal", cause,
                mock(HttpInputMessage.class));

        var response = controller.handleHttpMessageNotReadable(failure);
        assertEquals(500, response.getStatusCode().value());
        var body = assertInstanceOf(BaseRootApiResponse.class, response.getBody());
        assertEquals(RootApiResult.FAILURE, body.getRootApiResult());
        assertEquals("unexpected error.", body.getErrorList().getFirst().getMessage());
        verify(slack).sendError(ContentType.ROOT, failure);
    }

    /**
     * 日付の変換エラーと読み取れないJSONを区別し、内部情報を返さない。
     *
     * @param payload
     *     不正な要求本文
     * @param code
     *     HTTPステータス
     * @param message
     *     公開するエラー文言
     * @throws Exception
     *     HTTP要求の実行に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({
            "'{\"password_expire\":\"invalid\"}',400,date format error. Please use yyyy/MM/dd.",
            "'{',500,unexpected error." })
    void distinguishesMalformedDateFromBrokenJson(String payload, int code,
            String message) throws Exception {
        var dashboardUserService = mock(DashboardUserService.class);
        var slack = mock(SlackApiComponent.class);
        var mvc = MockMvcBuilders
                .standaloneSetup(new DashboardUserEditApiController(null, slack, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(dashboardUserService))))
                .build();

        mvc.perform(put("/api/root/dashboard_user/42").contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().is(code))
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"%s"}]}
                        """.formatted(message), JsonCompareMode.STRICT));
        verifyNoInteractions(dashboardUserService);
        verify(slack).sendError(eq(ContentType.ROOT),
                any(HttpMessageNotReadableException.class));
    }

    /**
     * 日付解析と未定義URLの例外を共通のエラー形式に変換する。
     */
    @Test
    void mapsDateAndRoutingExceptionsToBadRequests() {
        var slack = mock(SlackApiComponent.class);
        var controller =
                new DashboardUserEditApiController(null, slack, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(null)));
        var date = new DateTimeParseException("invalid", "sample", 0);
        var route = new NoHandlerFoundException("GET", "/unknown", new HttpHeaders());

        var invalidDate = controller.handleDateTimeParseException(date);
        var invalidRoute = controller.handleNoHandlerFoundException(route);
        assertEquals(400, invalidDate.getStatusCode().value());
        assertEquals("date format error",
                invalidDate.getBody().getErrorList().getFirst().getMessage());
        assertEquals(400, invalidRoute.getStatusCode().value());
        assertEquals("url is illegal",
                invalidRoute.getBody().getErrorList().getFirst().getMessage());
        verify(slack).sendError(ContentType.ROOT, date);
        verify(slack).sendError(ContentType.ROOT, route);
    }

    /**
     * 本文の必須項目に違反すると検証メッセージの配列で応答する。
     *
     * @throws Exception
     *     検証用リクエストの実行に失敗した場合
     */
    @Test
    void returnsFieldErrorsBeforeCallingUserComponent() throws Exception {
        DashboardUserService dashboardUserService = mock(DashboardUserService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        DashboardUserEditApiController controller =
                new DashboardUserEditApiController(null, slack, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(dashboardUserService)));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(put("/api/root/dashboard_user/42")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[
                          {"message":"mail_address is required"},
                          {"message":"password_expire is required"}
                        ]}
                        """));

        verifyNoInteractions(dashboardUserService);
        verify(slack).sendError(eq(ContentType.ROOT), any(Throwable.class));
    }

    /**
     * パス上のIDを数値に変換できない場合に、該当項目と入力値を返す。
     *
     * @throws Exception
     *     検証用リクエストの実行に失敗した場合
     */
    @Test
    void describesInvalidPathParameterInFailureEnvelope() throws Exception {
        DashboardUserService dashboardUserService = mock(DashboardUserService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        DashboardUserEditApiController controller =
                new DashboardUserEditApiController(null, slack, new DashboardUserEditApiServiceImpl(
                        new DashboardUserEditServiceImpl(dashboardUserService)));
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(put("/api/root/dashboard_user/unknown")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[
                          {"message":"seq_user_id is type error. value=unknown"}
                        ]}
                        """));

        verifyNoInteractions(dashboardUserService);
        verify(slack).sendError(eq(ContentType.ROOT), any(Throwable.class));
        assertEquals("1", RootApiResult.FAILURE.getValue());
    }

    /**
     * 必須クエリパラメーターの欠落を既存の JSON 形式で返し、検索処理を呼び出さないことを確認する。
     *
     * @throws Exception
     *     検証用リクエストの実行に失敗した場合
     */
    @Test
    void reportsMissingQueryParameterBeforeCallingSearchService() throws Exception {
        RootUserNoteInfoSearchService search = mock(RootUserNoteInfoSearchService.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        NoteListApiController controller = instantiateClass(
                getResolvableConstructor(NoteListApiController.class),
                        null, slack,
                        new NoteServiceTestFactory(null, search, null, slack).list());
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(get("/api/root/note"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"seq_login_id is required"}]}
                        """));

        verifyNoInteractions(search);
        verify(slack).sendError(eq(ContentType.ROOT),
                any(MissingServletRequestParameterException.class));
    }

    /** 例外の詳細引数が未設定でも、パラメーター名を使った 400 応答を返すことを確認する。 */
    @Test
    void reportsMissingParameterWithoutDetailArguments() {
        SlackApiComponent slack = mock(SlackApiComponent.class);
        NoteListApiController controller = instantiateClass(
                getResolvableConstructor(NoteListApiController.class),
                        null, slack, null);
        var failure = mock(MissingServletRequestParameterException.class);
        when(failure.getParameterName()).thenReturn("seq_login_id");

        var response = controller.handleMissingServletRequestParameterException(failure);

        assertEquals(400, response.getStatusCode().value());
        var body = response.getBody();
        assertNotNull(body);
        assertEquals(1, body.getErrorList().size());
        assertEquals("seq_login_id is required",
                body.getErrorList().getFirst().getMessage());
        verify(slack).sendError(ContentType.ROOT, failure);
    }
}
