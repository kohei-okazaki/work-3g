package jp.co.ha.api.food.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import jp.co.ha.api.ApiContract;
import jp.co.ha.api.Application;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.healthinfo.service.HealthApiKeyDigest;
import jp.co.ha.db.mapper.HealthApiKeyMapper;

/**
 * 配布用取込ジョブが登録した本表を一般 API から使い、原表の手計算と所有者の境界を確認する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, properties = {
        "spring.flyway.enabled=true", "logging.level.jp.co.ha=WARN" })
@ActiveProfiles("local")
public class NutritionWorkflowIT {

    /** 取込プロセスと API だけで共有する検証用 DB */
    private static final MySQLContainer mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1");
    /** 食品検索 */
    private static final String FOODS = "/api/{seq_user_id}/foods";
    /** 食品の詳細 */
    private static final String FOOD = FOODS + "/{food_no}";
    /** よく利用する食品の一覧 */
    private static final String FAVORITES = "/api/{seq_user_id}/favorite-foods";
    /** よく利用する食品への登録 */
    private static final String FAVORITE = FAVORITES + "/{food_no}";
    /** 食事登録 */
    private static final String MEALS = "/api/{seq_user_id}/meals";
    /** 食事の参照・修正・削除 */
    private static final String MEAL = MEALS + "/{meal_id}";
    /** 目標設定 */
    private static final String GOALS = "/api/{seq_user_id}/nutrition/goals";
    /** 期間集計 */
    private static final String SUMMARY = "/api/{seq_user_id}/nutrition/summary";
    /** 通知の外部送信を防ぐ */
    @MockitoBean
    private SlackApiComponent slack;
    /** 取込結果・応答の識別子の読取 */
    @Autowired
    private JsonMapper json;

    /**
     * API の起動前に専用の MySQL を指定する。
     *
     * @param registry
     *     データソースの設定先
     */
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        mysql.start();
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    /** 試験専用 DB を終了する。 */
    @AfterAll
    static void stopDatabase() {
        mysql.stop();
    }

    /**
     * 本表64行目のゆでうどんと399行目の糸引き納豆を1食として登録し、修正後も全期間で照合する。
     *
     * @param context
     *     実際の MVC 構成
     * @param jdbc
     *     架空の利用者を登録する接続
     * @param keys
     *     外部キーの保存先
     * @param directory
     *     試験プロファイルの一時領域
     * @throws Exception
     *     原本の取込または API の検証に失敗した場合
     */
    @Test
    void managesMealsFromImportedWorkbook(@Autowired WebApplicationContext context,
            @Autowired JdbcTemplate jdbc, @Autowired HealthApiKeyMapper keys, @TempDir Path directory) throws Exception {
        loadWorkbook(directory, "workflow");
        assertEquals(1L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY H
                JOIN BATCH_JOB_EXECUTION_PARAMS P ON P.JOB_EXECUTION_ID = H.JOB_EXECUTION_ID
                WHERE P.PARAMETER_NAME = 'run.id' AND P.PARAMETER_VALUE = 'workflow'
                  AND IS_UUID(H.REQUEST_ID) AND H.IMPORT_STATUS = 'SUCCESS'
                """, Long.class));
        jdbc.update("""
                INSERT INTO DASHBOARD_USER_INFO (SEQ_USER_ID, PASSWORD, MAIL_ADDRESS, PASSWORD_EXPIRE,
                    REG_DATE, UPDATE_DATE)
                VALUES (7, UUID(), 'a@example.invalid', '2099-01-01', NOW(), NOW()),
                       (8, UUID(), 'b@example.invalid', '2099-01-01', NOW(), NOW())
                """);
        String owner = issue(keys, 7);
        String other = issue(keys, 8);
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        var contract = new ApiContract();
        var search = mvc.perform(get(FOODS, 7).header("Api-Key", owner).param("name", "うどん").param("category_code", "01"))
                .andExpect(status().isOk()).andExpect(contract.matches(FOODS))
                .andExpect(jsonPath("$.data.source.version_id").doesNotExist())
                .andExpect(jsonPath("$.data.source.correction_date").value("2026-03-27")).andReturn();
        var found = json.readTree(search.getResponse().getContentAsByteArray()).at("/data/items");
        assertEquals("ゆで", find(found, "/food/food_no", "01039").at("/food/cooking_state").asString());
        mvc.perform(get(FOODS, 7).header("Api-Key", owner).param("name", "糸引き納豆"))
                .andExpect(status().isOk()).andExpect(contract.matches(FOODS))
                .andExpect(jsonPath("$.data.items[0].food.food_no").value("04046"));

        String date = LocalDate.now(ZoneId.of("Asia/Tokyo")).toString();
        String input = """
                {"date":"%s","meal_type":"LUNCH","items":[
                  {"food_no":"01039","selection_hash":"%s","weight_g":150},
                  {"food_no":"04046" ,"selection_hash":"%s","weight_g":50}]}
                """.formatted(date, selectionHash(mvc, owner, "01039"), selectionHash(mvc, owner, "04046"));
        var saved = mvc.perform(post(MEALS, 7).header("Api-Key", owner).contentType(MediaType.APPLICATION_JSON)
                .content(input)).andExpect(status().isOk()).andExpect(contract.matches(MEALS)).andReturn();
        long id = json.readTree(saved.getResponse().getContentAsByteArray()).at("/data/meal_id").longValue();
        mvc.perform(put(GOALS, 7).header("Api-Key", owner).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"energy_kcal":2000,"protein_g":50,"fat_g":60,"carbohydrate_g":210}
                        """)).andExpect(status().isOk()).andExpect(contract.matches(GOALS))
                .andExpect(jsonPath("$.data.effective_from").value(date));
        mvc.perform(put(FAVORITE, 7, "01039").header("Api-Key", owner).contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isOk()).andExpect(contract.matches(FAVORITE));
        loadWorkbook(directory, "refresh");
        assertEquals(2L, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY WHERE IMPORT_STATUS = 'SUCCESS'",
                Long.class));
        mvc.perform(get(FOOD, 7, "01039").header("Api-Key", owner))
                .andExpect(status().isOk()).andExpect(contract.matches(FOOD))
                .andExpect(jsonPath("$.data.food.selection_hash").isString())
                .andExpect(jsonPath("$.data.food.cooking_state").value("ゆで"));
        mvc.perform(get(FAVORITES, 7).header("Api-Key", owner).param("page", "0"))
                .andExpect(status().isOk()).andExpect(contract.matches(FAVORITES))
                .andExpect(jsonPath("$.data.items[0].food_no").value("01039"))
                .andExpect(jsonPath("$.data.items[0].food.version_id").doesNotExist());
        var detail = mvc.perform(get(MEAL, 7, id).header("Api-Key", owner))
                .andExpect(jsonPath("$.data.items[0].food.version_id").doesNotExist())
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL)).andReturn();
        var items = json.readTree(detail.getResponse().getContentAsByteArray()).at("/data/items");
        String edit = """
                {"date":"%s","meal_type":"LUNCH","revision":1,"items":[
                  {"detail_id":%d,"food_no":"01039","weight_g":100},
                  {"detail_id":%d,"food_no":"04046","weight_g":50}]}
                """.formatted(date, items.get(0).get("detail_id").longValue(),
                        items.get(1).get("detail_id").longValue());
        mvc.perform(get(SUMMARY, 8).header("Api-Key", other).param("period", "DAY").param("date", date))
                .andExpect(status().isOk()).andExpect(contract.matches(SUMMARY))
                .andExpect(jsonPath("$.data.recorded_days").value(0));
        for (var request : List.of(get(MEAL, 7, id), get(MEAL, 8, id),
                put(MEAL, 8, id).contentType(MediaType.APPLICATION_JSON).content(edit),
                delete(MEAL, 8, id).param("revision", "1"))) {
            mvc.perform(request.header("Api-Key", other)).andExpect(status().isBadRequest())
                    .andExpect(contract.matches(MEAL)).andExpect(jsonPath("$.data").doesNotExist());
        }
        checkTotals(mvc, contract, owner, date, false);
        mvc.perform(put(MEAL, 7, id).header("Api-Key", owner).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL)).andExpect(jsonPath("$.data.revision").value(2));
        mvc.perform(get(MEAL, 7, id).header("Api-Key", owner))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL))
                .andExpect(jsonPath("$.data.items[0].food.version_id").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].weight_g").value(100));
        checkTotals(mvc, contract, owner, date, true);
        mvc.perform(delete(MEAL, 7, id).header("Api-Key", owner).param("revision", "2"))
                .andExpect(status().isOk()).andExpect(contract.matches(MEAL));
        mvc.perform(get(SUMMARY, 7).header("Api-Key", owner).param("period", "DAY").param("date", date))
                .andExpect(status().isOk()).andExpect(contract.matches(SUMMARY))
                .andExpect(jsonPath("$.data.recorded_days").value(0));
    }

    /**
     * 現在の食品詳細から取得した確認値を使う。
     *
     * @param mvc
     *     API を呼び出すテストクライアント
     * @param owner
     *     所有者の試験用キー
     * @param foodNo
     *     食品番号
     * @return 食品選択時の確認値
     * @throws Exception
     *     API の呼出しまたは JSON の読取りに失敗した場合
     */
    private String selectionHash(MockMvc mvc, String owner, String foodNo) throws Exception {
        var response = mvc.perform(get(FOOD, 7, foodNo).header("Api-Key", owner))
                .andExpect(status().isOk()).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).at("/data/food/selection_hash").asString();
    }

    /**
     * 期間ごとに未丸めの摂取量、目標差と構成比を原表の手計算と照合する。
     *
     * @param mvc
     *     一般 API の入口
     * @param contract
     *     OpenAPI 契約
     * @param owner
     *     本人の試験用キー
     * @param date
     *     食事日
     * @param edited
     *     ゆでうどんを150gから100gに変更済みならtrue
     * @throws Exception
     *     集計の検証に失敗した場合
     */
    private void checkTotals(MockMvc mvc, ApiContract contract, String owner, String date, boolean edited) throws Exception {
        for (String period : List.of("DAY", "WEEK", "MONTH")) {
            var result = mvc.perform(get(SUMMARY, 7).header("Api-Key", owner).param("period", period).param("date", date))
                    .andExpect(status().isOk()).andExpect(contract.matches(SUMMARY))
                    .andExpect(jsonPath("$.data.recorded_days").value(1))
                    .andExpect(jsonPath("$.data.sources[0].calculated").value(true))
                    .andExpect(jsonPath("$.data.pfc.protein_pct").value(edited ? 21.4 : 19.2))
                    .andExpect(jsonPath("$.data.pfc.fat_pct").value(edited ? 24.0 : 19.9))
                    .andExpect(jsonPath("$.data.pfc.carbohydrate_pct").value(edited ? 54.6 : 60.8)).andReturn();
            var totals = json.readTree(result.getResponse().getContentAsByteArray()).at("/data/totals");
            var energy = find(totals, "/code", "ENERC_KCAL");
            assertEquals(edited ? 187 : 234.5, energy.get("total").asDouble());
            assertEquals(edited ? -1813 : -1766, energy.get("difference").asInt());
            assertEquals(edited ? 9.4 : 11.7, energy.get("achievement_rate").asDouble());
            assertEquals(edited ? 6.05 : 6.7, find(totals, "/code", "FIB-").get("total").asDouble());
        }
    }

    /**
     * 表示順に依存せず食品番号・成分コードで応答を照合する。
     *
     * @param rows
     *     検索結果または成分別合計
     * @param pointer
     *     識別子の JSON ポインター
     * @param code
     *     確認対象の識別子
     * @return 一致した行
     */
    private JsonNode find(JsonNode rows, String pointer, String code) {
        for (var row : rows) {
            if (code.equals(row.at(pointer).asString())) {
                return row;
            }
        }
        return fail("応答に該当行がありません " + code);
    }

    /**
     * 架空の利用者に栄養操作だけを許可した外部キーを用意する。
     *
     * @param keys
     *     保存用 Mapper
     * @param seqUserId
     *     所有者
     * @return 今回だけのキー
     */
    private String issue(HealthApiKeyMapper keys, long seqUserId) {
        String key = (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
        assertEquals(1, keys.insert(seqUserId, HealthApiKeyDigest.of(key), true, false, true));
        return key;
    }

    /**
     * 手元の原本だけをループバックで返し、別プロセスの取込ジョブで登録する。
     *
     * @param directory
     *     試験用プロファイルの保存先
     * @param runId
     *     初回と同日再取込を区別する実行 ID
     * @throws Exception
     *     原本の読取またはジョブの実行に失敗した場合
     */
    private void loadWorkbook(Path directory, String runId) throws Exception {
        String key = "foods/import/20260327-mxt_kagsei-mext-000029402_02.xlsx";
        byte[] bytes = Files.readAllBytes(Path.of(System.getProperty("food.table.path")));
        var credentials = directory.resolve("credentials");
        Files.writeString(credentials, "[test]\naws_access_key_id=" + UUID.randomUUID()
                + "\naws_secret_access_key=" + UUID.randomUUID() + "\n");
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/nutrition-test/" + key, exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.createContext("/nutrition-test", exchange -> {
            try (exchange) {
                String query = exchange.getRequestURI().getQuery();
                if (query == null || !query.contains("prefix=" + key)) {
                    exchange.sendResponseHeaders(403, -1);
                    return;
                }
                byte[] listing = ("<ListBucketResult><Contents><Key>" + key
                        + "</Key><ETag>original</ETag></Contents></ListBucketResult>").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, listing.length);
                exchange.getResponseBody().write(listing);
            }
        });
        server.start();
        try {
            var command = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-jar", "../ha-batch/target/batch-1.0.0.jar", "--spring.profiles.active=local",
                    "--spring.batch.job.name=nutritionImportBatchJob", "--aws.s3.backet=nutrition-test",
                    "--logging.config=" + Path.of("src/test/resources/logback-spring.xml").toUri(),
                    "--logging.level.root=WARN",
                    "run.id=" + runId);
            var env = command.environment();
            env.put("AWS_ENDPOINT_URL_S3", "http://127.0.0.1:" + server.getAddress().getPort());
            env.put("AWS_PROFILE", "test");
            env.put("AWS_SHARED_CREDENTIALS_FILE", credentials.toString());
            env.put("AWS_CONFIG_FILE", directory.resolve("config").toString());
            env.put("SPRING_DATASOURCE_URL", mysql.getJdbcUrl());
            env.put("SPRING_DATASOURCE_USERNAME", mysql.getUsername());
            env.put("SPRING_DATASOURCE_PASSWORD", mysql.getPassword());
            var process = command.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            try {
                assertTrue(process.waitFor(3, TimeUnit.MINUTES));
                assertEquals(0, process.exitValue());
            } finally {
                if (process.isAlive()) {
                    process.destroyForcibly();
                }
            }
        } finally {
            server.stop(0);
        }
    }
}
