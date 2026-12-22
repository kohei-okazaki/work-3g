package jp.co.ha.root.contents.top.response;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jp.co.ha.common.web.form.BaseApiResponse;
import jp.co.ha.common.web.form.JsonEntity;
import jp.co.ha.root.base.BaseRootApiResponse;

/**
 * Top情報取得APIレスポンスクラス
 *
 * @version 1.0.0
 */
public class TopApiResponse extends BaseRootApiResponse implements BaseApiResponse {

    /** 健康情報登録グラフ情報リスト */
    @JsonProperty("health_info_reg_graph_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<RegGraph> healthInfoRegGraphList;
    /** 一般利用者登録グラフ情報リスト */
    @JsonProperty("user_reg_graph_list")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<RegGraph> dashboardUserRegGraphList;

    /**
     * 健康情報登録グラフ情報リストを返す
     *
     * @return 健康情報登録グラフ情報リスト
     */
    public List<RegGraph> getHealthInfoRegGraphList() {
        return healthInfoRegGraphList;
    }

    /**
     * 健康情報登録グラフ情報リストを設定する
     *
     * @param healthInfoRegGraphList
     *     健康情報登録グラフ情報リスト
     */
    public void setHealthInfoRegGraphList(List<RegGraph> healthInfoRegGraphList) {
        this.healthInfoRegGraphList = healthInfoRegGraphList;
    }

    /**
     * 一般利用者登録グラフ情報リストを返す
     *
     * @return 一般利用者登録グラフ情報リスト
     */
    public List<RegGraph> getDashboardUserRegGraphList() {
        return dashboardUserRegGraphList == null ? null : new ArrayList<>(dashboardUserRegGraphList);
    }

    /**
     * 一般利用者登録グラフ情報リストを設定する
     *
     * @param dashboardUserRegGraphList
     *     一般利用者登録グラフ情報リスト
     */
    public void setDashboardUserRegGraphList(List<RegGraph> dashboardUserRegGraphList) {
        this.dashboardUserRegGraphList = dashboardUserRegGraphList == null ? null : new ArrayList<>(dashboardUserRegGraphList);
    }

    /**
     * 登録グラフ情報
     *
     * @version 1.0.0
     */
    public static class RegGraph extends JsonEntity {

        /** 登録件数 */
        @JsonProperty("count")
        private Integer count;
        /** 登録日 */
        @JsonProperty("date")
        @JsonFormat(pattern = "yyyy/MM/dd", timezone = "Asia/Tokyo")
        private LocalDate date;

        /**
         * 登録件数を返す
         *
         * @return 登録件数
         */
        public Integer getCount() {
            return count;
        }

        /**
         * 登録件数を設定する
         *
         * @param count
         *     登録件数
         */
        public void setCount(Integer count) {
            this.count = count;
        }

        /**
         * 登録日を返す
         *
         * @return 登録日
         */
        public LocalDate getDate() {
            return date;
        }

        /**
         * 登録日を設定する
         *
         * @param date
         *     登録日
         */
        public void setDate(LocalDate date) {
            this.date = date;
        }

    }
}
