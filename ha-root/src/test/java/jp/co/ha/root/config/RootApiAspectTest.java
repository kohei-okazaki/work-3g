package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import jp.co.ha.root.contents.note.request.NoteListApiRequest;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.contents.user.request.UserEntryApiRequest;

/**
 * APIログによるパスワードのマスクと、コントローラーの結果および例外の伝達を検証する。
 *
 * @version 1.0.0
 */
@ExtendWith(OutputCaptureExtension.class)
public class RootApiAspectTest {

    /**
     * 管理者作成時のログでパスワードと確認用パスワードが固定文字列に置き換わることを確認する。
     *
     * @param output
     *     テスト中に捕捉されたコンソール出力
     * @throws Throwable
     *     モックしたコントローラーの呼び出しに失敗した場合
     */
    @Test
    void masksPasswordsInUserEntryLog(CapturedOutput output) throws Throwable {
        String password = "test-entry-password";
        String confirmation = "test-entry-confirmation";
        UserEntryApiRequest request = new UserEntryApiRequest();
        request.setPassword(password);
        request.setConfPassword(confirmation);
        ProceedingJoinPoint invocation = mock(ProceedingJoinPoint.class);
        when(invocation.getArgs()).thenReturn(new Object[] { request });

        new RootApiAspect().outApiLog(invocation);

        String log = output.getAll();
        assertFalse(log.contains(password), "作成時のパスワードがログに含まれています");
        assertFalse(log.contains(confirmation), "作成時の確認用パスワードがログに含まれています");
        assertTrue(log.contains("password=****"));
        assertTrue(log.contains("confPassword=****"));
    }

    /**
     * 管理者編集時のログでパスワードが固定文字列に置き換わることを確認する。
     *
     * @param output
     *     テスト中に捕捉されたコンソール出力
     * @throws Throwable
     *     モックしたコントローラーの呼び出しに失敗した場合
     */
    @Test
    void masksPasswordInUserEditLog(CapturedOutput output) throws Throwable {
        String password = "test-edit-password";
        UserEditApiRequest request = new UserEditApiRequest();
        request.setPassword(password);
        ProceedingJoinPoint invocation = mock(ProceedingJoinPoint.class);
        when(invocation.getArgs()).thenReturn(new Object[] { 1L, request });

        new RootApiAspect().outApiLog(invocation);

        String log = output.getAll();
        assertFalse(log.contains(password), "編集時のパスワードがログに含まれています");
        assertTrue(log.contains("password=****"));
    }

    /**
     * 入出力のログ処理を経てもAPIの戻り値を保持することを確認する。
     *
     * @throws Throwable
     *     モックしたコントローラー処理に失敗した場合
     */
    @Test
    void preservesControllerResponse() throws Throwable {
        ProceedingJoinPoint invocation = mock(ProceedingJoinPoint.class);
        NoteListApiResponse response = new NoteListApiResponse();
        when(invocation.getArgs()).thenReturn(new Object[] { new NoteListApiRequest(), 1 });
        when(invocation.proceed()).thenReturn(response);

        assertSame(response, new RootApiAspect().outApiLog(invocation));
        verify(invocation).proceed();
    }

    /**
     * コントローラーが投げた例外を同一インスタンスのまま伝えることを確認する。
     *
     * @throws Throwable
     *     モックしたコントローラー処理の設定に失敗した場合
     */
    @Test
    void preservesControllerException() throws Throwable {
        ProceedingJoinPoint invocation = mock(ProceedingJoinPoint.class);
        when(invocation.getArgs()).thenReturn(new Object[0]);
        IllegalStateException failure = new IllegalStateException("failed");
        when(invocation.proceed()).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> new RootApiAspect().outApiLog(invocation)));
    }
}
