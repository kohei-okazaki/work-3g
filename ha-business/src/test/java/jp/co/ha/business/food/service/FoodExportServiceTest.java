package jp.co.ha.business.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 取込結果との照合、件数不一致と再送の対象日を検証する。
 *
 * @version 1.0.0
 */
public class FoodExportServiceTest {

    /** 分析の対象日 */
    private static final LocalDate DAY = LocalDate.of(2026, 12, 22);
    /** 先頭の履歴のロック */
    private final FoodImportHistoryMapper history = mock(FoodImportHistoryMapper.class);
    /** 分類の照会 */
    private final FoodCategoryMtMapper categories = mock(FoodCategoryMtMapper.class);
    /** 食品の照会 */
    private final FoodMtMapper foods = mock(FoodMtMapper.class);
    /** 成分定義の照会 */
    private final NutrientMtMapper nutrients = mock(NutrientMtMapper.class);
    /** 成分明細の照会 */
    private final FoodNutritionMtMapper values = mock(FoodNutritionMtMapper.class);
    /** 実際の抽出条件を検査する対象 */
    private final FoodExportService foodExportService = new FoodExportService(history, categories, foods,
            nutrients, values);

    /** マスタの取込日と異なる日を出力対象にする。 */
    @BeforeEach
    void setup() {
        when(categories.findAll()).thenReturn(List.of(mock(FoodCategoryMt.class)));
        when(foods.findAll()).thenReturn(List.of(mock(FoodMt.class)));
        when(nutrients.findAll()).thenReturn(List.of(new NutrientMt("Z", "成分2", "g", 1, 1),
                new NutrientMt("A", "成分1", "mg", 2, 2)));
        when(values.findAll()).thenReturn(List.of(mock(FoodNutritionMt.class), mock(FoodNutritionMt.class)));
    }

    /** 出力を直列化し、取得した4表をまとめて返す。 */
    @Test
    void exportsCurrentReleaseOnAnyDay() {
        var data = foodExportService.load(DAY.plusDays(1));
        assertEquals(DAY.plusDays(1), data.targetDate());
        var order = inOrder(history, categories, foods, nutrients, values);
        order.verify(history).lockForExport();
        order.verify(categories).findAll();
        order.verify(foods).findAll();
        order.verify(nutrients).findAll();
        order.verify(values).findAll();
        assertEquals("A", data.rows().nutrients().getFirst().nutrientCode());
    }

    /** マスタの部分欠落や未登録を拒否する。 */
    @Test
    void rejectsIncompleteRows() {
        when(values.findAll()).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(foods.findAll()).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(nutrients.findAll()).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(categories.findAll()).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
    }
}
