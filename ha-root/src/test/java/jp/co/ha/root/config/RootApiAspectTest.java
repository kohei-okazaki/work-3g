package jp.co.ha.root.config;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

import jp.co.ha.root.contents.note.request.NoteListApiRequest;
import jp.co.ha.root.contents.note.response.NoteListApiResponse;

/**
 * APIログ出力の前後でコントローラーの結果と例外が呼び出し元へ伝わることを検証する。
 *
 * @version 1.0.0
 */
public class RootApiAspectTest {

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
