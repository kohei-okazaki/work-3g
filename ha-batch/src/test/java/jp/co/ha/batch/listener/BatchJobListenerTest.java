package jp.co.ha.batch.listener;

import static jp.co.ha.business.api.slack.SlackApiComponent.ContentType.*;
import static jp.co.ha.common.exception.CommonErrorCode.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.exception.BusinessException;

/**
 * ジョブの終了状態と例外種別に応じた通知を検証する。
 *
 * @version 1.0.0
 */
public class BatchJobListenerTest {

    /** 通知の宛先と本文を記録する。 */
    private SlackApiComponent slack;
    /** エラーコードに対応するメッセージを提供する。 */
    private MessageSource messages;
    /** 通知先を分離したリスナー。 */
    private BatchJobListener listener;
    /** 日付指定のジョブ実行情報。 */
    private JobExecution job;

    /** テストごとに通知先とジョブ実行状態を初期化する。 */
    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        slack = mock();
        messages = mock();
        listener = new BatchJobListener(slack, messages);
        job = new JobExecution(2L, new JobInstance(1L, "daily"),
                new JobParametersBuilder().addString("d", "20240229").toJobParameters());
    }

    /**
     * 正常終了時は実行情報だけを一度通知する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void completed() throws Exception {
        listener.beforeJob(job);
        assertEquals(BatchStatus.STARTING, job.getStatus());
        verifyNoInteractions(slack);
        job.setStatus(BatchStatus.COMPLETED);
        listener.afterJob(job);
        verify(slack).send(BATCH, "id=2, name=daily, status=COMPLETED");
        verifyNoMoreInteractions(slack);
        verifyNoInteractions(messages);
    }

    /** 定期実行では成功通知とインフラ側の障害通知に重なる通知を行わない。 */
    @Test
    void delegatesScheduledFailuresToTaskMonitoring() {
        var params = new JobParametersBuilder().addString("scheduledTime", "2027-01-01T00:00:00Z").toJobParameters();
        var scheduled = new JobExecution(3L, new JobInstance(2L, "awsSqsImportBatchJob"), params);
        scheduled.setStatus(BatchStatus.COMPLETED);
        listener.afterJob(scheduled);
        scheduled.setStatus(BatchStatus.FAILED);
        scheduled.addFailureException(new IllegalStateException("test"));
        listener.afterJob(scheduled);
        verifyNoInteractions(slack, messages);
    }

    /**
     * 業務例外のコードを保持し、その他の例外は予期しないエラーとして通知する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void failed() throws Exception {
        var business = new BusinessException(DB_NO_DATA, "missing");
        var unexpected = new IllegalStateException("test");
        job.setStatus(BatchStatus.FAILED);
        job.addFailureException(business);
        job.addFailureException(unexpected);
        var locale = LocaleContextHolder.getLocale();
        when(messages.getMessage(DB_NO_DATA.getOuterErrorCode(), null, locale))
                .thenReturn("未登録");
        when(messages.getMessage(UNEXPECTED_ERROR.getOuterErrorCode(), null, locale))
                .thenReturn("異常");
        listener.afterJob(job);
        verify(slack).sendError(BATCH, business);
        verify(slack).sendError(BATCH, unexpected);
        verify(slack, atLeastOnce()).send(eq(BATCH),
                contains("未登録(" + DB_NO_DATA.getOuterErrorCode() + ")"));
        verify(slack, atLeastOnce()).send(eq(BATCH),
                contains("異常(" + UNEXPECTED_ERROR.getOuterErrorCode() + ")"));
    }
}
