package jp.co.ha.db.mapper;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.ibatis.executor.keygen.Jdbc3KeyGenerator;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.ResultMapping;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import jp.co.ha.db.dto.DailyMealCount;
import jp.co.ha.db.dto.DailyNutrientSum;
import jp.co.ha.db.dto.FoodComparison;
import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.dto.FoodNutrient;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.dto.FavoriteFoodItem;
import jp.co.ha.db.dto.MealItem;
import jp.co.ha.db.entity.FavoriteFood;
import jp.co.ha.db.entity.Meal;
import jp.co.ha.db.entity.MealDetail;
import jp.co.ha.db.entity.MealNutrition;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.FoodPublication;
import jp.co.ha.db.entity.FoodVersion;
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
    private final Configuration configuration = new Configuration();

    /** 追加したすべての Mapper を検証対象にする。 */
    public FoodMapperTest() {
        for (var type : List.of(FoodImportHistoryMapper.class, FoodVersionMapper.class, FoodPublicationMapper.class,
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
        var version = new FoodVersion(7L, "版", "2023-04", DAY.minusDays(1), DAY, 2,
                "出典", "url", "layout", "備考");
        generated(FoodImportHistoryMapper.class, "importId");
        generated(FoodVersionMapper.class, "version.versionId");
        assertNull(history.getImportId());
        assertNull(version.getVersionId());
        bindings(FoodImportHistoryMapper.class, "insert", history,
                "request", 3L, 2L, "event", "bucket", "key", "name", DAY);
        bindings(FoodVersionMapper.class, "insert", Map.of("version", version, "generation", 13L),
                7L, 13L, "版", "2023-04", DAY.minusDays(1), DAY, 2, "出典", "url", "layout", "備考");
        history.setImportId(7L);
        version.setVersionId(9L);
        assertEquals(7L, history.getImportId());
        assertEquals(9L, version.getVersionId());
        assertThrows(IllegalArgumentException.class, () -> new FoodImportCounts(10, 1, 2, 3, 4, 5, -1));
        var counts = new FoodImportCounts(10, 1, 2, 3, 4, 5, 6);
        var sql = bindings(FoodImportHistoryMapper.class, "finish", Map.of("importStatus", "FAILED",
                "counts", counts, "errorLocation", "A1", "errorReason", "失敗", "importId", 7L),
                "FAILED", 10, 1, 2, 3, 4, 5, 6, "FAILED", "A1", "失敗", 7L);
        assertTrue(sql.endsWith("WHERE IMPORT_ID = ? AND IMPORT_STATUS = 'RUNNING'"));
    }

    /** 複合キーを含めた順序とゼロ・未測定の別個のバインドを確認する。 */
    @Test
    void bindsEveryRowAndKeepsNullAmounts() {
        bindings(FoodCategoryMtMapper.class, "insert", Map.of("rows", List.of(new FoodCategoryMt(7L, "01", "群"))),
                7L, "01", "群");
        var food = new FoodMt(7L, "01001", "01", "0001", "試験　生", "試験 生",
                "生", BigDecimal.TEN, 4, "注記");
        bindings(FoodMtMapper.class, "insert", Map.of("rows", List.of(food)),
                7L, "01001", "01", "0001", "試験　生", "試験 生", "生", BigDecimal.TEN, 4, "注記");
        var nutrient = new NutrientMt(7L, "PROT-", "たんぱく質", "g", 1, 2);
        bindings(NutrientMtMapper.class, "insert", Map.of("rows", List.of(nutrient)),
                7L, "PROT-", "たんぱく質", "g", 1, 2);
        var zero = new FoodNutritionMt(7L, "01001", "PROT-", BigDecimal.ZERO, "0", "ZERO", null, false);
        var absent = new FoodNutritionMt(7L, "01002", "PROT-", null, "-", "UNMEASURED", null, false);
        bindings(FoodNutritionMtMapper.class, "insert", Map.of("rows", List.of(zero, absent)),
                7L, "01001", "PROT-", BigDecimal.ZERO, "0", "ZERO", null, false,
                7L, "01002", "PROT-", null, "-", "UNMEASURED", null, false);
    }

    /** 通常照会と履歴照会の分岐、処理権と開始世代の照合が消えないことを確認する。 */
    @Test
    void guardsPublicationAndHistory() {
        assertTrue(bindings(FoodPublicationMapper.class, "lock", Map.of()).endsWith("FOR UPDATE"));
        var claim = bindings(FoodPublicationMapper.class, "claim", Map.of("importId", 9L), 9L, 9L);
        assertTrue(claim.contains("ACTIVE_IMPORT_ID IS NULL"));
        assertTrue(claim.contains("IMPORT_ID = ? AND IMPORT_STATUS = 'RUNNING'"));
        var version = new FoodVersionInfo(8L, 9L, "版", "2023-04", DAY, DAY, 3, "出典", "url", "layout",
                null, 5L, "STAGING", null);
        var publish = bindings(FoodPublicationMapper.class, "publish", version, 8L, DAY, 3, 9L, 5L);
        assertTrue(publish.endsWith("AND ACTIVE_IMPORT_ID = ? AND GENERATION = ?"));
        var release = bindings(FoodPublicationMapper.class, "release", Collections.singletonMap("importId", null),
                (Object) null);
        assertTrue(release.endsWith("AND ACTIVE_IMPORT_ID = ?"));
        var current = bindings(FoodVersionMapper.class, "findReleased", Collections.singletonMap("versionId", null));
        assertTrue(current.contains("ON P.VERSION_ID = V.VERSION_ID"));
        assertTrue(current.endsWith("AND V.VERSION_STATUS = 'PUBLISHED'"));
        var history = bindings(FoodVersionMapper.class, "findReleased", Map.of("versionId", 8L), 8L);
        assertTrue(history.endsWith("V.VERSION_ID = ? AND V.VERSION_STATUS IN ('PUBLISHED', 'ARCHIVED')"));
        var details = bindings(FoodNutritionMtMapper.class, "findReleased",
                Map.of("versionId", 8L, "foodNo", "01001"), 8L, "01001");
        assertTrue(details.contains("ON N.VERSION_ID = D.VERSION_ID AND N.NUTRIENT_CODE = D.NUTRIENT_CODE"));
        assertTrue(details.endsWith("ORDER BY N.DISPLAY_ORDER ASC"));
    }

    /** 取込の成功行だけをロックし、全マスタで版指定と一意な出力順を維持する。 */
    @Test
    void exportsOnlyTheRequestedVersion() {
        String lock = bindings(FoodImportHistoryMapper.class, "lockExportDate", Map.of("importId", 42L), 42L);
        assertTrue(lock.contains("H.TARGET_DATE = T.TARGET_DATE"));
        assertTrue(lock.contains("T.IMPORT_ID = ? AND T.IMPORT_STATUS = 'PUBLISHED' AND H.IMPORT_STATUS = 'PUBLISHED'"));
        assertTrue(lock.endsWith("ORDER BY V.START_GENERATION LIMIT 1 ) FOR UPDATE"));
        var version = Map.of("versionId", 7L);
        assertTrue(bindings(FoodCategoryMtMapper.class, "findByVersion", version, 7L)
                .endsWith("WHERE VERSION_ID = ? ORDER BY CATEGORY_CODE ASC"));
        assertTrue(bindings(FoodMtMapper.class, "findByVersion", version, 7L)
                .endsWith("WHERE VERSION_ID = ? ORDER BY FOOD_NO ASC"));
        assertTrue(bindings(FoodNutritionMtMapper.class, "findByVersion", version, 7L)
                .endsWith("WHERE VERSION_ID = ? ORDER BY FOOD_NO ASC, NUTRIENT_CODE ASC"));
        result(FoodCategoryMtMapper.class, "findByVersion", FoodCategoryMt.class);
        result(FoodMtMapper.class, "findByVersion", FoodMt.class);
        result(FoodNutritionMtMapper.class, "findByVersion", FoodNutritionMt.class);
    }

    /** 各コンストラクタ引数に対する列名・型・順序を照合する。 */
    @Test
    void mapsAllResultColumns() {
        result(FoodImportHistoryMapper.class, "findResult", FoodImportResult.class);
        result(FoodPublicationMapper.class, "lock", FoodPublication.class);
        result(FoodVersionMapper.class, "findReleased", FoodVersionInfo.class);
        result(FoodVersionMapper.class, "findStaging", FoodVersionInfo.class);
        result(FoodCategoryMtMapper.class, "countFoods", FoodCount.class);
        result(FoodMtMapper.class, "findReleased", FoodMt.class);
        result(FoodMtMapper.class, "compare", FoodComparison.class);
        String sql = bindings(FoodMtMapper.class, "compare", Map.of("currentId", 7L, "previousId", 4L),
                4L, 7L, 4L, 4L, 7L);
        assertTrue(sql.contains("P.FOOD_NO = F.FOOD_NO"));
        assertTrue(sql.contains("V.NUTRIENT_CODE = N.NUTRIENT_CODE"));
        assertTrue(sql.contains("N.AMOUNT <=> V.AMOUNT"));
        result(NutrientMtMapper.class, "findByVersion", NutrientMt.class);
        result(FoodNutritionMtMapper.class, "findReleased", FoodNutrient.class);
        result(FoodNutritionMtMapper.class, "countByStatus", FoodCount.class);
    }

    /** 名称はワイルドカードを使わず、食品単位でページングして成分を一括取得する。 */
    @Test
    void searchesWithinTheSelectedVersion() {
        var sql = bindings(FoodMtMapper.class, "search", Map.of("versionId", 7L, "name", "%_",
                "category", "01", "offset", 20L, "limit", 21), 7L, "01", "%_", 20L, 21);
        assertTrue(sql.contains("WHERE VERSION_ID = ? AND CATEGORY_CODE = ? AND LOCATE("));
        assertTrue(sql.endsWith("ORDER BY FOOD_NO ASC LIMIT ?, ?"));
        var all = bindings(FoodMtMapper.class, "search", Map.of("versionId", 7L,
                "offset", 0L, "limit", 21), 7L, 0L, 21);
        assertTrue(all.contains("WHERE VERSION_ID = ? ORDER BY FOOD_NO ASC"));
        var summary = bindings(FoodNutritionMtMapper.class, "findSummary", Map.of("versionId", 7L,
                "foodNos", List.of("01001", "01002"), "codes", List.of("FAT-", "PROT-")),
                7L, "01001", "01002", "FAT-", "PROT-");
        assertTrue(summary.contains("ON N.VERSION_ID = D.VERSION_ID AND N.NUTRIENT_CODE = D.NUTRIENT_CODE"));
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
        var detail = new MealDetail(null, 11, 1, 3, "01039", "試験", "ゆで", weight);
        generated(MealDetailMapper.class, "detailId");
        bindings(MealDetailMapper.class, "insert", detail, 11L, 1, 3L, "01039", "試験", "ゆで", weight);
        detail.setDetailId(15L);
        bindings(MealDetailMapper.class, "update", Map.of("seqUserId", 7L, "detail", detail),
                1, weight, 11L, 15L, 3L, "01039", 7L);
        var nutrient = new MealNutrition(11, 15, "NA", "成分", "mg", 0, 1, null, "TRACE", null, false);
        bindings(MealNutritionMapper.class, "insert", Map.of("rows", List.of(nutrient)),
                11L, 15L, "NA", "成分", "mg", 0, 1, null, "TRACE", null, false);
        for (var mapper : List.of(MealDetailMapper.class, MealNutritionMapper.class)) {
            var method = mapper.equals(MealDetailMapper.class) ? "findItems" : "findValues";
            assertTrue(bindings(mapper, method, Map.of("seqUserId", 7L, "mealIds", List.of()), 7L)
                    .contains("M.DELETE_FLAG = FALSE AND 1 = 0"));
            bindings(mapper, method, Map.of("seqUserId", 7L, "mealIds", List.of(11L, 12L)), 7L, 11L, 12L);
            assertTrue(bindings(mapper, "delete", Map.of("seqUserId", 7L, "mealId", 11L, "detailId", 15L),
                    11L, 15L, 7L).contains("SEQ_USER_ID = ? AND DELETE_FLAG = FALSE"));
        }
        result(MealDetailMapper.class, "findItems", MealItem.class);
        var columns = configuration.getMappedStatement(MealNutritionMapper.class.getName() + ".findValues")
                .getResultMaps().getFirst().getConstructorResultMappings();
        assertEquals(List.of("MEAL_ID", "DETAIL_ID", "NUTRIENT_CODE", "NUTRIENT_NAME", "UNIT", "DISPLAY_SCALE",
                "DISPLAY_ORDER", "AMOUNT", "VALUE_STATUS", "NOTE_MARK", "ENERGY_USED"),
                columns.stream().map(ResultMapping::getColumn).toList());
    }

    /** 期間、所有者、欠損を含む登録値と適用履歴のバインド順を照合する。 */
    @Test
    void bindsNutritionPeriodAndTargets() {
        var to = DAY.plusDays(6);
        var period = Map.of("seqUserId", 7L, "from", DAY, "to", to);
        String filter = "M.SEQ_USER_ID = ? AND M.DELETE_FLAG = FALSE AND M.MEAL_DATE BETWEEN ? AND ?";
        assertTrue(bindings(MealDetailMapper.class, "countByDateAndVersion", period, 7L, DAY, to).contains(filter));
        assertTrue(bindings(MealNutritionMapper.class, "sumByDateAndStatus", period, 7L, DAY, to).contains(filter));
        result(MealDetailMapper.class, "countByDateAndVersion", DailyMealCount.class);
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
        var favorite = new FavoriteFood(7, "01039", 3);
        assertTrue(bindings(FavoriteFoodMapper.class, "register", favorite, 7L, "01039", 3L)
                .endsWith("ON DUPLICATE KEY UPDATE VERSION_ID = VERSION_ID"));
        bindings(FavoriteFoodMapper.class, "delete", Map.of("seqUserId", 7L, "foodNo", "01039"), 7L, "01039");
        assertTrue(bindings(FavoriteFoodMapper.class, "findPage",
                Map.of("versionId", 3L, "seqUserId", 7L, "limit", 21, "offset", 0L), 3L, 7L, 21, 0L)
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
