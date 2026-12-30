package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.ibatis.executor.keygen.Jdbc3KeyGenerator;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ResultMapping;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import jp.co.ha.db.dto.AnalysisMeal;
import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.dto.FavoriteFoodItem;
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.dto.MealItem;
import jp.co.ha.db.entity.FavoriteFood;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.Meal;
import jp.co.ha.db.entity.MealDetail;
import jp.co.ha.db.entity.MealNutrition;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.entity.NutritionGoal;

/**
 * 食品関連の実 XML の採番先、引数と結果の列順、状態を限定する条件を検証する。
 *
 * @version 1.0.0
 */
public class FoodMapperTest {

    /** 登録行のプロパティを識別できる日付 */
    private static final LocalDate DAY = LocalDate.of(2026, 3, 27);
    /** 本番の Mapper インターフェースと同名 XML を読み込む構成 */
    private static final FoodCitation SOURCE = new FoodCitation("原表", DAY, null, 1, "出典", "url");
    /** Mapper の登録先 */
    private final Configuration configuration = new Configuration();

    /** 追加したすべての Mapper を検証対象にする。 */
    public FoodMapperTest() {
        for (var type : List.of(FoodImportHistoryMapper.class,
                FoodMtMapper.class, FoodCategoryMtMapper.class, NutrientMtMapper.class, FoodNutritionMtMapper.class,
                MealMapper.class, MealDetailMapper.class, MealNutritionMapper.class, FavoriteFoodMapper.class,
                NutritionGoalMapper.class)) {
            configuration.addMapper(type);
            for (var method : type.getDeclaredMethods()) {
                assertTrue(configuration.hasStatement(type.getName() + "." + method.getName()));
            }
        }
    }

    /** 採番先、実行ID、取得元と成分表の版、配置日と更新日の混同を防ぐ。 */
    @Test
    void bindsSourceAndEditionSeparately() {
        var history = new FoodImportHistory("request", 3L, 2L, "event", "bucket", "key", "name", DAY);
        generated(FoodImportHistoryMapper.class, "importId");
        assertNull(history.getImportId());
        bindings(FoodImportHistoryMapper.class, "insert", history,
                "request", 3L, 2L, "event", "bucket", "key", "name", DAY);
        history.setImportId(7L);
        assertEquals(7L, history.getImportId());
        bindings(FoodImportHistoryMapper.class, "recordChecksum",
                Map.of("importId", 7L, "sha256", "digest", "source", SOURCE),
                "digest", "原表", DAY, null, 1, "出典", "url", 7L);
        assertThrows(IllegalArgumentException.class, () -> new FoodImportCounts(10, 1, 4, -1));
        var counts = new FoodImportCounts(10, 1, 4, 6);
        var sql = bindings(FoodImportHistoryMapper.class, "finish", Map.of("importStatus", "FAILED",
                "counts", counts, "errorLocation", "A1", "errorReason", "失敗", "importId", 7L),
                "FAILED", 10, 1, 4, 6, "A1", "失敗", 7L);
        assertTrue(sql.endsWith("WHERE IMPORT_ID = ? AND IMPORT_STATUS = 'RUNNING'"));
    }

    /** 複合キーを含めた順序とゼロ・未測定の別個のバインドを確認する。 */
    @Test
    void bindsEveryRowAndKeepsNullAmounts() {
        bindings(FoodCategoryMtMapper.class, "insert",
                Map.of("rows", List.of(new FoodCategoryMt("01", "群")), "source", SOURCE),
                "01", "群", "原表", DAY, null, 1, "出典", "url");
        var food = new FoodMt("01001", "01", "0001", "試験　生", "試験 生",
                "生", BigDecimal.TEN, 4, "注記");
        bindings(FoodMtMapper.class, "insert", Map.of("rows", List.of(food)),
                "01001", "01", "0001", "試験　生", "試験 生", "生", BigDecimal.TEN, 4, "注記");
        var nutrient = new NutrientMt("PROT-", "たんぱく質", "g", 1, 2);
        bindings(NutrientMtMapper.class, "insert", Map.of("rows", List.of(nutrient)),
                "PROT-", "たんぱく質", "g", 1, 2);
        var zero = new FoodNutritionMt("01001", "PROT-", BigDecimal.ZERO, "0", "ZERO", null, false);
        var absent = new FoodNutritionMt("01002", "PROT-", null, "-", "UNMEASURED", null, false);
        bindings(FoodNutritionMtMapper.class, "insert", Map.of("rows", List.of(zero, absent)),
                "01001", "PROT-", BigDecimal.ZERO, "0", "ZERO", null, false,
                "01002", "PROT-", null, "-", "UNMEASURED", null, false);
    }

    /** 通常照会と履歴照会の分岐、処理権と開始世代の照合が消えないことを確認する。 */
    @Test
    void guardsRefreshAndReadsAllTables() {
        for (var mapper : List.of(FoodNutritionMtMapper.class, FoodMtMapper.class,
                NutrientMtMapper.class, FoodCategoryMtMapper.class)) {
            assertTrue(bindings(mapper, "deleteAll", Map.of()).matches("DELETE FROM [A-Z_]+"));
        }
        var details = bindings(FoodNutritionMtMapper.class, "findByFoodNo", Map.of("foodNo", "01001"), "01001");
        assertTrue(details.contains("ON N.NUTRIENT_CODE = D.NUTRIENT_CODE"));
        assertTrue(details.endsWith("ORDER BY N.DISPLAY_ORDER ASC"));
        assertTrue(bindings(FoodImportHistoryMapper.class, "lockForExport", Map.of()).endsWith("FOR UPDATE"));
        assertTrue(bindings(FoodCategoryMtMapper.class, "findAll", Map.of()).endsWith("ORDER BY CATEGORY_CODE ASC"));
        assertTrue(bindings(FoodMtMapper.class, "findAll", Map.of()).endsWith("ORDER BY FOOD_NO ASC"));
        assertTrue(bindings(FoodNutritionMtMapper.class, "findAll", Map.of())
                .endsWith("ORDER BY FOOD_NO ASC, NUTRIENT_CODE ASC"));
        result(FoodCategoryMtMapper.class, "findAll", FoodCategoryMt.class);
        result(FoodMtMapper.class, "findAll", FoodMt.class);
        result(FoodNutritionMtMapper.class, "findAll", FoodNutritionMt.class);
    }

    /** 各コンストラクタ引数に対する列名・型・順序を照合する。 */
    @Test
    void mapsAllResultColumns() {
        result(FoodImportHistoryMapper.class, "findResult", FoodImportResult.class);
        result(FoodCategoryMtMapper.class, "findSource", FoodCitation.class);
        result(FoodCategoryMtMapper.class, "countFoods", FoodCount.class);
        result(FoodMtMapper.class, "findByFoodNo", FoodMt.class);
        result(NutrientMtMapper.class, "findAll", NutrientMt.class);
        result(FoodNutritionMtMapper.class, "findByFoodNo", FoodNutrient.class);
        result(FoodNutritionMtMapper.class, "countByStatus", FoodCount.class);
    }

    /** 名称はワイルドカードを使わず、食品単位でページングして成分を一括取得する。 */
    @Test
    void searchesCurrentFoods() {
        var sql = bindings(FoodMtMapper.class, "search", Map.of("name", "%_",
                "category", "01", "offset", 20L, "limit", 21), "01", "%_", 20L, 21);
        assertTrue(sql.contains("WHERE CATEGORY_CODE = ? AND LOCATE("));
        assertTrue(sql.endsWith("ORDER BY FOOD_NO ASC LIMIT ?, ?"));
        var all = bindings(FoodMtMapper.class, "search", Map.of(
                "offset", 0L, "limit", 21), 0L, 21);
        assertTrue(all.contains("FROM FOOD_MT ORDER BY FOOD_NO ASC"));
        var summary = bindings(FoodNutritionMtMapper.class, "findSummary", Map.of(
                "foodNos", List.of("01001", "01002"), "codes", List.of("FAT-", "PROT-")),
                "01001", "01002", "FAT-", "PROT-");
        assertTrue(summary.contains("ON N.NUTRIENT_CODE = D.NUTRIENT_CODE"));
        assertTrue(summary.endsWith("ORDER BY D.FOOD_NO ASC, N.DISPLAY_ORDER ASC"));
        result(FoodMtMapper.class, "search", FoodMt.class);
        result(FoodNutritionMtMapper.class, "findSummary", FoodNutrient.class);
    }

    /** 食事の採番、更新世代、所有者、区分と親単位のページ境界を確認する。 */
    @Test
    void bindsMealAndOwner() {
        var meal = new Meal(null, 7, DAY, "LUNCH", null, 2);
        generated(MealMapper.class, "mealId");
        bindings(MealMapper.class, "insert", meal, 7L, DAY, "LUNCH", null);
        meal.setMealId(11L);
        assertEquals(11L, meal.getMealId());
        assertTrue(bindings(MealMapper.class, "update", meal, DAY, "LUNCH", null, 7L, 11L, 2L)
                .contains("SEQ_USER_ID = ? AND MEAL_ID = ? AND DELETE_FLAG = FALSE AND REVISION = ?"));
        bindings(MealMapper.class, "delete", Map.of("seqUserId", 7L, "mealId", 11L, "revision", 2L), 7L, 11L, 2L);
        var query = Map.of("seqUserId", 7L, "from", DAY, "to", DAY, "mealType", "DINNER", "offset", 20L, "limit", 21);
        assertTrue(bindings(MealMapper.class, "history", query, 7L, DAY, DAY, "DINNER", 21, 20L)
                .endsWith("MEAL_ID DESC LIMIT ? OFFSET ?"));
        assertEquals(Meal.class, configuration.getMappedStatement(MealMapper.class.getName() + ".find")
                .getResultMaps().getFirst().getType());
    }

    /** 明細の所属、保存成分の列順、空の一覧の安全性を確認する。 */
    @Test
    void bindsMealItemsAndValues() {
        var weight = new BigDecimal("150.1");
        var detail = new MealDetail(null, 11, 1, "01039", "試験", "ゆで", weight,
                "01", "群", BigDecimal.TEN, SOURCE);
        generated(MealDetailMapper.class, "detailId");
        bindings(MealDetailMapper.class, "insert", detail, 11L, 1, "01039", "試験", "ゆで", weight,
                "01", "群", BigDecimal.TEN, "原表", DAY, null, 1, "出典", "url");
        detail.setDetailId(15L);
        bindings(MealDetailMapper.class, "update", Map.of("seqUserId", 7L, "detail", detail),
                1, weight, 11L, 15L, "01039", 7L);
        var nutrient = new MealNutrition(11, 15, "NA", "成分", "mg", 0, 1, null, "Tr", null, "TRACE", null, false);
        bindings(MealNutritionMapper.class, "insert", Map.of("rows", List.of(nutrient)),
                11L, 15L, "NA", "成分", "mg", 0, 1, null, "Tr", null, "TRACE", null, false);
        for (var mapper : List.of(MealDetailMapper.class, MealNutritionMapper.class)) {
            var method = mapper.equals(MealDetailMapper.class) ? "findItems" : "findValues";
            assertTrue(bindings(mapper, method, Map.of("seqUserId", 7L, "mealIds", List.of()), 7L)
                    .contains("M.DELETE_FLAG = FALSE AND 1 = 0"));
            bindings(mapper, method, Map.of("seqUserId", 7L, "mealIds", List.of(11L, 12L)), 7L, 11L, 12L);
        }
        assertTrue(bindings(MealDetailMapper.class, "delete",
                Map.of("seqUserId", 7L, "mealId", 11L, "detailId", 15L),
                11L, 15L, 7L).contains("SEQ_USER_ID = ? AND DELETE_FLAG = FALSE"));
        assertTrue(bindings(MealNutritionMapper.class, "updateAmounts",
                Map.of("seqUserId", 7L, "mealId", 11L, "detailId", 15L, "rows", List.of(nutrient)),
                "NA", null, 11L, 15L, "NA", 7L).contains("SEQ_USER_ID = ? AND DELETE_FLAG = FALSE"));
        result(MealDetailMapper.class, "findItems", MealItem.class);
        var columns = configuration.getMappedStatement(MealNutritionMapper.class.getName() + ".findValues")
                .getResultMaps().getFirst().getConstructorResultMappings();
        assertEquals(List.of("MEAL_ID", "DETAIL_ID", "NUTRIENT_CODE", "NUTRIENT_NAME", "UNIT", "DISPLAY_SCALE",
                "DISPLAY_ORDER", "BASE_AMOUNT", "RAW_VALUE", "AMOUNT", "VALUE_STATUS", "NOTE_MARK", "ENERGY_USED"),
                columns.stream().map(ResultMapping::getColumn).toList());
    }

    /** 期間、所有者、欠損を含む登録値と適用履歴のバインド順を照合する。 */
    @Test
    void bindsNutritionPeriodAndTargets() {
        var to = DAY.plusDays(6);
        var period = Map.of("seqUserId", 7L, "from", DAY, "to", to);
        String filter = "M.SEQ_USER_ID = ? AND M.DELETE_FLAG = FALSE AND M.MEAL_DATE BETWEEN ? AND ?";
        var meals = bindings(MealMapper.class, "findAnalysisMeals", period, 7L, DAY, to);
        assertTrue(meals.contains("MEAL_ID, M.MEAL_DATE, M.REVISION FROM MEAL M WHERE " + filter));
        assertTrue(meals.endsWith("ORDER BY M.MEAL_DATE, M.MEAL_ID"));
        result(MealMapper.class, "findAnalysisMeals", AnalysisMeal.class);
        assertTrue(bindings(MealDetailMapper.class, "countByDate", period, 7L, DAY, to).contains(filter));
        assertTrue(bindings(MealNutritionMapper.class, "sumByDateAndStatus", period, 7L, DAY, to).contains(filter));
        result(MealDetailMapper.class, "countByDate", DailyMealCount.class);
        result(MealNutritionMapper.class, "sumByDateAndStatus", DailyNutrientSum.class);
        result(NutritionGoalMapper.class, "findEffective", NutritionGoal.class);
        assertTrue(bindings(NutritionGoalMapper.class, "findEffective", period, 7L, to, 7L, DAY, DAY)
                .contains("ORDER BY EFFECTIVE_FROM ASC"));
        var goal = new NutritionGoal(7, DAY, BigDecimal.TEN, BigDecimal.ONE, null, new BigDecimal("3.2"));
        assertTrue(bindings(NutritionGoalMapper.class, "save", goal, 7L, DAY, BigDecimal.TEN, BigDecimal.ONE,
                null, new BigDecimal("3.2")).contains("ON DUPLICATE KEY UPDATE"));
    }

    /** 同一番号の再登録時に日時と版を変えず、本人分だけを取得・解除する。 */
    @Test
    void scopesFavoriteFoods() {
        var favorite = new FavoriteFood(7, "01039", "試験");
        assertTrue(bindings(FavoriteFoodMapper.class, "register", favorite, 7L, "01039", "試験")
                .endsWith("ON DUPLICATE KEY UPDATE FOOD_NAME = FOOD_NAME"));
        bindings(FavoriteFoodMapper.class, "delete", Map.of("seqUserId", 7L, "foodNo", "01039"), 7L, "01039");
        assertTrue(bindings(FavoriteFoodMapper.class, "findPage",
                Map.of("seqUserId", 7L, "limit", 21, "offset", 0L), 7L, 21, 0L)
                .contains("LEFT OUTER JOIN FOOD_MT"));
        result(FavoriteFoodMapper.class, "findPage", FavoriteFoodItem.class);
    }

    /**
     * JDBC が採番したキーの書き戻し先を確認する。
     *
     * @param mapper
     *     登録用 Mapper
     * @param property
     *     採番先
     */
    private void generated(Class<?> mapper, String property) {
        var insert = configuration.getMappedStatement(mapper.getName() + ".insert");
        assertInstanceOf(Jdbc3KeyGenerator.class, insert.getKeyGenerator());
        assertArrayEquals(new String[] { property }, insert.getKeyProperties());
    }

    /**
     * foreach が追加した引数を含め、実際に値を解決して渡し順を照合する。
     *
     * @param mapper
     *     検査対象
     * @param method
     *     SQL ID
     * @param parameters
     *     Mapper の引数
     * @param expected
     *     期待する値
     * @return 空白をまとめた SQL
     */
    private String bindings(Class<?> mapper, String method, Object parameters, Object... expected) {
        BoundSql bound = configuration.getMappedStatement(mapper.getName() + "." + method).getBoundSql(parameters);
        var object = SystemMetaObject.forObject(parameters);
        var actual = bound.getParameterMappings().stream().map(mapping -> {
            String name = mapping.getProperty();
            return bound.hasAdditionalParameter(name) ? bound.getAdditionalParameter(name) : object.getValue(name);
        }).toList();
        assertEquals(Arrays.asList(expected), actual);
        return bound.getSql().replaceAll("\\s+", " ").trim();
    }

    /**
     * 結果型のコンポーネントを XML と照合する。
     *
     * @param mapper
     *     参照用 Mapper
     * @param method
     *     SQL ID
     * @param type
     *     取得するレコード型
     */
    private void result(Class<?> mapper, String method, Class<?> type) {
        var map = configuration.getMappedStatement(mapper.getName() + "." + method).getResultMaps().getFirst();
        assertEquals(type, map.getType());
        var fields = type.getRecordComponents();
        List<ResultMapping> args = map.getConstructorResultMappings();
        assertEquals(fields.length, args.size());
        List<Object> values = new ArrayList<>();
        for (int i = 0; i < fields.length; i++) {
            if (fields[i].getType() == FoodCitation.class) {
                assertTrue(args.get(i).getNestedResultMapId().endsWith(".CitationMap"));
                values.add(SOURCE);
                continue;
            }
            assertEquals(fields[i].getName().replaceAll("([A-Z])", "_$1").toUpperCase(Locale.ROOT),
                    args.get(i).getColumn());
            Class<?> fieldType = fields[i].getType();
            assertEquals(fieldType, args.get(i).getJavaType());
            // 同じ型の識別子や日付を区別し、NULL 許容の成分値と終了日時も通す。
            values.add(Map.of(String.class, "列" + i, Long.class, i + 10L, long.class, i + 20L,
                    Integer.class, i + 30, int.class, i + 40, boolean.class, true,
                    LocalDate.class, DAY.plusDays(i)).get(fieldType));
        }
        List<Class<?>> types = args.stream().<Class<?>>map(ResultMapping::getJavaType).toList();
        var row = configuration.getObjectFactory().create(type, types, values);
        var mapped = SystemMetaObject.forObject(row);
        for (int i = 0; i < fields.length; i++) {
            assertEquals(values.get(i), mapped.getValue(fields[i].getName()));
        }
    }
}
