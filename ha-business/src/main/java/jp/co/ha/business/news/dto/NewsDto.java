package jp.co.ha.business.news.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * お知らせ情報Dto
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class NewsDto {

    /** お知らせ情報ID */
    @JsonProperty("seq_news_info_id")
    private Long seqNewsInfoId;
    /** タイトル */
    @JsonProperty("title")
    private String title;
    /** 日付 */
    @JsonProperty("date")
    private String date;
    /** 詳細 */
    @JsonProperty("detail")
    private String detail;
    /** タグ情報 */
    @JsonProperty("tag")
    private Tag tag;

    /**
     * お知らせ情報IDを返す
     *
     * @return 対象のお知らせレコードを特定するID
     */
    public Long getSeqNewsInfoId() {
        return seqNewsInfoId;
    }

    /**
     * お知らせ情報IDを設定する
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     */
    public void setSeqNewsInfoId(Long seqNewsInfoId) {
        this.seqNewsInfoId = seqNewsInfoId;
    }

    /**
     * タイトルを返す
     *
     * @return お知らせ一覧や詳細に表示する件名
     */
    public String getTitle() {
        return title;
    }

    /**
     * タイトルを設定する
     *
     * @param title
     *     タイトル
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * 日付を返す
     *
     * @return お知らせに表示する日付の文字列
     */
    public String getDate() {
        return date;
    }

    /**
     * 日付を設定する
     *
     * @param date
     *     日付
     */
    public void setDate(String date) {
        this.date = date;
    }

    /**
     * 詳細を返す
     *
     * @return お知らせに表示する本文
     */
    public String getDetail() {
        return detail;
    }

    /**
     * 詳細を設定する
     *
     * @param detail
     *     詳細
     */
    public void setDetail(String detail) {
        this.detail = detail;
    }

    /**
     * タグ情報を返す
     *
     * @return お知らせに表示するタグの名前と色
     */
    public Tag getTag() {
        return copyTag(tag);
    }

    /**
     * タグ情報を設定する
     *
     * @param tag
     *     タグ情報
     */
    public void setTag(Tag tag) {
        this.tag = copyTag(tag);
    }

    /**
     * タグ情報
     *
     * @version 1.0.0
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Tag {

        /** 色 */
        @JsonProperty("color")
        private String color;
        /** 名前 */
        @JsonProperty("name")
        private String name;

        /**
         * 色を返す
         *
         * @return お知らせに表示するタグの色
         */
        public String getColor() {
            return color;
        }

        /**
         * 色を設定する
         *
         * @param color
         *     色
         */
        public void setColor(String color) {
            this.color = color;
        }

        /**
         * 名前を返す
         *
         * @return お知らせのタグに表示する名前
         */
        public String getName() {
            return name;
        }

        /**
         * 名前を設定する
         *
         * @param name
         *     名前
         */
        public void setName(String name) {
            this.name = name;
        }
    }

    /**
     * 呼び出し側による公開内容の書き換えを防ぐためタグを複製する。
     *
     * @param source
     *     元のタグ
     * @return タグの複製。未指定の場合は null
     */
    private static Tag copyTag(Tag source) {
        if (source == null) {
            return null;
        }
        Tag copy = new Tag();
        copy.setColor(source.getColor());
        copy.setName(source.getName());
        return copy;
    }
}
