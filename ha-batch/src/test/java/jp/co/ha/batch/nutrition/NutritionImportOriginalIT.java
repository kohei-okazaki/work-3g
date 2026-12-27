package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import jp.co.ha.batch.nutrition.NutritionImportTasklet.Receipt;
import tools.jackson.databind.json.JsonMapper;

/**
 * 手元の承認済み原本を指定して、配布用 JAR の終了値、結果と専用 MySQL の全件を照合する。
 *
 * @version 1.0.0
 */
public class NutritionImportOriginalIT {

    /** 実行結果と入力不在の検査に用いる一時領域 */
    @TempDir
    Path results;

    /**
     * 初回、同じ原本の再投入、取得失敗を別プロセスで実行する。
     *
     * @throws Exception
     *     専用 DB の準備または JAR の起動に失敗した場合
     */
    @Test
    void checksPackagedJobAndExitCodes() throws Exception {
        var input = Path.of(System.getProperty("food.table.path")).toAbsolutePath();
        assertTrue(Files.isRegularFile(input));
        try (var mysql = new MySQLContainer("mysql:9.7.4")) {
            mysql.start();
            var jdbc = new JdbcTemplate(new DriverManagerDataSource(mysql.getJdbcUrl(),
                    mysql.getUsername(), mysql.getPassword()));
            var first = launch(mysql, input, "first", 0);
            assertEquals("PUBLISHED", first.status());
            assertNotNull(first.publishedVersionId());
            assertEquals("20261222", first.targetDate());
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY H
                    JOIN FOOD_VERSION V ON V.IMPORT_ID = H.IMPORT_ID
                    JOIN FOOD_PUBLICATION P ON P.VERSION_ID = V.VERSION_ID
                    WHERE H.IMPORT_ID = ? AND V.VERSION_ID = ? AND H.SHA256 = ?
                    AND V.UPDATED_ON = '2026-03-27' AND V.CORRECTION_NO = 1
                    AND H.READ_COUNT = 2538 AND H.INSERT_COUNT = 2538 AND H.EXCLUDED_COUNT = 13
                    AND H.UPDATE_COUNT = 0 AND H.SKIP_COUNT = 0 AND H.ERROR_COUNT = 0
                    """, Integer.class, first.importId(), first.publishedVersionId(), FoodTableLayout.SHA256));
            assertEquals(18, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_CATEGORY_MT", Integer.class));
            assertEquals(2538, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_MT", Integer.class));
            assertEquals(53, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRIENT_MT", Integer.class));
            assertEquals(134514, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT", Integer.class));
            assertEquals("DUPLICATE", launch(mysql, input, "duplicate", 0).status());
            assertEquals("FAILED", launch(mysql, results.resolve("missing.xlsx"), "missing", 1).status());
            assertEquals(first.publishedVersionId(), jdbc.queryForObject(
                    "SELECT VERSION_ID FROM FOOD_PUBLICATION WHERE GENERATION = 1 AND ACTIVE_IMPORT_ID IS NULL",
                    Long.class));
        }
    }

    /**
     * 認証情報を引数に含めず、実行結果ファイルと終了値で判定する。
     *
     * @param mysql
     *     使い捨ての専用 DB
     * @param input
     *     ローカル入力
     * @param request
     *     起動識別子
     * @param exit
     *     期待する終了値
     * @return 起動元に渡された結果
     * @throws IOException
     *     JAR の起動または結果読込に失敗した場合
     * @throws InterruptedException
     *     終了待ちが中断された場合
     */
    private Receipt launch(MySQLContainer mysql, Path input, String request, int exit)
            throws IOException, InterruptedException {
        var command = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", "target/batch-1.0.0.jar", "--spring.profiles.active=local",
                "--spring.flyway.enabled=true", "--spring.batch.job.name=nutritionImportBatchJob",
                "--logging.config=" + Path.of("src/test/resources/logback-spring.xml").toUri(),
                "--logging.level.root=WARN",
                "--ha-batch.nutrition-import.input-dir=" + input.getParent(),
                "--ha-batch.nutrition-import.result-dir=" + results,
                "run.id=run-" + request, "requestId=" + request, "targetDate=20261222", "filePath=" + input);
        command.environment().put("SPRING_DATASOURCE_URL", mysql.getJdbcUrl());
        command.environment().put("SPRING_DATASOURCE_USERNAME", mysql.getUsername());
        command.environment().put("SPRING_DATASOURCE_PASSWORD", mysql.getPassword());
        var process = command.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
        try {
            assertTrue(process.waitFor(3, TimeUnit.MINUTES));
            assertEquals(exit, process.exitValue());
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
        var receipt = JsonMapper.builder().build().readValue(
                Files.readAllBytes(results.resolve(request + ".json")), Receipt.class);
        assertEquals(request, receipt.requestId());
        return receipt;
    }
}
