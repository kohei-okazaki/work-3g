package jp.co.ha.business.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.FoodSelectionException.Reason;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 公開版の選択、ページ計算と成分ごとの表示を検証する。
 *
 * @version 1.0.0
 */
public class FoodReferenceServiceTest {

    /** 対象版 */
    private static final long VERSION = 9L;
    /** 公開版の切替 */
    private final FoodVersionMapper versions = mock(FoodVersionMapper.class);
    /** 版内の食品 */
    private final FoodMtMapper foods = mock(FoodMtMapper.class);
    /** 食品別の成分量 */
    private final FoodNutritionMtMapper amounts = mock(FoodNutritionMtMapper.class);
    /** 公開版の分類 */
    private final FoodCategoryMtMapper groups = mock(FoodCategoryMtMapper.class);
    /** 版内の成分定義 */
    private final NutrientMtMapper nutrients = mock(NutrientMtMapper.class);
    /** 検証対象 */
    private final FoodReferenceService foodReferenceService = new FoodReferenceService(
            versions, foods, amounts, groups, nutrients);
    /** 食品番号の先頭ゼロと調理状態を保持する食品 */
    private final FoodMt food = new FoodMt(VERSION, "01039", "01", "1567", "試験", "試験", "ゆで",
            BigDecimal.valueOf(100), 0, null);

    /** 照会ごとに確定する公開版と表示順の異なる成分を用意する。 */
    @BeforeEach
    void setUp() {
        var date = LocalDate.of(2026, 3, 27);
        when(versions.findReleased(null)).thenReturn(new FoodVersionInfo(VERSION, 7L, "試験版", "2023-04", date,
                date, 1, "試験用", "https://example.test/source", "test", null, 1L, "PUBLISHED", date.atStartOfDay()));
        when(groups.findByVersion(VERSION)).thenReturn(List.of(new FoodCategoryMt(VERSION, "01", "試験群")));
        when(foods.findReleased(VERSION, "01039")).thenReturn(food);
        when(amounts.findReleased(VERSION, "01039")).thenReturn(List.of(
                new FoodNutrient("01039", "ENERC_KCAL", "熱量", "kcal", 0, 1, BigDecimal.valueOf(95),
                        "95", "VALUE", null, false),
                new FoodNutrient("01039", "CHOAVLM", "炭水化物", "g", 1, 2, new BigDecimal("1.3"),
                        "(1.3)", "ESTIMATED", "†", true),
                new FoodNutrient("01039", "FIB-", "食物繊維", "g", 1, 3, null, "Tr", "TRACE", null, false)));
    }

    /** 取得後に元のリストを変更しても版内の分類と成分の対応を維持する。 */
    @Test
    void keepsTheSelectedVersionImmutable() {
        var categories = new ArrayList<>(groups.findByVersion(VERSION));
        when(groups.findByVersion(VERSION)).thenReturn(categories);
        var catalog = foodReferenceService.catalog();
        categories.clear();
        assertEquals("01", catalog.categories().getFirst().categoryCode());
        var serving = foodReferenceService.serving("01039", VERSION, BigDecimal.TEN);
        assertThrows(UnsupportedOperationException.class, () -> serving.baseNutrients().clear());
        assertThrows(UnsupportedOperationException.class, () -> serving.nutrients().clear());
        assertEquals(serving.baseNutrients().getFirst().code(), serving.nutrients().getFirst().code());
    }

    /** 名称・分類を併用し、成分を食品単位で一括取得する。 */
    @Test
    void searchesLiteralTextWithinOneVersion() {
        var row = amounts.findReleased(VERSION, "01039").getFirst();
        when(foods.search(VERSION, "A %_", "01", 20L, 21)).thenReturn(List.of(food));
        when(amounts.findSummary(VERSION, List.of("01039"),
                List.of("ENERC_KCAL", "PROT-", "FAT-", "CHOCDF-", "FIB-", "NACL_EQ")))
                .thenReturn(List.of(row));
        var page = foodReferenceService.search("　Ａ　　%_ ", "01", 1, VERSION);
        assertEquals("試験群", page.items().getFirst().food().categoryName());
        assertEquals("95 kcal", page.items().getFirst().nutrients().getFirst().display());
        assertFalse(page.hasNext());
        assertEquals("01", foodReferenceService.catalog().categories().getFirst().categoryCode());
        var definition = new NutrientMt(VERSION, "PROT-", "たんぱく質", "g", 1, 7);
        when(nutrients.findByVersion(VERSION)).thenReturn(List.of(definition));
        assertEquals(List.of(definition), foodReferenceService.definitions(null).nutrients());
    }

    /** 最大ページでオーバーフローせず、0件の場合は成分を読まない。 */
    @Test
    void skipsEmptyPageAndPreservesLargeOffsets() {
        assertTrue(foodReferenceService.search(null, null, 0, null).items().isEmpty());
        var page = foodReferenceService.search("あ".repeat(100), null, Integer.MAX_VALUE, VERSION);
        assertTrue(page.items().isEmpty());
        assertFalse(page.hasNext());
        verify(foods).search(VERSION, "あ".repeat(100), null, 42949672940L, 21);
        verifyNoInteractions(amounts);
    }

    /** 不正条件、不明な分類や廃止番号から検索を継続しない。 */
    @Test
    void rejectsUnknownOrInvalidConditions() {
        assertThrows(FoodSelectionException.class, () -> foodReferenceService.search(null, null, -1, null));
        assertThrows(FoodSelectionException.class, () -> foodReferenceService.search(null, null, 1, null));
        assertThrows(FoodSelectionException.class, () -> foodReferenceService.search("　 ", null, 0, null));
        assertThrows(FoodSelectionException.class,
                () -> foodReferenceService.search("あ".repeat(101), null, 0, null));
        assertThrows(FoodSelectionException.class, () -> foodReferenceService.search(null, "99", 0, null));
        assertThrows(FoodSelectionException.class, () -> foodReferenceService.definitions(0L));
        assertThrows(FoodSelectionException.class,
                () -> foodReferenceService.serving(null, VERSION, BigDecimal.ONE));
        assertThrows(FoodSelectionException.class,
                () -> foodReferenceService.serving("1039", VERSION, BigDecimal.ONE));
        assertThrows(FoodSelectionException.class,
                () -> foodReferenceService.serving("01039", null, BigDecimal.ONE));
        assertThrows(FoodSelectionException.class,
                () -> foodReferenceService.serving("01000", VERSION, BigDecimal.ONE));
        verifyNoInteractions(amounts);
    }

    /** 新規検索で公開版以外を選択せず、未公開と版変更を区別する。 */
    @Test
    void distinguishesUnpublishedAndReplacedVersions() {
        assertEquals(Reason.VERSION_CHANGED, assertThrows(FoodSelectionException.class,
                () -> foodReferenceService.serving("01039", 8L, BigDecimal.ONE)).reason());
        when(versions.findReleased(null)).thenReturn(null);
        assertEquals(Reason.NOT_PUBLISHED,
                assertThrows(FoodSelectionException.class, foodReferenceService::catalog).reason());
        verifyNoInteractions(foods, amounts, groups);
    }

    /** 表示時にだけ四捨五入し、微量や採用印を維持する。 */
    @Test
    void convertsWithoutRoundingBeforeDisplay() {
        var serving = foodReferenceService.serving("01039", VERSION, BigDecimal.valueOf(150));
        assertEquals("95 kcal", serving.baseNutrients().getFirst().display());
        assertEquals(0, new BigDecimal("142.5").compareTo(serving.nutrients().getFirst().value()));
        assertEquals("143 kcal", serving.nutrients().getFirst().display());
        var estimated = serving.nutrients().get(1);
        assertEquals(0, new BigDecimal("1.95").compareTo(estimated.value()));
        assertEquals("推定 2.0 g", estimated.display());
        assertTrue(estimated.energyUsed());
        assertEquals("†", estimated.noteMark());
        assertNull(serving.nutrients().getLast().rounded());
        assertEquals("微量", serving.nutrients().getLast().display());
        assertEquals("1 kcal 未満", foodReferenceService.serving("01039", VERSION, new BigDecimal("0.1"))
                .nutrients().getFirst().display());
        assertEquals("9500 kcal", foodReferenceService.serving("01039", VERSION, new BigDecimal("9999.9"))
                .nutrients().getFirst().display());
    }

    /** 重量の上限、下限と精度を共通処理で判定する。 */
    @Test
    void rejectsInvalidWeights() {
        assertThrows(FoodSelectionException.class, () -> foodReferenceService.serving("01039", VERSION, null));
        for (String weight : List.of("0", "-1", "0.01", "150.55", "10000")) {
            assertThrows(FoodSelectionException.class,
                    () -> foodReferenceService.serving("01039", VERSION, new BigDecimal(weight)));
        }
        verifyNoInteractions(versions);
    }

    /** 微量、未測定、標準値なし、空欄、ゼロを区別する。 */
    @Test
    void distinguishesAllSpecialValues() {
        var statuses = List.of("TRACE", "ESTIMATED_TRACE", "UNMEASURED", "NO_STANDARD", "MISSING");
        var labels = statuses.stream().map(status ->
                new Nutrient("ID", "ヨウ素", "μg", 0, null, status, null, false).display()).toList();
        assertEquals(List.of("微量", "推定微量", "未測定", "標準値なし", "空欄"), labels);
        assertEquals("0.0 g", new Nutrient("P", "試験", "g", 1, BigDecimal.ZERO, "ZERO", null, false).display());
        assertEquals("推定 0.0 g", new Nutrient("P", "試験", "g", 1,
                BigDecimal.ZERO, "ESTIMATED_ZERO", null, false).display());
    }
}
