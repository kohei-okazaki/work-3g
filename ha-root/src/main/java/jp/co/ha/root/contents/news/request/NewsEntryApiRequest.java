package jp.co.ha.root.contents.news.request;

import jakarta.validation.Valid;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.root.base.BaseRootApiRequest;

/**
 * おしらせ情報登録APIリクエストクラス
 *
 * @version 1.0.0
 */
public class NewsEntryApiRequest extends BaseRootApiRequest implements BaseApiRequest {

    /** タイトル */
    @JsonProperty("title")
    @NotBlank(message = "title is required")
    private String title;
    /** お知らせに表示する日付の文字列 */
    @JsonProperty("date")
    @NotBlank(message = "date is required")
    private String date;
    /** 詳細 */
    @JsonProperty("detail")
    @NotBlank(message = "detail is required")
    private String detail;
    /** タグ */
    @Valid
    @JsonProperty("tag")
    @NotNull(message = "tag is required")
    private Tag tag;

    /**
     * タイトルを返す
     *
     * @return タイトル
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
     * お知らせの表示日付を返す。
     *
     * @return お知らせに表示する日付の文字列
     */
    public String getDate() {
        return date;
    }

    /**
     * お知らせの表示日付を設定する。
     *
     * @param date
     *     お知らせに表示する日付の文字列
     */
    public void setDate(String date) {
        this.date = date;
    }

    /**
     * 詳細を返す
     *
     * @return 詳細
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
     * タグを返す
     *
     * @return タグ
     */
    public Tag getTag() {
        return tag;
    }

    /**
     * タグを設定する
     *
     * @param tag
     *     タグ
     */
    public void setTag(Tag tag) {
        this.tag = tag;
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
        @NotBlank(message = "color is required")
        private String color;
        /** お知らせに付けるタグの表示名 */
        @JsonProperty("name")
        @NotBlank(message = "name is required")
        private String name;

        /**
         * 色を返す
         *
         * @return 色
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
         * お知らせに付けるタグの表示名を返す。
         *
         * @return お知らせに付けるタグの表示名
         */
        public String getName() {
            return name;
        }

        /**
         * お知らせに付けるタグの表示名を設定する。
         *
         * @param name
         *     お知らせに付けるタグの表示名
         */
        public void setName(String name) {
            this.name = name;
        }
    }

}
