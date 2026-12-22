package jp.co.ha.dashboard.healthinfo.service.impl;

import java.util.function.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.dashboard.healthinfo.dto.HealthInfoGraphModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoGraphService;

/**
 * 健康情報グラフ作成サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoGraphServiceImpl implements HealthInfoGraphService {

    @Override
    public void putGraph(Model model, Supplier<HealthInfoGraphModel> supplier) {

        HealthInfoGraphModel graphModel = supplier.get();

        model.addAttribute("composition", graphModel.getComposition());
        model.addAttribute("label", graphModel.getHealthInfoRegDateList());
        model.addAttribute("weight", graphModel.getWeightList());
        model.addAttribute("bmi", graphModel.getBmiList());
        model.addAttribute("standardWeight", graphModel.getStandardWeightList());

    }

}
