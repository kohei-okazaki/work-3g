package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.food.dto.FoodChunk;

/**
 * 文部科学省の本表第2章を手元で明示指定した場合だけ実行する検算。<br>
 * 期待値は2026年3月27日訂正分の調査結果による。
 *
 * @version 1.0.0
 */
public class FoodTableOriginalIT {

    /**
     * 配布表そのものを照合し、解析中のヒープの観測最大値を記録する。
     *
     * @throws IOException
     *     指定した原本が開けない場合
     */
    @Test
    void verifiesOriginal() throws IOException {
        var path = Path.of(System.getProperty("food.table.path"));
        var memory = ManagementFactory.getMemoryMXBean();
        var peak = new AtomicLong();
        FoodTableParser.Result result;
        try (var sampler = Executors.newSingleThreadScheduledExecutor()) {
            sampler.scheduleAtFixedRate(() -> peak.accumulateAndGet(memory.getHeapMemoryUsage().getUsed(), Math::max),
                    0, 10, TimeUnit.MILLISECONDS);
            result = new FoodTableParser().parse(Files.newInputStream(path), 42L);
        }
        System.out.printf("HEAP observed=%d limit=%d bytes%n", peak.get(), Runtime.getRuntime().maxMemory());
        assertTrue(result.errors().isEmpty(), () -> result.errors().stream().limit(5).toList().toString());
        assertEquals(2538, result.readCount());
        assertEquals(13, result.excludedCount());
        assertEquals(0, result.errorCount());
        var chunk = result.chunk();
        assertEquals(18, chunk.categories().size());
        assertEquals(53, chunk.nutrients().size());
        assertEquals(134514, chunk.values().size());
        assertEquals(2538, chunk.foods().size());
        assertEquals("18039", chunk.foods().getLast().foodNo());
        var first = chunk.foods().getFirst();
        assertEquals("01", first.categoryCode());
        assertEquals("01001", first.foodNo());
        assertEquals("0001", first.indexNo());
        assertEquals("アマランサス　玄穀", first.foodName());
        assertNull(first.cookingState());
        assertEquals("生", chunk.foods().get(63 - 13).cookingState());
        assertEquals("ゆで", chunk.foods().get(64 - 13).cookingState());
        assertNull(chunk.foods().get(127 - 13).cookingState());
        assertTrue(chunk.foods().get(1895 - 13).remarks().contains("油で調理"));
        assertEquals(799, chunk.values().stream().filter(v -> v.energyUsed()
                && v.nutrientCode().equals("CHOAVLM")).count());
        assertEquals(1738, chunk.values().stream().filter(v -> v.energyUsed()
                && v.nutrientCode().equals("CHOAVLDF-")).count());
        assertEquals(List.of("20.3†", "18.5†", "14.0†"), chunk.values().stream()
                .filter(v -> "†".equals(v.noteMark())).map(v -> v.rawValue()).toList());

        check(chunk, "01001", "PROTCAA", "g", "ESTIMATED", "11.3");
        check(chunk, "01001", "VITA_RAE", "μg", "TRACE", null);
        check(chunk, "01001", "POLYL", "g", "UNMEASURED", null);
        check(chunk, "01001", "CHOCDF-", "g", "VALUE", "64.9");
        check(chunk, "01001", "CHOLE", "mg", "ESTIMATED_ZERO", "0");
        check(chunk, "01038", "ENERC_KCAL", "kcal", "VALUE", "249");
        check(chunk, "01038", "FIB-", "g", "ESTIMATED", "3.6");
        check(chunk, "01039", "ENERC_KCAL", "kcal", "VALUE", "95");
        check(chunk, "01039", "FIB-", "g", "ESTIMATED", "1.3");
        check(chunk, "04046", "ENERC_KCAL", "kcal", "VALUE", "184");
        check(chunk, "04046", "NACL_EQ", "g", "ZERO", "0.0");
        check(chunk, "17139", "FIB-", "g", "ESTIMATED_TRACE", null);
        check(chunk, "17139", "FAT-", "g", "TRACE", null);
        check(chunk, "06371", "ID", "μg", "NO_STANDARD", null);
        check(chunk, "03032", "FIB-", "g", "VALUE", "14.0");
        check(chunk, "03015", "CHOAVLM", "g", "VALUE", "105.9");
        check(chunk, "09020", "ID", "μg", "VALUE", "230000");
    }

    /**
     * 食品番号と成分識別子の両方で明細を特定し、定義の単位と値を照合する。
     *
     * @param chunk
     *     本表の変換結果
     * @param number
     *     食品番号
     * @param code
     *     成分識別子
     * @param unit
     *     成分単位
     * @param status
     *     原表の値の状態
     * @param amount
     *     定義桁での値。非数値のときは null
     */
    private void check(FoodChunk chunk, String number, String code, String unit, String status, String amount) {
        var nutrient = chunk.nutrients().stream().filter(n -> n.nutrientCode().equals(code)).findFirst().orElseThrow();
        var value = chunk.values().stream().filter(v -> v.foodNo().equals(number) && v.nutrientCode().equals(code))
                .findFirst().orElseThrow();
        assertEquals(unit, nutrient.unit());
        assertEquals(status, value.valueStatus());
        assertEquals(amount == null ? null : new BigDecimal(amount), value.amount());
    }
}
