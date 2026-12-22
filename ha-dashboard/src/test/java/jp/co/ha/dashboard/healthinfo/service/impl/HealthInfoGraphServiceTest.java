package jp.co.ha.dashboard.healthinfo.service.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import jp.co.ha.common.util.DateTimeUtil.DateFormatType;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoGraphModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoGraphService;

/**
 * 健康情報グラフの系列名、日付フォーマット、データの並び順を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoGraphServiceTest {

    /**
     * 2件の測定値が日付と対応する順序のまま各系列に公開されることを検証する。
     */
    @Test
    void publishesAllGraphSeriesInInputOrder() {
        var graph = new HealthInfoGraphModel();
        graph.addHealthInfoRegDate(LocalDateTime.of(2026, 5, 4, 3, 2),
                DateFormatType.YYYYMMDD);
        graph.addHealthInfoRegDate("2026/05/05");
        graph.addWeight(new BigDecimal("63.2"));
        graph.addWeight(new BigDecimal("63.1"));
        graph.addBmi(new BigDecimal("21.5"));
        graph.addBmi(new BigDecimal("21.4"));
        graph.addStandardWeight(new BigDecimal("64.7"));
        graph.addStandardWeight(new BigDecimal("64.7"));
        var measurements = Map.of("bodyFatPercentage", new BigDecimal("20"));
        graph.addComposition(measurements);
        graph.addComposition(Map.of());
        HealthInfoGraphService service = new HealthInfoGraphServiceImpl();
        var model = new ExtendedModelMap();

        service.putGraph(model, () -> graph);

        assertEquals(Map.of(
                "label", List.of("2026/05/04", "2026/05/05"),
                "weight", List.of(new BigDecimal("63.2"), new BigDecimal("63.1")),
                "bmi", List.of(new BigDecimal("21.5"), new BigDecimal("21.4")),
                "composition", List.of(measurements, Map.of()),
                "standardWeight",
                List.of(new BigDecimal("64.7"), new BigDecimal("64.7"))),
                model.asMap());
    }
}
