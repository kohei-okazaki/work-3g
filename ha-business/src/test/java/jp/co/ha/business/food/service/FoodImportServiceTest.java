package jp.co.ha.business.food.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 全件更新の可否の判定と異常時の取引順序を検証する。
 *
 * @version 1.0.0
 */
public class FoodImportServiceTest {

    /** 原表の更新日 */
    private static final LocalDate DAY = LocalDate.of(2026, 3, 27);
    /** 同一の日付で訂正順だけを進めた版 */
    private static final FoodCitation SOURCE = new FoodCitation("試験", DAY, null, 1, "出典", "url");
    /** 承認した原表の分布 */
    private static final FoodImportCheck CHECK = new FoodImportCheck(Map.of("01", 1L),
            Map.of("FE", "mg"), Map.of("TRACE", 1L));
    /** 登録する全表 */
    private static final FoodChunk TABLE = new FoodChunk(List.of(new FoodCategoryMt("01", "群")),
            List.of(new NutrientMt("FE", "鉄", "mg", 1, 1)),
            List.of(new FoodMt("01001", "01", "0001", "試験", "試験", null, BigDecimal.TEN, 0, null)),
            List.of(new FoodNutritionMt("01001", "FE", null, "Tr", "TRACE", null, false)));
    /** トランザクション管理 */
    private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
    /** 履歴 */
    private final FoodImportHistoryMapper history = mock(FoodImportHistoryMapper.class);
    /** 群別件数 */
    private final FoodCategoryMtMapper categories = mock(FoodCategoryMtMapper.class);
    /** 食品 */
    private final FoodMtMapper foods = mock(FoodMtMapper.class);
    /** 成分定義 */
    private final NutrientMtMapper nutrients = mock(NutrientMtMapper.class);
    /** 成分明細 */
    private final FoodNutritionMtMapper details = mock(FoodNutritionMtMapper.class);
    /** 取込サービス */
    private final FoodImportService importService = new FoodImportService(manager, history,
            categories, foods, nutrients, details);

    /** 1食品・1成分が正常に登録できる初期状態にする。 */
    @BeforeEach
    void prepare() {
        when(manager.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
        when(categories.insert(eq(SOURCE), anyList())).thenReturn(1);
        when(foods.insert(anyList())).thenReturn(1);
        when(nutrients.insert(anyList())).thenReturn(1);
        when(details.insert(anyList())).thenReturn(1);
        when(categories.countFoods()).thenReturn(List.of(new FoodCount("01", 1L)));
        when(details.countByStatus()).thenReturn(List.of(new FoodCount("TRACE", 1L)));
        when(nutrients.findAll()).thenReturn(TABLE.nutrients());
        when(history.finish(anyLong(), anyString(), any(), any(), any())).thenReturn(1);
    }

    /** 失敗からだけ再試行できる。 */
    @Test
    void permitsRetriesOfFailedAttemptsOnly() {
        var source = new FoodImportHistory("retry", 2L, 5L, null, null, null, "test.xlsx", DAY);
        var previous = mock(FoodImportResult.class);
        when(history.findResult(5L)).thenReturn(null, previous);
        when(previous.importStatus()).thenReturn("PUBLISHED", "FAILED");
        assertThrows(IllegalArgumentException.class, () -> importService.start(source));
        assertThrows(IllegalArgumentException.class, () -> importService.start(source));
        verify(history, never()).insert(any());
        when(history.insert(source)).thenAnswer(invocation -> {
            source.setImportId(7L);
            return 1;
        });
        assertEquals(7L, importService.start(source));
    }

    /** 依存順に全表を入れ替え、成功記録も同時にコミットする。 */
    @Test
    void replacesInForeignKeyOrder() {
        importService.replace(7, SOURCE, TABLE, CHECK, 2);
        var order = inOrder(details, foods, nutrients, categories, history, manager);
        order.verify(details).deleteAll();
        order.verify(foods).deleteAll();
        order.verify(nutrients).deleteAll();
        order.verify(categories).deleteAll();
        order.verify(categories).insert(SOURCE, TABLE.categories());
        order.verify(nutrients).insert(TABLE.nutrients());
        order.verify(foods).insert(TABLE.foods());
        order.verify(details).insert(TABLE.values());
        order.verify(history).finish(7L, "SUCCESS", new FoodImportCounts(1, 1, 0, 2), null, null);
        order.verify(manager).commit(any());
        verify(manager, times(1)).getTransaction(any());
    }

    /** 空データと数値精度の超過を更新前に拒否する。 */
    @Test
    void rejectsInvalidInputBeforeDeletion() {
        var amount = new FoodNutritionMt("01001", "FE", new BigDecimal("0.00001"), "0.00001", "VALUE", null, false);
        var food = new FoodMt("01001", "01", "0001", "試験", "試験", null, new BigDecimal("0.001"), 0, null);
        for (var invalid : List.of(new FoodChunk(List.of(), List.of(), List.of(), List.of()),
                new FoodChunk(TABLE.categories(), TABLE.nutrients(), TABLE.foods(), List.of(amount)),
                new FoodChunk(TABLE.categories(), TABLE.nutrients(), List.of(food), TABLE.values()),
                new FoodChunk(TABLE.categories(), List.of(), TABLE.foods(), TABLE.values()),
                new FoodChunk(TABLE.categories(), TABLE.nutrients(), TABLE.foods(), List.of()))) {
            assertThrows(IllegalArgumentException.class, () -> importService.replace(7, SOURCE, invalid, CHECK, 0));
        }
        verifyNoInteractions(categories, nutrients, foods, details);
    }

    /** 件数・分布の不一致では全件を戻した後に失敗理由を保存する。 */
    @Test
    void rollsBackBeforeRecordingFailure() {
        when(details.insert(anyList())).thenReturn(0, 1);
        for (var wrong : List.of(CHECK, new FoodImportCheck(Map.of("02", 1L), CHECK.units(), CHECK.statusCounts()),
                new FoodImportCheck(CHECK.categoryCounts(), Map.of("FE", "g"), CHECK.statusCounts()),
                new FoodImportCheck(CHECK.categoryCounts(), CHECK.units(), Map.of("ZERO", 1L)))) {
            assertThrows(IllegalStateException.class, () -> importService.replace(7, SOURCE, TABLE, wrong, 0));
        }
        var order = inOrder(manager, history);
        order.verify(manager).rollback(any());
        order.verify(history).finish(eq(7L), eq("FAILED"), eq(new FoodImportCounts(1, 0, 1, 0)),
                eq("REPLACE"), anyString());
        order.verify(manager).commit(any());
        verify(manager, times(4)).rollback(any());
    }

    /** 履歴の書き込みも失敗した場合に元の例外と両方を保持する。 */
    @Test
    void keepsSecondaryFailure() {
        when(history.finish(anyLong(), anyString(), any(), any(), any())).thenThrow(new IllegalStateException("commit"), new IllegalStateException("failure"));
        var error = assertThrows(IllegalStateException.class, () -> importService.replace(7, SOURCE, TABLE, CHECK, 0));
        assertEquals(1, error.getSuppressed().length);
    }

    /** 一括登録単位の境界をまたいでも途中コミットしない。 */
    @Test
    void splitsLargeListsWithoutCommitting() {
        var table = new FoodChunk(TABLE.categories(), TABLE.nutrients(),
                Collections.nCopies(1001, TABLE.foods().getFirst()), Collections.nCopies(1001, TABLE.values().getFirst()));
        var check = new FoodImportCheck(Map.of("01", 1001L), CHECK.units(), Map.of("TRACE", 1001L));
        when(foods.insert(anyList())).thenReturn(1000, 1);
        when(details.insert(anyList())).thenReturn(1000, 1);
        when(categories.countFoods()).thenReturn(List.of(new FoodCount("01", 1001L)));
        when(details.countByStatus()).thenReturn(List.of(new FoodCount("TRACE", 1001L)));
        importService.replace(7, SOURCE, table, check, 0);
        verify(details, times(2)).insert(anyList());
        verify(manager).commit(any());
    }
}
