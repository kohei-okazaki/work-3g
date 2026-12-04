package jp.co.ha.root.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.root.contents.appuser.controller.AppUserEditApiController;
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
}
