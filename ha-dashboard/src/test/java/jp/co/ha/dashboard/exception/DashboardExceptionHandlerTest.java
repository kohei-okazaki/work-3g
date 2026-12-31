package jp.co.ha.dashboard.exception;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.workout.WorkoutException;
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
        var handler = new DashboardExceptionHandler(messages, slack);
        var request = new MockHttpServletRequest();
        var error = new SystemException(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, "内部の詳細");

        var result = handler.resolveException(request, new MockHttpServletResponse(),
                null, error);

        assertEquals(DashboardView.ERROR.getName(), result.getViewName());
        assertEquals("入力を確認してください(" + code + ")", request.getAttribute("errorMessage"));
        verify(slack).send(ContentType.DASHBOARD, "(" + code + ")内部の詳細");
        verify(slack).sendError(ContentType.DASHBOARD, error);
    }

    /**
     * 共通処理に届いた非検査例外は、画面には定義文言を返し、詳細を ERROR で記録する。
     *
     * @param output
     *     テスト中のログ出力
     */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void retainsRuntimeErrorDetailsAndLogLevel(CapturedOutput output) {
        var messages = new StaticMessageSource();
        messages.addMessage("CW0017", Locale.getDefault(), "入力を確認してください");
        var slack = mock(SlackApiComponent.class);
        var request = new MockHttpServletRequest();
        var failure = new WorkoutException("種目を選んでください。");
        var handler = new DashboardExceptionHandler(messages, slack);

        var result = handler.resolveException(request, new MockHttpServletResponse(), null, failure);

        assertEquals(DashboardView.ERROR.getName(), result.getViewName());
        assertEquals("入力を確認してください(CW0017)", request.getAttribute("errorMessage"));
        String detail = "(CW0017)種目を選んでください。";
        verify(slack).send(ContentType.DASHBOARD, detail);
        verify(slack).sendError(ContentType.DASHBOARD, failure);
        assertTrue(output.getAll().lines().anyMatch(line -> line.contains("ERROR") && line.contains(detail)));
    }
}
