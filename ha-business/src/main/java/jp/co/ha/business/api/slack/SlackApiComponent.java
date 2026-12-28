package jp.co.ha.business.api.slack;

import static jp.co.ha.common.aws.AwsSystemsManagerComponent.KEY_SLACK_TOKEN;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_S3_DOWNLOAD_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.FILE_UPLOAD_ERROR;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import jp.co.ha.business.api.slack.SlackConnectionData.Connection;
import jp.co.ha.common.aws.AwsSystemsManagerComponent;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.BaseEnum;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 通知種別に対応するSlackのチャンネルへメッセージ、ファイル、例外の詳細を送信する。
 *
 * @version 1.0.0
 */
@Component
public class SlackApiComponent {

    /** Slack APIの応答と送信失敗を記録するロガー */
    private static final Logger logger = LoggerFactory.getLogger(SlackApiComponent.class);
    /** 各Slack Web APIの送信先URLを組み立てるときの基点 */
    private static final String BASE_SLACK_URL = "https://slack.com/api";
    /** 指定チャンネルへテキストを投稿するSlack Web APIの送信先 */
    private static final String MESSAGE_URL = BASE_SLACK_URL + "/chat.postMessage";
    /** ファイルを転送するための一時URLとファイルIDを取得する送信先 */
    private static final String FILES_GET_UPLOAD_URL_EXTERNAL = BASE_SLACK_URL
            + "/files.getUploadURLExternal";
    /** ファイル転送の完了を通知し、指定チャンネルに共有する送信先 */
    private static final String FILES_COMPLETE_UPLOAD_EXTERNAL = BASE_SLACK_URL
            + "/files.completeUploadExternal";

    /** Slack APIの要求・応答と接続設定に使うJSON変換器 */
    private static final JsonMapper jsonMapper = JsonMapper.builder().build();

    /** Slackの接続情報をParameter Storeから取得するコンポーネント */
    private final AwsSystemsManagerComponent ssm;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param ssm
     *     Slackの接続情報をParameter Storeから取得するコンポーネント
     */
    public SlackApiComponent(AwsSystemsManagerComponent ssm) {
        this.ssm = ssm;
    }

    /**
     * Slackにメッセージを送信する
     *
     * @param contentType
     *     コンテンツタイプ
     * @param message
     *     メッセージ
     * @throws SystemRuntimeException
     *     接続情報の取得、送信先の特定、またはメッセージの通信に失敗した場合
     */
    public void send(ContentType contentType, String message) {

        try {

            SlackConnectionData data = getSlackConnectionData();
            Connection conn = getConnectionByContentType(data, contentType);

            // Slack APIに渡す JSON を作成
            String json = jsonMapper.writeValueAsString(Map.of(
                    "channel", conn.getChannelId(),
                    "text", message));

            Request request = new Request.Builder()
                    .url(MESSAGE_URL)
                    .addHeader("Authorization", "Bearer " + data.getToken())
                    .addHeader("Content-type", "application/json; charset=utf-8")
                    .post(RequestBody.create(json, MediaType.get("application/json")))
                    .build();

            try (Response response = new OkHttpClient().newCall(request).execute()) {
                String responseBody = response.body().string();
                logger.debug("Slack API response: %s".formatted(responseBody));

                if (!response.isSuccessful()) {
                    logger.warn("Slack送信に失敗しました。code=%s".formatted(response.code()));
                }
            }
        } catch (IOException e) {
            throw new SystemRuntimeException(e);
        }

    }

    /**
     * 例外のスタックトレースをUTF-8のファイルにしてSlackへ送信する。
     *
     * @param contentType
     *     コンテンツタイプ
     * @param t
     *     通知する例外
     * @throws SystemRuntimeException
     *     送信先の取得またはファイル共有に失敗した場合
     * @see #sendFile(ContentType, byte[], String, String)
     */
    public void sendError(ContentType contentType, Throwable t) {

        // スタックトレースを文字列化
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        String stackTrace = sw.toString();

        // バイト配列に変換
        byte[] fileData = stackTrace.getBytes(StandardCharsets.UTF_8);

        // ファイル名とタイトル
        String fileName = "stacktrace";
        String title = fileName;

        sendFile(contentType, fileData, fileName, title);
    }

    /**
     * Slackにファイルを送信する
     *
     * @param contentType
     *     コンテンツタイプ
     * @param file
     *     ファイル
     * @param title
     *     チャンネルに表示するファイルタイトル
     * @throws SystemRuntimeException
     *     ファイルの読み込み、送信先の取得、またはファイル共有に失敗した場合
     * @see #sendFile(ContentType, byte[], String, String)
     */
    public void sendFile(ContentType contentType, File file, String title) {
        try {
            sendFile(contentType, Files.readAllBytes(file.toPath()), file.getName(),
                    title);
        } catch (IOException e) {
            throw new SystemRuntimeException(e);
        }
    }

    /**
     * Slackにファイルを送信する
     *
     * @param contentType
     *     コンテンツタイプ
     * @param file
     *     ファイル
     * @param title
     *     件名
     * @param initialComment
     *     ファイルと一緒に投稿するコメント
     * @throws SystemRuntimeException
     *     ファイルの読み込み、送信先の取得、またはファイル共有に失敗した場合
     * @see #sendFile(ContentType, byte[], String, String, String)
     */
    public void sendFile(ContentType contentType, File file, String title,
            String initialComment) {
        try {
            sendFile(contentType, Files.readAllBytes(file.toPath()), file.getName(),
                    title, initialComment);
        } catch (IOException e) {
            throw new SystemRuntimeException(e);
        }
    }

    /**
     * Slackにファイルを送信する
     *
     * @param contentType
     *     コンテンツタイプ
     * @param fileData
     *     ファイルデータ
     * @param fileName
     *     ファイル名
     * @param title
     *     チャンネルに表示するファイルタイトル
     * @throws SystemRuntimeException
     *     送信先の取得またはファイル共有に失敗した場合
     * @see #sendFile(ContentType, byte[], String, String, String)
     */
    public void sendFile(ContentType contentType, byte[] fileData, String fileName,
            String title) {
        sendFile(contentType, fileData, fileName, title, "");
    }

    /**
     * Slackにファイルを送信する
     *
     * @param contentType
     *     コンテンツタイプ
     * @param fileData
     *     ファイルデータ
     * @param fileName
     *     ファイル名
     * @param title
     *     件名
     * @param initialComment
     *     ファイルと一緒に投稿するコメント
     * @throws SystemRuntimeException
     *     送信先の取得、アップロードURLの取得、ファイル転送、またはファイル共有に失敗した場合
     */
    public void sendFile(ContentType contentType, byte[] fileData, String fileName,
            String title, String initialComment) {

        try {
            SlackConnectionData data = getSlackConnectionData();
            Connection conn = getConnectionByContentType(data, contentType);
            OkHttpClient client = new OkHttpClient();

            // 1) 一時アップロードURLを取得
            RequestBody urlReq = new okhttp3.FormBody.Builder()
                    .add("filename", fileName)
                    .add("length", String.valueOf(fileData.length))
                    .build();

            Request getUrl = new Request.Builder()
                    .url(FILES_GET_UPLOAD_URL_EXTERNAL)
                    .addHeader("Authorization", "Bearer " + data.getToken())
                    .post(urlReq)
                    .build();

            String uploadUrl;
            String fileId;
            try (Response res = client.newCall(getUrl).execute()) {
                String body = res.body().string();
                logger.debug("getUploadURLExternal: %s".formatted(body));
                JsonNode json = jsonMapper.readTree(body);
                if (!json.path("ok").asBoolean()) {
                    throw new SystemRuntimeException(FILE_UPLOAD_ERROR,
                            "getUploadURLExternal failed: %s"
                                    .formatted(json.path("error").asString()));
                }
                uploadUrl = json.path("upload_url").asString();
                fileId = json.path("file_id").asString();
            }

            // 2) 取得したURLにファイル本体をPOST（トークン不要）
            RequestBody fileBody = RequestBody.create(fileData,
                    MediaType.parse("application/octet-stream"));
            Request putFile = new Request.Builder()
                    .url(uploadUrl)
                    .post(fileBody)
                    .addHeader("Content-Length", String.valueOf(fileData.length))
                    .build();

            try (Response res = client.newCall(putFile).execute()) {
                if (!res.isSuccessful()) {
                    throw new SystemRuntimeException(FILE_UPLOAD_ERROR,
                            "upload to external URL failed: HTTP " + res.code());
                }
            }

            // 3) アップロード完了をSlackに通知（ここで共有先を指定）
            String completeJson = jsonMapper.writeValueAsString(Map.of(
                    "channel_id", conn.getChannelId(),
                    "initial_comment", initialComment, // 任意
                    "files", List.of(Map.of(
                            "id", fileId,
                            "title", title))));

            Request completeReq = new Request.Builder()
                    .url(FILES_COMPLETE_UPLOAD_EXTERNAL)
                    .addHeader("Authorization", "Bearer " + data.getToken())
                    .addHeader("Content-type", "application/json; charset=utf-8")
                    .post(RequestBody.create(completeJson,
                            MediaType.get("application/json")))
                    .build();

            try (Response res = client.newCall(completeReq).execute()) {
                String body = res.body().string();
                logger.debug("completeUploadExternal: %s".formatted(body));
                JsonNode json = jsonMapper.readTree(body);
                if (!json.path("ok").asBoolean()) {
                    throw new SystemRuntimeException(FILE_UPLOAD_ERROR,
                            "completeUploadExternal failed: %s"
                                    .formatted(json.path("error").asString()));
                }
            }

        } catch (IOException e) {
            throw new SystemRuntimeException(e);
        }
    }

    /**
     * Parameter Storeに保存されているSlackの接続設定を読み込む。
     *
     * @return Slack接続情報
     * @throws SystemRuntimeException
     *     接続設定の取得またはJSONの読み込みに失敗した場合
     */
    private SlackConnectionData getSlackConnectionData() {

        try {
            return jsonMapper.readValue(ssm.getValue(KEY_SLACK_TOKEN),
                    SlackConnectionData.class);
        } catch (Exception e) {
            throw new SystemRuntimeException(e);
        }
    }

    /**
     * 指定したコンテンツタイプから対応するSlack接続情報を取得する
     *
     * @param data
     *     SlackAPIの接続情報
     * @param contentType
     *     コンテンツタイプ
     * @return Slack接続情報
     * @throws SystemRuntimeException
     *     指定された通知種別が接続設定に存在しない場合
     */
    private Connection getConnectionByContentType(SlackConnectionData data,
            ContentType contentType) {

        return data.getConnectionList().stream()
                .filter(e -> e.getContentType() == contentType)
                .findFirst()
                .orElseThrow(() -> new SystemRuntimeException(AWS_S3_DOWNLOAD_ERROR,
                        "jsonに対象のコンテンツタイプが存在しません. contentType="
                                .formatted(contentType.getValue())));
    }

    /**
     * コンテンツタイプの列挙体
     * <ul>
     * <li>DASHBOARD：健康管理ダッシュボード</li>
     * <li>API：健康管理API</li>
     * <li>BATCH：健康管理バッチ</li>
     * <li>ROOT：管理者用サイト</li>
     * </ul>
     *
     * @version 1.0.0
     */
    public static enum ContentType implements BaseEnum {

        /** DASHBOARD：健康管理ダッシュボード */
        DASHBOARD("dashboard"),
        /** API：健康管理API */
        API("api"),
        /** BATCH：健康管理バッチ */
        BATCH("batch"),
        /** ROOT：管理者用サイト */
        ROOT("root");

        /** 接続設定上のSlack通知先の識別値 */
        private String value;

        /**
         * 接続設定からSlackの通知先を選ぶための識別値を保持する。
         *
         * @param value
         *     接続設定上のSlack通知先の識別値
         */
        private ContentType(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された送信先の識別値からSlackの送信先種別を検索する。
         *
         * @param value
         *     検索する送信先の識別値
         * @return 一致するSlackの送信先種別。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static ContentType of(String value) {
            return BaseEnum.of(ContentType.class, value);
        }
    }
}
