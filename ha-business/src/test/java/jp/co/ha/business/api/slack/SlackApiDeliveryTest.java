package jp.co.ha.business.api.slack;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;

import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemRuntimeException;
import okhttp3.Call;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * SlackのHTTP通信を遮断し、通知先・認証情報・ファイル転送手順を検証する。
 *
 * @version 1.0.0
 */
public class SlackApiDeliveryTest {

    /** アップロード先の発行に成功した場合の応答 */
    private static final String UPLOAD = """
            {"ok":true,"upload_url":"https://upload.example.test/file","file_id":"F123"}
            """;
    /** Slack側が処理を拒否した場合の応答 */
    private static final String REJECTED = """
            {"ok":false,"error":"rejected"}
            """;
    /** HTTP送信直前のリクエスト */
    private List<Request> requests;
    /** 通知設定の取得先 */
    private AwsSystemsManagerComponent settings;
    /** 通知処理の検証対象 */
    private SlackApiComponent slack;

    /**
     * 複数の通知先を持つテスト用設定を返す。
     *
     * @throws BaseException
     *     設定取得の準備に失敗した場合
     */
    @BeforeEach
    void configureChannels() throws BaseException {
        requests = new ArrayList<>();
        settings = mock(AwsSystemsManagerComponent.class);
        slack = new SlackApiComponent(settings);
        when(settings.getValue(AwsSystemsManagerComponent.KEY_SLACK_TOKEN)).thenReturn("""
                {"token":"test-token","connections":[
                {"content_type":"batch","channel_id":"batch-channel"},
                {"content_type":"api","channel_id":"api-channel"}]}
                """);
    }

    /**
     * 通知種別に合うチャネルと本文を送り、HTTPエラー時も重複送信しない。
     *
     * @param status
     *     通知APIの応答ステータス
     * @throws IOException
     *     リクエストの読み取りに失敗した場合
     */
    @ParameterizedTest
    @ValueSource(ints = {200, 503})
    void postsMessageOnceToSelectedChannel(int status) throws IOException {
        String message = "通知\n\"引用\"";
        try (var clients = intercept(status, status == 200 ? "{\"ok\":true}" : REJECTED)) {
            slack.send(ContentType.API, message);
            assertEquals(1, clients.constructed().size());
        }
        assertEquals(1, requests.size());
        var request = requests.getFirst();
        assertEquals("POST", request.method());
        assertEquals("https://slack.com/api/chat.postMessage", request.url().toString());
        assertEquals("Bearer test-token", request.header("Authorization"));
        var json = jsonBody(request);
        assertEquals("api-channel", json.path("channel").asString());
        assertEquals(message, json.path("text").asString());
    }

    /**
     * ファイル名・バイト数・発行IDを引き継ぎ、外部アップロード先には認証ヘッダーを渡さない。
     *
     * @param directory
     *     添付ファイルの作成先
     * @throws IOException
     *     ファイルまたは送信内容を読み書きできない場合
     */
    @Test
    void uploadsBytesWithoutForwardingBearerToken(@TempDir Path directory) throws IOException {
        var file = Files.writeString(directory.resolve("report.txt"), "集計結果");
        byte[] bytes = Files.readAllBytes(file);
        try (var clients = intercept(200, UPLOAD, "", "{\"ok\":true}")) {
            slack.sendFile(ContentType.BATCH, file.toFile(), "集計", "完了");
            assertEquals(1, clients.constructed().size());
        }

        assertEquals(3, requests.size());
        var start = requests.getFirst();
        assertEquals("https://slack.com/api/files.getUploadURLExternal", start.url().toString());
        assertEquals("Bearer test-token", start.header("Authorization"));
        var form = assertInstanceOf(FormBody.class, start.body());
        assertEquals("filename", form.name(0));
        assertEquals("report.txt", form.value(0));
        assertEquals("length", form.name(1));
        assertEquals(String.valueOf(bytes.length), form.value(1));

        var upload = requests.get(1);
        assertEquals("https://upload.example.test/file", upload.url().toString());
        assertNull(upload.header("Authorization"));
        assertEquals(String.valueOf(bytes.length), upload.header("Content-Length"));
        assertArrayEquals(bytes, body(upload).readByteArray());

        var finish = requests.getLast();
        assertEquals("https://slack.com/api/files.completeUploadExternal", finish.url().toString());
        assertEquals("Bearer test-token", finish.header("Authorization"));
        var json = jsonBody(finish);
        assertEquals("batch-channel", json.path("channel_id").asString());
        assertEquals("完了", json.path("initial_comment").asString());
        assertEquals("F123", json.at("/files/0/id").asString());
        assertEquals("集計", json.at("/files/0/title").asString());
    }

    /**
     * 例外通知はスタックトレースを添付し、初期コメントに例外情報を入れない。
     *
     * @throws IOException
     *     送信内容を読み取れない場合
     */
    @Test
    void sendsExceptionAsAttachment() throws IOException {
        try (var clients = intercept(200, UPLOAD, "", "{\"ok\":true}")) {
            slack.sendError(ContentType.API, new IllegalStateException("synthetic failure"));
            assertEquals(1, clients.constructed().size());
        }
        assertTrue(body(requests.get(1)).readUtf8().contains("IllegalStateException: synthetic failure"));
        var json = jsonBody(requests.getLast());
        assertEquals("", json.path("initial_comment").asString());
        assertEquals("stacktrace", json.at("/files/0/title").asString());
    }

    /**
     * URL発行拒否・転送失敗・完了拒否の各段階で失敗を通知し、後続APIを呼ばない。
     *
     * @param stage
     *     失敗させる通信の順番
     */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void stopsAtFirstFailedUploadStep(int stage) {
        String[] responses = switch (stage) {
        case 1 -> new String[] {REJECTED};
        case 2 -> new String[] {UPLOAD, ""};
        default -> new String[] {UPLOAD, "", REJECTED};
        };
        try (var clients = intercept(stage == 2 ? 503 : 200, responses)) {
            var error = assertThrows(SystemRuntimeException.class,
                    () -> slack.sendFile(ContentType.API, new byte[] {1}, "test.txt", "test"));
            assertEquals(CommonErrorCode.FILE_UPLOAD_ERROR, error.getErrorCode());
            assertEquals(1, clients.constructed().size());
            assertEquals(stage, requests.size());
        }
    }

    /**
     * メッセージとファイルで通信例外の原因を保持し、後続の送信を行わない。
     *
     * @param file
     *     添付ファイルの送信を試す場合はtrue
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesCommunicationFailure(boolean file) {
        var failure = new IOException("connection closed");
        var call = mock(Call.class);
        try (var clients = mockConstruction(OkHttpClient.class, (client, context) -> {
            when(client.newCall(any())).thenReturn(call);
            when(call.execute()).thenThrow(failure);
        })) {
            var error = assertThrows(SystemRuntimeException.class, () -> {
                if (file) {
                    slack.sendFile(ContentType.API, new byte[] {1}, "test.txt", "test");
                } else {
                    slack.send(ContentType.API, "test");
                }
            });
            assertSame(failure, error.getCause());
            verify(clients.constructed().getFirst()).newCall(any());
        }
    }

    /**
     * 添付ファイルが存在しなければ接続設定を取得しない。
     *
     * @param directory
     *     空の一時ディレクトリ
     */
    @Test
    void rejectsMissingFileBeforeAccessingSettings(@TempDir Path directory) {
        var file = directory.resolve("missing").toFile();
        assertThrows(SystemRuntimeException.class, () -> slack.sendFile(ContentType.API, file, "test"));
        assertThrows(SystemRuntimeException.class, () -> slack.sendFile(ContentType.API, file, "test", "comment"));
        verifyNoInteractions(settings);
    }

    /**
     * 設定を読み取れなければHTTPクライアントを作成しない。
     *
     * @throws BaseException
     *     設定取得の準備に失敗した場合
     */
    @Test
    void rejectsMalformedSettingsBeforeHttp() throws BaseException {
        when(settings.getValue(AwsSystemsManagerComponent.KEY_SLACK_TOKEN)).thenReturn("{");
        try (var clients = mockConstruction(OkHttpClient.class)) {
            assertThrows(SystemRuntimeException.class, () -> slack.send(ContentType.API, "test"));
            assertTrue(clients.constructed().isEmpty());
        }
    }

    /**
     * コンポーネント内で生成されるクライアントを置き換え、順番に固定応答を返す。
     *
     * @param lastStatus
     *     最終応答のステータス
     * @param responses
     *     各通信の応答本文
     * @return テスト終了時に閉じるモックのスコープ
     */
    private MockedConstruction<OkHttpClient> intercept(int lastStatus, String... responses) {
        return mockConstruction(OkHttpClient.class, (client, context) ->
                when(client.newCall(any())).thenAnswer(invocation -> {
                    Request request = invocation.getArgument(0);
                    requests.add(request);
                    int status = requests.size() == responses.length ? lastStatus : 200;
                    var response = new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                            .code(status).message("test")
                            .body(ResponseBody.create(responses[requests.size() - 1], null)).build();
                    var call = mock(Call.class);
                    when(call.execute()).thenReturn(response);
                    return call;
                }));
    }

    /**
     * 送信内容を通信せずに読み出す。
     *
     * @param request
     *     送信前のリクエスト
     * @return 本文のバッファー
     * @throws IOException
     *     本文を書き出せない場合
     */
    private Buffer body(Request request) throws IOException {
        var buffer = new Buffer();
        request.body().writeTo(buffer);
        return buffer;
    }

    /**
     * 通知内容を項目ごとに比較するためJSONに復元する。
     *
     * @param request
     *     送信前のリクエスト
     * @return 通知のJSON
     * @throws IOException
     *     本文を読み取れない場合
     */
    private JsonNode jsonBody(Request request) throws IOException {
        return JsonMapper.builder().build().readTree(body(request).readUtf8());
    }
}
