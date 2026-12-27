package jp.co.ha.business.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.calculator.MealCalculator;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.business.food.dto.FoodCatalog.Serving;
import jp.co.ha.business.food.dto.FoodDetail;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Item;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.db.dto.FavoriteFoodItem;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.dto.MealItem;
import jp.co.ha.db.entity.FavoriteFood;
import jp.co.ha.db.entity.Meal;
import jp.co.ha.db.entity.MealDetail;
import jp.co.ha.db.entity.MealNutrition;
import jp.co.ha.db.mapper.FavoriteFoodMapper;
import jp.co.ha.db.mapper.FoodPublicationMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.MealDetailMapper;
import jp.co.ha.db.mapper.MealMapper;
import jp.co.ha.db.mapper.MealNutritionMapper;

/**
 * 本人の明細と公開版の使い分け、入力限界、成分の欠損を検証する。
 *
 * @version 1.0.0
 */
public class MealServiceTest {

    /** 記録できる最初の日 */
    private static final LocalDate DAY = LocalDate.of(1001, 1, 1);
    /** 食品の基準重量 */
    private static final BigDecimal BASE = BigDecimal.valueOf(100);
    /** 追加候補 */
    private static final Selection NEW = new Selection(null, "01001", 5L, BASE);
    /** 元の版の食品 */
    private static final Food FOOD = new Food("01001", "試験", "01", "群", "生", BASE, 5);
    /** 未丸めのエネルギー */
    private static final Nutrient ENERGY = new Nutrient("ENERC_KCAL", "熱量", "kcal", 0,
            new BigDecimal("95.4"), "VALUE", null, false);
    /** 出典 */
    private static final FoodVersionInfo VERSION = new FoodVersionInfo(5L, 1L, "試験", "2020-01", DAY, null,
            1, "試験", "https://example.invalid", "test", null, 0, "PUBLISHED", DAY.atStartOfDay());

    /** 食事 */
    private final MealMapper meals = mock(MealMapper.class);
    /** 明細 */
    private final MealDetailMapper details = mock(MealDetailMapper.class);
    /** 成分 */
    private final MealNutritionMapper amounts = mock(MealNutritionMapper.class);
    /** よく利用する食品 */
    private final FavoriteFoodMapper favorites = mock(FavoriteFoodMapper.class);
    /** 公開切替 */
    private final FoodPublicationMapper publication = mock(FoodPublicationMapper.class);
    /** 版と出典 */
    private final FoodVersionMapper versions = mock(FoodVersionMapper.class);
    /** 換算 */
    private final FoodReferenceService referenceService = mock(FoodReferenceService.class);
    /** 食事の共通業務 */
    private final MealService mealService = new MealService(meals, details, amounts, favorites, publication,
            versions, referenceService);

    /** 本人にだけ取得できる既存明細と、同じ食品の新規換算を用意する。 */
    @BeforeEach
    void setUp() {
        when(meals.find(7, 9)).thenReturn(new Meal(9L, 7, DAY, "LUNCH", "元のメモ", 1));
        when(details.findItems(7, List.of(9L))).thenReturn(List.of(
                new MealItem(9, 3, 5, "01001", "試験", "生", BASE, "01", "群", BASE)));
        when(amounts.findValues(7, List.of(9L))).thenReturn(List.of(new MealNutrition(9, 3,
                "ENERC_KCAL", "熱量", "kcal", 0, 1, ENERGY.value(), "VALUE", null, false)));
        when(versions.findReleased(5L)).thenReturn(VERSION);
        when(referenceService.current(null)).thenReturn(VERSION);
        var serving = new Serving(VERSION, FOOD, 0, null, BASE, List.of(ENERGY), List.of(ENERGY));
        when(referenceService.serving("01001", 5L, BASE)).thenReturn(serving);
        when(referenceService.servingAt(VERSION, "01001", BASE)).thenReturn(Optional.of(serving));
    }

    /** 明細数、メモ、日付の上限を確認する。 */
    @Test
    void checksLimitsBeforeWriting() {
        var input = new Input(DAY, "SNACK", "あ".repeat(500), Collections.nCopies(30, NEW));
        var preview = mealService.preview(7, null, null, input);
        assertEquals(30, preview.items().size());
        assertEquals("2862 kcal", preview.totals().getFirst().display());
        assertEquals(1, preview.sources().size());
        var tomorrow = LocalDate.now(ZoneId.of("Asia/Tokyo")).plusDays(1);
        for (var invalid : List.of(new Input(null, "LUNCH", null, List.of(NEW)),
                new Input(DAY.minusDays(1), "LUNCH", null, List.of(NEW)),
                new Input(tomorrow, "LUNCH", null, List.of(NEW)), new Input(DAY, null, null, List.of(NEW)),
                new Input(DAY, "OTHER", null, List.of(NEW)), new Input(DAY, "LUNCH", "あ".repeat(501), List.of(NEW)),
                input(), new Input(DAY, "SNACK", null, Collections.nCopies(31, NEW)))) {
            assertThrows(FoodSelectionException.class, () -> mealService.create(7, invalid));
        }
        assertThrows(FoodSelectionException.class, () -> mealService.create(0, input));
        for (var invalid : List.of(new Selection(null, null, 5L, BASE), new Selection(null, "1", 5L, BASE),
                new Selection(null, "01001", null, BASE), new Selection(null, "01001", -1L, BASE),
                new Selection(null, "01001", 5L, BigDecimal.ZERO), new Selection(3L, "01001", 5L, BASE))) {
            assertThrows(FoodSelectionException.class, () -> mealService.preview(7, null, null, input(invalid)));
        }
        verifyNoInteractions(meals, details, amounts, publication);
    }

    /** 本人の食事にない明細、版や番号の改変、更新競合を拒否する。 */
    @Test
    void rejectsReplacementAndStaleRevision() {
        var original = mealService.detail(7, 9).items().getFirst().selection();
        for (var invalid : List.of(input(original, original), input(new Selection(4L, "01001", 5L, BASE)),
                input(new Selection(3L, "01002", 5L, BASE)), input(new Selection(3L, "01001", 6L, BASE)))) {
            assertThrows(FoodSelectionException.class, () -> mealService.update(7, 9, 1, invalid));
        }
        assertThrows(FoodSelectionException.class, () -> mealService.preview(7, 9L, null, input(original)));
        assertThrows(FoodSelectionException.class, () -> mealService.update(7, 9, 0, input(original)));
        assertThrows(FoodSelectionException.class, () -> mealService.detail(7, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.detail(-1, 9));
        assertThrows(FoodSelectionException.class, () -> mealService.reuse(8, 9, DAY, "LUNCH"));
        assertThrows(FoodSelectionException.class, () -> mealService.delete(8, 9, 1));
        assertThrows(FoodSelectionException.class, () -> mealService.delete(7, 9, 0));
        for (long revision : List.of(1L, 2L)) {
            assertEquals(FoodSelectionException.Reason.STALE_MEAL,
                    assertThrows(FoodSelectionException.class, () -> mealService.update(7, 9, revision, input(original)))
                            .reason());
            assertThrows(FoodSelectionException.class, () -> mealService.delete(7, 9, revision));
        }
        verify(details, never()).update(anyLong(), any());
        verifyNoInteractions(publication);
    }

    /** 保存値を保持し、重量の変更時だけ保存版から計算する。 */
    @Test
    void keepsAmountsUntilWeightChanges() {
        when(meals.update(any())).thenReturn(1);
        when(details.update(eq(7L), any())).thenReturn(1);
        var original = mealService.detail(7, 9).items().getFirst().selection();
        assertEquals(new MealRecord.Saved(9, 2), mealService.update(7, 9, 1, input(original)));
        verify(amounts, never()).insert(any());
        verifyNoInteractions(referenceService, publication);
        var weight = BigDecimal.valueOf(150);
        var changed = input(new Selection(3L, "01001", 5L, weight));
        assertThrows(FoodSelectionException.class, () -> mealService.update(7, 9, 1, changed));
        var energy = new Nutrient("ENERC_KCAL", "熱量", "kcal", 0, new BigDecimal("143.1"), "VALUE", null, false);
        when(referenceService.servingAt(VERSION, "01001", weight)).thenReturn(Optional.of(
                new Serving(VERSION, FOOD, 0, null, weight, List.of(ENERGY), List.of(energy))));
        when(amounts.delete(7, 9, 3)).thenReturn(1);
        when(amounts.insert(anyList())).thenReturn(1);
        mealService.update(7, 9, 1, changed);
        verify(amounts).insert(List.of(new MealNutrition(9, 3, "ENERC_KCAL", "熱量", "kcal", 0,
                1, energy.value(), "VALUE", null, false)));
        verifyNoInteractions(publication);
    }

    /** 新規の採番と公開版照合、明細の入れ替え、件数不一致を確認する。 */
    @Test
    void savesWithLockedPublication() {
        when(meals.insert(any())).thenAnswer(invocation -> {
            invocation.<Meal>getArgument(0).setMealId(10L);
            return 1;
        });
        when(details.insert(any())).thenAnswer(invocation -> {
            invocation.<MealDetail>getArgument(0).setDetailId(4L);
            return 1;
        });
        assertThrows(IllegalStateException.class, () -> mealService.create(7, input(NEW)));
        when(amounts.insert(anyList())).thenReturn(1);
        assertEquals(new MealRecord.Saved(10, 1), mealService.create(7, input(NEW)));
        when(meals.update(any())).thenReturn(1);
        when(details.delete(7, 9, 3)).thenReturn(1);
        mealService.update(7, 9, 1, input(NEW));
        verify(details).delete(7, 9, 3);
        verify(publication, times(3)).lock();
        when(meals.delete(7, 9, 1)).thenReturn(1);
        mealService.delete(7, 9, 1);
    }

    /** 本人への絞り込みと履歴のページ・日付境界を確認する。 */
    @Test
    void checksHistoryBounds() {
        var last = DAY.plusDays(365);
        var row = meals.find(7, 9);
        when(meals.history(7, DAY, last, "LUNCH", 20, 21)).thenReturn(Collections.nCopies(21, row));
        var entries = details.findItems(7, List.of(9L));
        var values = amounts.findValues(7, List.of(9L));
        when(details.findItems(7, Collections.nCopies(20, 9L))).thenReturn(entries);
        when(amounts.findValues(7, Collections.nCopies(20, 9L))).thenReturn(values);
        var page = mealService.history(7, DAY, last, "LUNCH", 1);
        assertTrue(page.hasNext());
        assertEquals(20, page.items().size());
        assertTrue(mealService.history(7, DAY, DAY, null, Integer.MAX_VALUE).items().isEmpty());
        assertThrows(FoodSelectionException.class, () -> mealService.history(0, DAY, DAY, null, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.history(7, DAY, DAY, null, -1));
        assertThrows(FoodSelectionException.class, () -> mealService.history(7, null, DAY, null, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.history(7, DAY, null, null, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.history(7, last, DAY, null, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.history(7, DAY, last.plusDays(1), null, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.history(7, DAY, last, "X", 0));
    }

    /** 廃止時も元の食品を表示でき、本人だけが登録を解除できる。 */
    @Test
    void checksAvailabilityAndOwner() {
        assertTrue(mealService.reuseToday(7, 9).items().getFirst().available());
        when(referenceService.servingAt(VERSION, "01001", BASE)).thenReturn(Optional.empty());
        assertFalse(mealService.reuse(7, 9, DAY, "DINNER").items().getFirst().available());
        verify(meals, never()).insert(any());
        when(referenceService.findAtVersion(5, "01001")).thenReturn(Optional.of(mock(FoodDetail.class)));
        mealService.register(7, "01001", 5);
        verify(favorites).register(new FavoriteFood(7, "01001", 5));
        var available = new FavoriteFoodItem("01001", "旧", "新", null, "01", "群", BASE);
        var retired = new FavoriteFoodItem("01002", "廃止", null, null, null, null, null);
        when(favorites.findPage(7, 5, 0, 21)).thenReturn(List.of(available, retired));
        var result = mealService.favorites(7, 0);
        assertTrue(result.items().getFirst().available());
        assertFalse(result.items().getLast().available());
        when(favorites.findPage(7, 5, 20, 21)).thenReturn(Collections.nCopies(21, available));
        assertTrue(mealService.favorites(7, 1).hasNext());
        assertThrows(FoodSelectionException.class, () -> mealService.favorites(0, 0));
        assertThrows(FoodSelectionException.class, () -> mealService.favorites(7, -1));
        assertThrows(FoodSelectionException.class, () -> mealService.register(0, "01001", 5));
        assertThrows(FoodSelectionException.class, () -> mealService.register(7, null, 5));
        assertThrows(FoodSelectionException.class, () -> mealService.register(7, "01001", 0));
        assertThrows(FoodSelectionException.class, () -> mealService.unregister(0, "01001"));
        assertThrows(FoodSelectionException.class, () -> mealService.unregister(7, "1"));
        assertThrows(FoodSelectionException.class, () -> mealService.unregister(8, "01001"));
        when(favorites.delete(7, "01001")).thenReturn(1);
        mealService.unregister(7, "01001");
    }

    /** 推定・微量・別版の欠損と単位の異なる成分を混ぜずに集計する。 */
    @Test
    void distinguishesPartialAndUnknownAmounts() {
        var estimated = new Nutrient("NA", "ナトリウム", "mg", 1, BigDecimal.ZERO, "ESTIMATED_ZERO", null, false);
        var trace = new Nutrient("NA", "ナトリウム", "mg", 1, null, "TRACE", null, false);
        var other = new Nutrient("NA", "ナトリウム", "g", 1, null, "UNMEASURED", null, false);
        var totals = MealCalculator.totals(List.of(new Item(1L, FOOD, BASE, List.of(ENERGY, estimated, other)),
                new Item(2L, FOOD, BASE, List.of(ENERGY, trace))));
        assertEquals("191 kcal", totals.getFirst().display());
        assertEquals("PARTIAL", totals.get(1).status());
        assertEquals("0.0 mg（一部のみ） 推定含む・微量", totals.get(1).display());
        assertEquals(1, totals.get(1).knownCount());
        assertEquals("UNKNOWN", totals.getLast().status());
        assertEquals("未測定・空欄", totals.getLast().display());
        assertNull(totals.getLast().total());
    }

    /**
     * 本人による食事の修正入力を構築する。
     *
     * @param items
     *     入力順の明細
     * @return 食事の入力
     */
    private Input input(Selection... items) {
        return new Input(DAY, "LUNCH", null, List.of(items));
    }
}
