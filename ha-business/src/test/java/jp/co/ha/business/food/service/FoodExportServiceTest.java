package jp.co.ha.business.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 取込結果との照合、件数不一致と再送の版選択を検証する。
 *
 * @version 1.0.0
 */
public class FoodExportServiceTest {

    /** 分析の対象日 */
    private static final LocalDate DAY = LocalDate.of(2026, 12, 22);
    /** 初回公開履歴のロック */
    private final FoodImportHistoryMapper history = mock(FoodImportHistoryMapper.class);
    /** 元の取込結果 */
    private final FoodImportResult source = mock(FoodImportResult.class);
    /** 版と出典 */
    private final FoodVersionMapper versions = mock(FoodVersionMapper.class);
    /** 分類の照会 */
    private final FoodCategoryMtMapper categories = mock(FoodCategoryMtMapper.class);
    /** 食品の照会 */
    private final FoodMtMapper foods = mock(FoodMtMapper.class);
    /** 成分定義の照会 */
    private final NutrientMtMapper nutrients = mock(NutrientMtMapper.class);
    /** 成分明細の照会 */
    private final FoodNutritionMtMapper values = mock(FoodNutritionMtMapper.class);
    /** 実際の抽出条件を検査する対象 */
    private final FoodExportService foodExportService = new FoodExportService(history, versions, categories, foods,
            nutrients, values);

    /** 公開版の取込日と異なる日を出力対象にする。 */
    @BeforeEach
    void setup() {
        when(history.lockFirstPublication()).thenReturn(20L);
        when(history.findResult(41L)).thenReturn(source);
        when(source.versionId()).thenReturn(7L);
        when(source.importStatus()).thenReturn("PUBLISHED");
        when(source.readCount()).thenReturn(1);
        when(versions.findReleased(null)).thenReturn(new FoodVersionInfo(7L, 41L, "版", "2023-04",
                DAY, null, 1, "出典", "url", "layout", null, 1, "PUBLISHED", DAY.atStartOfDay()));
        when(categories.findByVersion(7L)).thenReturn(List.of(mock(FoodCategoryMt.class)));
        when(foods.findByVersion(7L)).thenReturn(List.of(mock(FoodMt.class)));
        when(nutrients.findByVersion(7L)).thenReturn(List.of(new NutrientMt(7L, "Z", "成分2", "g", 1, 1),
                new NutrientMt(7L, "A", "成分1", "mg", 2, 2)));
        when(values.findByVersion(7L)).thenReturn(List.of(mock(FoodNutritionMt.class), mock(FoodNutritionMt.class)));
    }

    /** 公開先は一度だけ取得し、全クエリの版を固定する。 */
    @Test
    void exportsCurrentReleaseOnAnyDay() {
        var data = foodExportService.load(DAY.plusDays(1));
        assertEquals(DAY.plusDays(1), data.targetDate());
        var order = inOrder(history, versions);
        order.verify(history).lockFirstPublication();
        order.verify(versions).findReleased(null);
        order.verify(history).findResult(41L);
        assertEquals(41L, data.version().importId());
        assertEquals("A", data.rows().nutrients().getFirst().nutrientCode());
        verifyNoMoreInteractions(versions);
    }

    /** 未公開・別版・履歴不一致の場合はマスタを読まない。 */
    @Test
    void rejectsInvalidSources() {
        when(history.lockFirstPublication()).thenReturn(null, 20L);
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        verifyNoInteractions(versions);
        when(source.versionId()).thenReturn(8L, 7L);
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(source.importStatus()).thenReturn("FAILED");
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(history.findResult(41L)).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(versions.findReleased(null)).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        verifyNoInteractions(categories, foods, nutrients, values);
    }

    /** 直積件数、読込件数や定義の欠落を検出する。 */
    @Test
    void rejectsIncompleteRows() {
        when(values.findByVersion(7L)).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(source.readCount()).thenReturn(2);
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(nutrients.findByVersion(7L)).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
        when(categories.findByVersion(7L)).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> foodExportService.load(DAY));
    }
}
