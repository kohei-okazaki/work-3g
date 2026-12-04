package jp.co.ha.business.api.track.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jp.co.ha.common.type.BaseEnum;

/**
 * Track APIの基底レスポンス情報クラス
 *
 * @version 1.0.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class BaseTrackApiResponse {

    /** 処理結果 */
    private TrackApiResult result;

    /**
     * 処理結果を返す
     *
     * @return APIの成功または失敗を表す結果コード
     */
    public TrackApiResult getResult() {
        return result;
    }

    /**
     * 処理結果を設定する
     *
     * @param result
     *     処理結果
     */
    public void setResult(TrackApiResult result) {
        this.result = result;
    }

    /**
     * 処理結果のEnum
     * 
     * @version 1.0.0
     */
    public static enum TrackApiResult implements BaseEnum {

        /** 成功 */
        SUCCESS("0"),
        /** 失敗 */
        FAILURE("1");

        /** 健康情報蓄積APIの処理結果コード */
        private String value;

        /**
         * 健康情報蓄積APIの結果コードをレスポンスとの照合に使えるよう保持する。
         *
         * @param value
         *     健康情報蓄積APIの処理結果コード
         */
        private TrackApiResult(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 指定された結果コードから健康情報蓄積APIの処理結果を検索する。
         *
         * @param value
         *     検索する結果コード
         * @return 一致する健康情報蓄積APIの処理結果。未定義のコードの場合は {@code null}
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         */
        public static TrackApiResult of(String value) {
            return BaseEnum.of(TrackApiResult.class, value);
        }

    }

}
