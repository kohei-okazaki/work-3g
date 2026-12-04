package jp.co.ha.business.api.slack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemRuntimeException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Slack通知の接続設定の読み込みと、通知先が未定義の場合のエラーを検証する。
 *
 * @version 1.0.0
 */
public class SlackApiComponentTest {

    /**
     * 接続設定がSlackのチャネル情報と通知種別を読み取ることを検証する。
     */
    @Test
    void mapsSlackChannelSettingsAndLowercaseContentType() {
        var settings = JsonMapper.builder().build().readValue("""
                {"token":"test-token","connections":[{"content_type":"batch",
                "channel_name":"batch-logs","channel_id":"test-channel","future_field":"ignored"}]}
                """, SlackConnectionData.class);

        assertEquals("test-token", settings.getToken());
        var channel = settings.getConnectionList().getFirst();
        assertEquals(ContentType.BATCH, channel.getContentType());
        assertEquals("batch-logs", channel.getChannelName());
        assertEquals("test-channel", channel.getChannelId());
    }

    /**
     * パラメータストアに要求した種別の通知先がなければ、HTTP通信前に失敗することを検証する。
     *
     * @throws BaseException
     *     パラメータストアのモックを設定できなかった場合
     */
    @Test
    void rejectsAnUnconfiguredSlackDestination() throws BaseException {
        var ssm = mock(AwsSystemsManagerComponent.class);
        when(ssm.getValue(AwsSystemsManagerComponent.KEY_SLACK_TOKEN))
                .thenReturn("""
                        {"token":"test-token","connections":[]}
                        """);
        var slack = new SlackApiComponent();
        ReflectionTestUtils.setField(slack, "ssm", ssm);

        var error = assertThrows(SystemRuntimeException.class, () -> slack.send(ContentType.API, "hello"));

        verify(ssm).getValue(AwsSystemsManagerComponent.KEY_SLACK_TOKEN);
        assertEquals(CommonErrorCode.AWS_S3_DOWNLOAD_ERROR, error.getErrorCode());
    }
}
