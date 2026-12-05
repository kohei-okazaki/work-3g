package jp.co.ha.root.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.MissingServletRequestParameterException;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.db.crud.read.RootUserNoteInfoSearchService;
import jp.co.ha.root.contents.appuser.controller.AppUserEditApiController;
import jp.co.ha.root.contents.note.controller.NoteListApiController;
import jp.co.ha.root.type.RootApiResult;

/**
 * 管理者APIに共通する入力エラーのHTTPステータスとJSON形式を検証する。
 *
 * @version 1.0.0
 */
public class BaseRootApiControllerTest {

    /**
     * 本文の必須項目に違反すると検証メッセージの配列で応答する。
     *
     * @throws Exception
     *     検証用リクエストの実行に失敗した場合
     */
    @Test
    void returnsFieldErrorsBeforeCallingUserComponent() throws Exception {
        UserComponent users = mock(UserComponent.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        AppUserEditApiController controller = new AppUserEditApiController();
        ReflectionTestUtils.setField(controller, "userComponent", users);
        ReflectionTestUtils.setField(controller, "slack", slack);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(put("/api/root/account/42")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[
                          {"message":"mail_address is required"},
                          {"message":"password_expire is required"}
                        ]}
                        """));

        verifyNoInteractions(users);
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
        UserComponent users = mock(UserComponent.class);
        SlackApiComponent slack = mock(SlackApiComponent.class);
        AppUserEditApiController controller = new AppUserEditApiController();
        ReflectionTestUtils.setField(controller, "userComponent", users);
        ReflectionTestUtils.setField(controller, "slack", slack);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(put("/api/root/account/unknown")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[
                          {"message":"seq_user_id is type error. value=unknown"}
                        ]}
                        """));

        verifyNoInteractions(users);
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
        NoteListApiController controller = new NoteListApiController();
        ReflectionTestUtils.setField(controller, "searchService", search);
        ReflectionTestUtils.setField(controller, "slack", slack);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();

        mvc.perform(get("/api/root/note"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"result":"1","errors":[{"message":"seq_login_id is required"}]}
                        """));

        verifyNoInteractions(search);
        verify(slack).sendError(eq(ContentType.ROOT), any(MissingServletRequestParameterException.class));
    }

    /** 例外の詳細引数が未設定でも、パラメーター名を使った 400 応答を返すことを確認する。 */
    @Test
    void reportsMissingParameterWithoutDetailArguments() {
        SlackApiComponent slack = mock(SlackApiComponent.class);
        NoteListApiController controller = new NoteListApiController();
        ReflectionTestUtils.setField(controller, "slack", slack);
        var failure = mock(MissingServletRequestParameterException.class);
        when(failure.getParameterName()).thenReturn("seq_login_id");

        var response = controller.handleMissingServletRequestParameterException(failure);

        assertEquals(400, response.getStatusCode().value());
        var body = response.getBody();
        assertNotNull(body);
        assertEquals(1, body.getErrorList().size());
        assertEquals("seq_login_id is required", body.getErrorList().getFirst().getMessage());
        verify(slack).sendError(ContentType.ROOT, failure);
    }
}
