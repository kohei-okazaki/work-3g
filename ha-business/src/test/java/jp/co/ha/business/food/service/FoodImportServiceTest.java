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
import jp.co.ha.db.dto.FoodComparison;
import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.FoodPublication;
import jp.co.ha.db.entity.FoodVersion;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodPublicationMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 公開可否の判定と異常時の取引順序を検証する。
 *
 * @version 1.0.0
 */
public class FoodImportServiceTest {

    /** 原表の更新日 */
    private static final LocalDate DAY = LocalDate.of(2026, 3, 27);
    /** 同一の日付で訂正順だけを進めた版 */
    private static final FoodVersionInfo VERSION = new FoodVersionInfo(9L, 7L, "版", "2023-04",
            DAY, DAY, 2, "出典", "url", "layout", null, 1, "STAGING", null);
    /** 一行の変更 */
    private static final FoodImportCounts COUNTS = new FoodImportCounts(1, 0, 1, 0, 0, 0, 0);
    /** 一群・一食品・一成分の定義 */
    private static final FoodImportCheck CHECK = new FoodImportCheck(Map.of("01", 1L), Map.of("FE", "mg"),
            Map.of("TRACE", 1L));
    /** 処理権のある公開管理行 */
    private static final FoodPublication ACTIVE = new FoodPublication(1, 4L, 7L, 1, DAY, 1);
    /** 取引境界の検証 */
    private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
    /** 履歴 */
    private final FoodImportHistoryMapper history = mock(FoodImportHistoryMapper.class);
    /** 管理行 */
    private final FoodPublicationMapper publication = mock(FoodPublicationMapper.class);
    /** 版 */
    private final FoodVersionMapper versions = mock(FoodVersionMapper.class);
    /** 群別件数 */
    private final FoodCategoryMtMapper categories = mock(FoodCategoryMtMapper.class);
    /** 食品 */
    private final FoodMtMapper foods = mock(FoodMtMapper.class);
    /** 成分定義 */
    private final NutrientMtMapper nutrients = mock(NutrientMtMapper.class);
    /** 成分明細 */
    private final FoodNutritionMtMapper details = mock(FoodNutritionMtMapper.class);
    /** 取込サービス */
    private final FoodImportService importService = new FoodImportService(manager, history, publication,
            versions, categories, foods, nutrients, details);

    /** 正常な訂正の検証条件と更新件数を設定する。 */
    @BeforeEach
    void prepare() {
        when(manager.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
        when(publication.lock()).thenReturn(ACTIVE);
        when(versions.findStaging(7L)).thenReturn(VERSION);
        when(categories.countFoods(9L)).thenReturn(List.of(new FoodCount("01", 1L)));
        when(nutrients.findByVersion(9L)).thenReturn(List.of(new NutrientMt(9L, "FE", "鉄", "mg", 2, 1)));
        when(details.countByStatus(9L)).thenReturn(List.of(new FoodCount("TRACE", 1L)));
        when(versions.archive(4L)).thenReturn(1);
        when(versions.publish(9L, 7L)).thenReturn(1);
        when(publication.publish(VERSION)).thenReturn(1);
        when(history.finish(eq(7L), anyString(), any(), any(), any())).thenReturn(1);
    }

    /** 公開済みや存在しない ID を再試行元として記録しない。 */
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

    /** 旧版との突合結果を食品行で計上し、公開後の履歴に残す。 */
    @Test
    void comparesStagedRowsBeforePublication() {
        var table = new FoodChunk(List.of(), List.of(), List.of(food(9, "100")), List.of());
        when(foods.insert(table.foods())).thenReturn(1);
        when(foods.compare(9L, 4L)).thenReturn(new FoodComparison(3, 1, 1));
        importService.stageAndPublish(7L, table, CHECK, 12);
        verify(history).finish(7L, "PUBLISHED", new FoodImportCounts(1, 0, 0, 1, 0, 2, 12), null, null);
    }

    /** 取得前の確定後に、内容・訂正順・競合を別々に判定する。 */
    @Test
    void allowsSameOrNewerRevision() {
        var source = new FoodImportHistory("request", 2L, null, null, null, null, "test.xlsx", DAY);
        when(history.insert(source)).thenAnswer(invocation -> {
            source.setImportId(7L);
            return 1;
        });
        assertEquals(7L, importService.start(source));
        String sha = "a".repeat(64);
        when(history.recordChecksum(7L, sha)).thenReturn(1);
        var version = new FoodVersion(7L, "版", "2023-04", DAY, DAY, 2, "出典", "url", "layout", null);
        when(publication.lock()).thenReturn(new FoodPublication(1, 4L, 8L, 1, DAY, 1),
                new FoodPublication(1, 4L, null, 1, DAY, 3),
                new FoodPublication(1, 4L, null, 1, DAY, 2),
                new FoodPublication(1, 4L, null, 1, DAY, 1));
        importService.prepare(version, sha);
        verify(history).finish(eq(7L), eq("FAILED"), any(), eq("PREPARE"), eq("取込競合"));
        importService.prepare(version, sha);
        verify(history).finish(eq(7L), eq("FAILED"), any(), eq("PREPARE"), eq("公開済みの最大改訂順より古い"));
        verify(publication, never()).claim(any());
        when(publication.claim(7L)).thenReturn(1);
        when(versions.insert(version, 1)).thenReturn(1);
        importService.prepare(version, sha);
        importService.prepare(version, "A".repeat(64));
        verify(versions, times(2)).insert(version, 1);
        importService.findResult(7L);
        verify(history, times(5)).findResult(7L);
    }

    /** 公開済みと同一の改訂順でも全件を検証した版を公開できる。 */
    @Test
    void publishesSameRevisionAgain() {
        when(publication.lock()).thenReturn(new FoodPublication(1, 4L, 7L, 1, DAY, 2));
        importService.publish(7L, CHECK, COUNTS);
        verify(versions).archive(4L);
        verify(publication).publish(VERSION);
    }

    /** 登録直前の版混入と DECIMAL の暗黙の丸めを拒否する。 */
    @Test
    void rejectsForeignRowsAndLossOfPrecision() {
        var wrong = new FoodCategoryMt(8L, "01", "群");
        var other = new NutrientMt(8L, "FE", "鉄", "mg", 2, 1);
        var foreign = new FoodNutritionMt(8L, "01001", "FE", null, "Tr", "TRACE", null, false);
        var precise = new FoodNutritionMt(9L, "01001", "FE", new BigDecimal("0.00001"), "0.00001", "VALUE", null, false);
        for (var chunk : List.of(
                new FoodChunk(List.of(wrong), List.of(), List.of(), List.of()),
                new FoodChunk(List.of(), List.of(other), List.of(), List.of()),
                new FoodChunk(List.of(), List.of(), List.of(food(8L, "100")), List.of()),
                new FoodChunk(List.of(), List.of(), List.of(), List.of(foreign)),
                new FoodChunk(List.of(), List.of(), List.of(food(9L, "0.001")), List.of()),
                new FoodChunk(List.of(), List.of(), List.of(), List.of(precise)))) {
            assertThrows(IllegalArgumentException.class, () -> importService.stage(7L, chunk));
        }
        verify(foods, never()).insert(any());
        verify(details, never()).insert(any());
    }

    /** 大きなチャンクを分割し、片方だけ登録件数が足りなくても確定しない。 */
    @Test
    void splitsLargeChunksAndChecksAffectedRows() {
        when(categories.insert(any())).thenReturn(1);
        when(nutrients.insert(any())).thenReturn(1);
        when(foods.insert(any())).thenReturn(1);
        when(details.insert(any())).thenReturn(1000, 1, 0);
        var detail = new FoodNutritionMt(9L, "01001", "FE", new BigDecimal("0.04000"), "0.04", "VALUE", null, false);
        var chunk = new FoodChunk(List.of(new FoodCategoryMt(9L, "01", "群")),
                List.of(new NutrientMt(9L, "FE", "鉄", "mg", 2, 1)),
                List.of(food(9L, "100")), Collections.nCopies(1001, detail));
        importService.stage(7L, chunk);
        verify(details).insert(argThat(rows -> rows.size() == 1000));
        verify(details).insert(List.of(detail));
        var remainder = new FoodChunk(List.of(), List.of(), List.of(),
                List.of(new FoodNutritionMt(9L, "01001", "FE", null, "Tr", "TRACE", null, false)));
        assertThrows(IllegalStateException.class, () -> importService.stage(7L, remainder));
        verify(manager).rollback(any());
    }

    /** 群別件数・成分の単位・状態分布・エラー件数を個別に照合する。 */
    @Test
    void rejectsWrongDistributionOrCountsBeforeArchiving() {
        for (var check : List.of(
                new FoodImportCheck(Map.of("02", 1L), CHECK.units(), CHECK.statusCounts()),
                new FoodImportCheck(CHECK.categoryCounts(), Map.of("FE", "g"), CHECK.statusCounts()),
                new FoodImportCheck(CHECK.categoryCounts(), CHECK.units(), Map.of("ZERO", 1L)))) {
            assertThrows(IllegalStateException.class, () -> importService.publish(7L, check, COUNTS));
        }
        for (var counts : List.of(new FoodImportCounts(0, 0, 0, 0, 0, 0, 0),
                new FoodImportCounts(1, 0, 0, 0, 1, 0, 0), new FoodImportCounts(1, 0, 0, 0, 0, 0, 0))) {
            assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, counts));
        }
        when(details.countByStatus(9L)).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        when(nutrients.findByVersion(9L)).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        when(categories.countFoods(9L)).thenReturn(List.of());
        assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        verify(versions, never()).archive(any());
    }

    /** 復旧等で処理権・世代・最大改訂順が変化した後の切替を拒否する。 */
    @Test
    void checksOwnershipGenerationAndRevisionAgain() {
        for (var current : List.of(new FoodPublication(1, 4L, 8L, 1, DAY, 1),
                new FoodPublication(1, 4L, 7L, 2, DAY, 1),
                new FoodPublication(1, 4L, 7L, 1, DAY, 3),
                new FoodPublication(1, 4L, 7L, 1, DAY.plusDays(1), 1))) {
            when(publication.lock()).thenReturn(current);
            assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        }
        when(publication.lock()).thenReturn(ACTIVE);
        when(versions.findStaging(7L)).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        verify(publication, never()).publish(any());
    }

    /** 旧版の退避、状態と公開先、結果の順に確定し、失敗時は元の取引を先に戻す。 */
    @Test
    void commitsTogetherAndRecordsFailureAfterRollback() {
        importService.publish(7L, CHECK, COUNTS);
        var order = inOrder(versions, publication, history, manager);
        order.verify(versions).archive(4L);
        order.verify(versions).publish(9L, 7L);
        order.verify(publication).publish(VERSION);
        order.verify(history).finish(7L, "PUBLISHED", COUNTS, null, null);
        order.verify(manager).commit(any());
        when(publication.publish(VERSION)).thenReturn(0);
        assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        order.verify(manager).rollback(any());
        order.verify(history).finish(eq(7L), eq("FAILED"), eq(COUNTS), eq("PUBLISH"), anyString());
        order.verify(versions).fail(7L);
        order.verify(publication).release(7L);
        order.verify(manager).commit(any());
    }

    /** 初回公開、翌日の改訂と失敗記録自体の障害を検証する。 */
    @Test
    void handlesFirstPublicationAndKeepsSecondaryFailure() {
        when(publication.lock()).thenReturn(new FoodPublication(1, null, 7L, 1, null, null),
                new FoodPublication(1, 4L, 7L, 1, DAY.minusDays(1), 9));
        importService.publish(7L, CHECK, COUNTS);
        verify(versions, never()).archive(any());
        when(versions.archive(4L)).thenReturn(0);
        var unavailable = new IllegalStateException("履歴更新失敗");
        when(history.finish(eq(7L), eq("FAILED"), any(), any(), any())).thenThrow(unavailable);
        var error = assertThrows(IllegalStateException.class, () -> importService.publish(7L, CHECK, COUNTS));
        assertArrayEquals(new Throwable[] { unavailable }, error.getSuppressed());
        importService.fail(3L, COUNTS, "INPUT", "取得失敗");
        verify(publication, never()).release(3L);
    }

    /** 指定なしと履歴の版を区別し、未公開のときに食品や成分を読まない。 */
    @Test
    void readsOnlyAnAvailableVersion() {
        var reference = new FoodReferenceService(versions, foods, details, categories, nutrients);
        assertTrue(reference.findCurrent("01001").isEmpty());
        verify(foods, never()).findReleased(any(), any());
        when(versions.findReleased(9L)).thenReturn(new FoodVersionInfo(9L, 7L, "版", "2023-04",
                DAY, DAY, 2, "出典", "url", "layout", null, 1, "ARCHIVED", DAY.atStartOfDay()));
        when(foods.findReleased(9L, "01001")).thenReturn(food(9L, "100"));
        assertEquals(9L, reference.findAtVersion(9L, "01001").orElseThrow().version().versionId());
        verify(details).findReleased(9L, "01001");
        assertTrue(reference.findAtVersion(9L, "01002").isEmpty());
    }

    /**
     * 数値境界と版の検証用に架空の食品を用意する。
     *
     * @param id
     *     版ID
     * @param weight
     *     基準重量
     * @return 食品行
     */
    private FoodMt food(long id, String weight) {
        return new FoodMt(id, "01001", "01", "0001", "試験", "試験", null, new BigDecimal(weight), 0, null);
    }
}
