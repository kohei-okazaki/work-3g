package jp.co.ha.dashboard.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.dashboard.view.DashboardView;

/**
 * 画面例外ハンドラーの表示メッセージと運用通知を検証する。
 *
 * @version 1.0.0
 */
public class DashboardExceptionHandlerTest {

    /**
     * 画面には定義済みメッセージを表示し、内部詳細を通知へ渡すことを確認する。
     */
    @Test
    void returnsTheErrorViewAndNotifiesSlack() {
        String code = DashboardErrorCode.ILLEGAL_ACCESS_ERROR.getOuterErrorCode();
        var messages = new StaticMessageSource();
        messages.addMessage(code, Locale.getDefault(), "入力を確認してください");
        var slack = mock(SlackApiComponent.class);
        var handler = new DashboardExceptionHandler();
        ReflectionTestUtils.setField(handler, "messageSource", messages);
        ReflectionTestUtils.setField(handler, "slack", slack);
        var request = new MockHttpServletRequest();
        var error = new SystemException(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, "内部の詳細");

        var result = handler.resolveException(request, new MockHttpServletResponse(), null, error);

        assertEquals(DashboardView.ERROR.getName(), result.getViewName());
        assertEquals("入力を確認してください(" + code + ")", request.getAttribute("errorMessage"));
        verify(slack).send(ContentType.DASHBOARD, "(" + code + ")内部の詳細");
        verify(slack).sendError(ContentType.DASHBOARD, error);
    }
}
