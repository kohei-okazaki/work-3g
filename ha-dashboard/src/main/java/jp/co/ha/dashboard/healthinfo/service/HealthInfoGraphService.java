package jp.co.ha.dashboard.healthinfo.service;

import java.util.function.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.dashboard.healthinfo.dto.HealthInfoGraphModel;

/**
 * 健康情報グラフ作成サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoGraphService {

    /**
     * 健康情報グラフを作成する
     *
     * @param model
     *     グラフ描画用の系列データを格納する画面モデル
     * @param supplier
     *     健康情報グラフへの変換Supplier。呼び出し元で健康情報グラフのインスタンスを返すSupplier処理を実装する
     */
    public void putGraph(Model model, Supplier<HealthInfoGraphModel> supplier) {

        HealthInfoGraphModel graphModel = supplier.get();

        model.addAttribute("composition", graphModel.getComposition());
        model.addAttribute("label", graphModel.getHealthInfoRegDateList());
        model.addAttribute("weight", graphModel.getWeightList());
        model.addAttribute("bmi", graphModel.getBmiList());
        model.addAttribute("standardWeight", graphModel.getStandardWeightList());

    }

}
