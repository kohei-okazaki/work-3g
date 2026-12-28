package jp.co.ha.dashboard.healthinfo.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jp.co.ha.common.util.DateTimeUtil.DateFormatType;
import jp.co.ha.common.util.DateTimeUtil;

/**
 * 健康情報グラフ描画モデル
 *
 * @version 1.0.0
 */
public class HealthInfoGraphModel {

    /** 健康情報作成日時リスト */
    private List<String> healthInfoRegDateList = new ArrayList<>();
    /** 体重リスト */
    private List<BigDecimal> weightList = new ArrayList<>();
    /** BMIリスト */
    private List<BigDecimal> bmiList = new ArrayList<>();
    /** 標準体重リスト */
    private List<BigDecimal> standardWeightList = new ArrayList<>();
    /** 欠測を含む記録順の体組成指標 */
    private List<Map<String, BigDecimal>> composition = new ArrayList<>();

    /**
     * 健康情報作成日時リストを返す
     *
     * @return グラフの横軸に表示する健康情報の登録日時の一覧
     */
    public List<String> getHealthInfoRegDateList() {
        return new ArrayList<>(healthInfoRegDateList);
    }

    /**
     * 体重リストを返す
     *
     * @return グラフ描画用に登録日時の系列と同じ順序で保持する計測体重
     */
    public List<BigDecimal> getWeightList() {
        return new ArrayList<>(weightList);
    }

    /**
     * BMIリストを返す
     *
     * @return グラフ描画用に登録日時の系列と同じ順序で保持する体格指数（BMI）
     */
    public List<BigDecimal> getBmiList() {
        return new ArrayList<>(bmiList);
    }

    /**
     * 標準体重リストを返す
     *
     * @return グラフ描画用に登録日時の系列と同じ順序で保持する標準体重
     */
    public List<BigDecimal> getStandardWeightList() {
        return new ArrayList<>(standardWeightList);
    }

    /**
     * 健康情報作成日時を追加する
     *
     * @param healthInfoRegDate
     *     健康情報作成日時リスト
     */
    public void addHealthInfoRegDate(String healthInfoRegDate) {
        this.healthInfoRegDateList.add(healthInfoRegDate);
    }

    /**
     * 健康情報作成日時を追加する
     *
     * @param healthInfoRegDate
     *     健康情報作成日時リスト
     * @param type
     *     日付フォーマット
     */
    public void addHealthInfoRegDate(LocalDateTime healthInfoRegDate,
            DateFormatType type) {
        this.healthInfoRegDateList.add(DateTimeUtil.toString(healthInfoRegDate, type));
    }

    /**
     * 体重を追加する
     *
     * @param weight
     *     体重
     */
    public void addWeight(BigDecimal weight) {
        this.weightList.add(weight);
    }

    /**
     * BMIを追加する
     *
     * @param bmi
     *     グラフのBMI系列へ追加する体格指数
     */
    public void addBmi(BigDecimal bmi) {
        this.bmiList.add(bmi);
    }

    /**
     * 標準体重を追加する
     *
     * @param standardWeight
     *     標準体重
     */
    public void addStandardWeight(BigDecimal standardWeight) {
        this.standardWeightList.add(standardWeight);
    }

    /**
     * 体組成を日時と同じ順序で格納する系列を取得する。
     *
     * @return グラフの各記録
     */
    public List<Map<String, BigDecimal>> getComposition() {
        return new ArrayList<>(composition);
    }

    /**
     * 欠測値を含む体組成を記録順に追加する。
     *
     * @param metrics
     *     指標名と値の組み合わせ。未登録の値にはnullを使用する
     */
    public void addComposition(Map<String, BigDecimal> metrics) {
        composition.add(Collections.unmodifiableMap(new LinkedHashMap<>(metrics)));
    }
}
