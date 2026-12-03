package jp.co.ha.business.api.slack;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * SlackAPIの接続情報のJSONクラス
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SlackConnectionData {

    /** Botのトークン */
    @JsonProperty("token")
    private String token;
    /** 接続情報リスト */
    @JsonProperty("connections")
    private List<Connection> connectionList;

    /**
     * Botのトークンを返す
     *
     * @return Slack APIへのリクエストの認証に使うトークン
     */
    public String getToken() {
        return token;
    }

    /**
     * Botのトークンを設定する
     *
     * @param token
     *     Botのトークン
     */
    public void setToken(String token) {
        this.token = token;
    }

    /**
     * 接続情報リストを返す
     *
     * @return 送信先の種別ごとにSlackチャンネルを選ぶための設定一覧
     */
    public List<Connection> getConnectionList() {
        return connectionList;
    }

    /**
     * 接続情報リストを設定する
     *
     * @param connectionList
     *     接続情報リスト
     */
    public void setConnectionList(List<Connection> connectionList) {
        this.connectionList = connectionList;
    }

    /**
     * 接続情報
     *
     * @version 1.0.0
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Connection {

        /** コンテンツタイプ */
        @JsonDeserialize(using = ContentTypeDeserializer.class)
        @JsonProperty("content_type")
        private ContentType contentType;
        /** チャンネル名 */
        @JsonProperty("channel_name")
        private String channelName;
        /** チャンネルID */
        @JsonProperty("channel_id")
        private String channelId;

        /**
         * コンテンツタイプを返す
         *
         * @return Slackの送信先を切り替える通知の種別
         */
        public ContentType getContentType() {
            return contentType;
        }

        /**
         * コンテンツタイプを設定する
         *
         * @param contentType
         *     コンテンツタイプ
         */
        public void setContentType(ContentType contentType) {
            this.contentType = contentType;
        }

        /**
         * チャンネル名を返す
         *
         * @return Slackへの送信先チャンネルの名前
         */
        public String getChannelName() {
            return channelName;
        }

        /**
         * チャンネル名を設定する
         *
         * @param channelName
         *     チャンネル名
         */
        public void setChannelName(String channelName) {
            this.channelName = channelName;
        }

        /**
         * チャンネルIDを返す
         * 
         * @return Slackへの送信先を指定するチャンネル識別子
         */
        public String getChannelId() {
            return channelId;
        }

        /**
         * チャンネルIDを設定する
         * 
         * @param channelId
         *     チャンネルID
         */
        public void setChannelId(String channelId) {
            this.channelId = channelId;
        }

    }

    /**
     * {@linkplain ContentType}のDeserializer
     *
     * @version 1.0.0
     */
    public static class ContentTypeDeserializer extends ValueDeserializer<ContentType> {

        @Override
        public ContentType deserialize(JsonParser parser, DeserializationContext ctxt)
                throws JacksonException {
            return ContentType.of(parser.getValueAsString());
        }

    }

}
