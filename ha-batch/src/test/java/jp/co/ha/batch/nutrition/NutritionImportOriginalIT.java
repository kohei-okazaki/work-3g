package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.mysql.MySQLContainer;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;


/**
 * 手元の承認済み原本を指定して、配布用 JAR の終了値、結果と専用 MySQL の全件を照合する。
 *
 * @version 1.0.0
 */
public class NutritionImportOriginalIT {

    /**
     * 専用 DB に記録された取込履歴。
     *
     * @param requestId 要求 ID
     * @param status 取込結果
     * @param importId 取込 ID
     */
    private record ImportRow(String requestId, String status, long importId) {
    }

    /** 承認済み本表のファイル名 */
    private static final String FILE_NAME =
            new NutritionImportConfig().march2026Revision("https://example.invalid").fileName();
    /** 承認済み本表の固定キー */
    private static final String KEY = "foods/import/" + FILE_NAME;
    /** 取込から独立した分析対象日 */
    private static final String EXPORT_DAY = "20261222";
    /** 同じバケットの日付直下だけに許可する分析用ファイル */
    private static final String PREFIX = "analysis/" + EXPORT_DAY + "/";
    /** HTTP 経由で作成された模擬 S3 のオブジェクト */
    private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
    /** 模擬 S3 の一覧で承認名の有無を切り替える */
    private volatile boolean present = true;
    /** 分析ファイルと試験専用プロファイルの一時領域 */
    @TempDir
    Path results;

    /**
     * 初回と同じ原本の再投入、分析連携、未配置を別プロセスで実行する。
     *
     * @throws Exception
     *     専用 DB の準備または JAR の起動に失敗した場合
     */
    @Test
    void checksPackagedJobAndExitCodes() throws Exception {
        var input = Path.of(System.getProperty("food.table.path")).toAbsolutePath();
        assertTrue(Files.isRegularFile(input));
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("common-local.yml"));
        String bucket = yaml.getObject().getProperty("aws.s3.backet");
        assertNotNull(bucket);
        var server = startServer(bucket, Files.readAllBytes(input));
        try (var mysql = new MySQLContainer("mysql:9.7.4.1-work3g.1")) {
            mysql.start();
            var jdbc = new JdbcTemplate(new DriverManagerDataSource(mysql.getJdbcUrl(),
                    mysql.getUsername(), mysql.getPassword()));
            var first = launch(mysql, server, jdbc, "first", 0);
            assertEquals("SUCCESS", first.status());
            assertEquals(4, UUID.fromString(first.requestId()).version());
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY H
                    WHERE H.IMPORT_ID = ? AND H.SHA256 = ?
                    AND H.BUCKET_NAME = ? AND H.OBJECT_KEY = ? AND H.FILE_NAME = ?
                    AND H.UPDATED_ON = '2026-03-27' AND H.CORRECTION_NO = 1
                    AND H.READ_COUNT = 2538 AND H.INSERT_COUNT = 2538 AND H.EXCLUDED_COUNT = 13
                    AND H.ERROR_COUNT = 0
                    """, Integer.class, first.importId(), FoodTableLayout.SHA256,
                    bucket, KEY, FILE_NAME));
            assertEquals(18, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_CATEGORY_MT", Integer.class));
            assertEquals(2538, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_MT", Integer.class));
            assertEquals(53, jdbc.queryForObject("SELECT COUNT(*) FROM NUTRIENT_MT", Integer.class));
            assertEquals(134514, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT", Integer.class));
            var repeated = launch(mysql, server, jdbc, "again", 0);
            assertEquals("SUCCESS", repeated.status());
            assertNotEquals(first.importId(), repeated.importId());
            assertEquals(4, UUID.fromString(repeated.requestId()).version());
            assertNotEquals(first.requestId(), repeated.requestId());
            assertEquals(134514, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT", Integer.class));
            assertEquals(0, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM BATCH_JOB_INSTANCE WHERE JOB_NAME = 'dailyNutritionJob'
                    """, Integer.class));
            assertTrue(objects.isEmpty());
            present = false;
            server.removeContext("/" + bucket + "/" + KEY);
            assertNull(launch(mysql, server, jdbc, "missing", 1));
            assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_IMPORT_HISTORY", Integer.class));
            assertEquals(134514, jdbc.queryForObject("SELECT COUNT(*) FROM FOOD_NUTRITION_MT", Integer.class));
            export(mysql, server, 0);
            checkExport();
            checkAnalytics();
        } finally {
            server.stop(0);
        }
    }

    /**
     * local の設定バケットとキーにだけ原本を返し、実 AWS から試験を隔離する。
     *
     * @param bucket
     *     local の設定バケット
     * @param bytes
     *     承認済み原本
     * @return 実行中の試験用サーバー
     * @throws IOException
     *     プロファイルの作成またはサーバーの起動に失敗した場合
     */
    private HttpServer startServer(String bucket, byte[] bytes) throws IOException {
        Files.writeString(results.resolve("credentials"), "[test]\naws_access_key_id=" + UUID.randomUUID()
                + "\naws_secret_access_key=" + UUID.randomUUID() + "\n");
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String path = "/" + bucket + "/" + KEY;
        server.createContext(path, exchange -> {
            try (exchange) {
                var uri = exchange.getRequestURI();
                if (!"GET".equals(exchange.getRequestMethod()) || !path.equals(uri.getPath())
                        || uri.getQuery() != null && uri.getQuery().contains("versionId=")) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.createContext("/" + bucket, exchange -> transfer(exchange, "/" + bucket));
        server.start();
        return server;
    }

    /**
     * 同一バケットでの一覧、条件付き新規作成、再読込だけを受け付ける。
     *
     * @param exchange
     *     模擬 S3 の要求
     * @param base
     *     設定バケットのパス
     * @throws IOException
     *     応答に失敗した場合
     */
    private void transfer(HttpExchange exchange, String base) throws IOException {
        try (exchange) {
            var uri = exchange.getRequestURI();
            String path = uri.getPath();
            byte[] content;
            if ((base.equals(path) || (base + "/").equals(path)) && "GET".equals(exchange.getRequestMethod())
                    && uri.getQuery() != null && (uri.getQuery().contains("prefix=" + PREFIX)
                            || uri.getQuery().contains("prefix=" + KEY))) {
                String entry = present && uri.getQuery().contains("prefix=" + KEY)
                        ? "<Contents><Key>" + KEY + "</Key><ETag>original</ETag></Contents>" : "";
                content = ("<ListBucketResult><IsTruncated>false</IsTruncated>" + entry + "</ListBucketResult>")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/xml");
            } else if (path.startsWith(base + "/" + PREFIX)) {
                String key = path.substring(base.length() + 1);
                if ("PUT".equals(exchange.getRequestMethod())) {
                    if (!"*".equals(exchange.getRequestHeaders().getFirst("If-None-Match"))
                            || objects.putIfAbsent(key, objectBody(exchange)) != null) {
                        exchange.sendResponseHeaders(412, -1);
                        return;
                    }
                    exchange.sendResponseHeaders(200, -1);
                    return;
                }
                content = objects.get(key);
            } else {
                content = null;
            }
            if (content == null || !"GET".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            exchange.sendResponseHeaders(200, content.length);
            exchange.getResponseBody().write(content);
        }
    }

    /**
     * 模擬 S3 では SDK が付けた aws-chunked の区切りや署名を除いた本体を保存する。
     *
     * @param exchange
     *     試験用 PUT 要求
     * @return オブジェクトの内容
     * @throws IOException
     *     読込失敗または転送形式の不一致
     */
    private byte[] objectBody(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readAllBytes();
        var headers = exchange.getRequestHeaders();
        if (!"aws-chunked".equals(headers.getFirst("Content-Encoding"))) {
            return body;
        }
        // バイト位置と文字位置を一致させ、各チャンクの長さだけを16進数で読む。
        String encoded = new String(body, StandardCharsets.ISO_8859_1);
        var object = new ByteArrayOutputStream();
        int offset = 0;
        while (true) {
            int end = encoded.indexOf("\r\n", offset);
            int size = Integer.parseInt(encoded.substring(offset, end).split(";", 2)[0], 16);
            if (size == 0) {
                break;
            }
            int start = end + 2;
            object.write(body, start, size);
            if (!encoded.startsWith("\r\n", start + size)) {
                throw new IOException("チャンク終端が不正です");
            }
            offset = start + size + 2;
        }
        if (object.size() != Integer.parseInt(headers.getFirst("x-amz-decoded-content-length"))) {
            throw new IOException("オブジェクトの長さが一致しません");
        }
        return object.toByteArray();
    }

    /**
     * 認証情報を引数に含めず、実行履歴と終了値で判定する。
     *
     * @param mysql
     *     使い捨ての専用 DB
     * @param server
     *     現行の原本を返す試験用サーバー
     * @param jdbc
     *     専用 DB の接続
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
    private ImportRow launch(MySQLContainer mysql, HttpServer server, JdbcTemplate jdbc, String request, int exit)
            throws IOException, InterruptedException {
        var command = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", "target/batch-1.0.0.jar", "--spring.profiles.active=local",
                "--spring.flyway.enabled=true", "--spring.batch.job.name=nutritionImportBatchJob",
                "--logging.config=" + Path.of("src/test/resources/logback-spring.xml").toUri(),
                "--logging.level.root=WARN",
                "--logging.level.jp.co.ha.batch.nutrition=INFO", "run.id=" + request);
        var output = results.resolve(request + ".log");
        command.redirectOutput(output.toFile());
        execute(mysql, server, command, exit);
        var rows = jdbc.query("""
                SELECT H.REQUEST_ID, H.IMPORT_STATUS, H.IMPORT_ID
                FROM FOOD_IMPORT_HISTORY H
                JOIN BATCH_JOB_EXECUTION_PARAMS P ON P.JOB_EXECUTION_ID = H.JOB_EXECUTION_ID
                WHERE P.PARAMETER_NAME = 'run.id' AND P.PARAMETER_VALUE = ?
                """, (rs, index) -> new ImportRow(rs.getString(1), rs.getString(2), rs.getLong(3)), request);
        var log = Files.readString(output);
        if (exit != 0) {
            assertTrue(rows.isEmpty());
            assertEquals("FAILED", jdbc.queryForObject("""
                    SELECT E.STATUS FROM BATCH_JOB_EXECUTION E
                    JOIN BATCH_JOB_EXECUTION_PARAMS P ON P.JOB_EXECUTION_ID = E.JOB_EXECUTION_ID
                    WHERE P.PARAMETER_NAME = 'run.id' AND P.PARAMETER_VALUE = ?
                    """, String.class, request));
            assertTrue(log.contains("status=NO_INPUT"));
            return null;
        }
        assertEquals(1, rows.size());
        var row = rows.getFirst();
        assertTrue(log.contains("requestId=" + row.requestId() + " importId=" + row.importId() + " status=SUCCESS"));
        return row;
    }

    /**
     * 承認済み原本の全行数と代表値を CSV の論理行で検算する。
     *
     * @throws IOException
     *     生成物の読取に失敗した場合
     */
    private void checkExport() throws IOException {
        var names = List.of("food_category", "food", "nutrient", "food_nutrition");
        var counts = List.of(18, 2538, 53, 134514);
        assertEquals(names.size(), objects.size());
        boolean unit = false;
        boolean estimated = false;
        for (int index = 0; index < names.size(); index++) {
            String key = PREFIX + names.get(index) + ".csv.gz";
            byte[] file = objects.get(key);
            assertNotNull(file, key);
            int count = 0;
            try (var input = new GZIPInputStream(new ByteArrayInputStream(file));
                    var reader = new InputStreamReader(input, StandardCharsets.UTF_8);
                    var csv = CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).get().parse(reader)) {
                for (var row : csv) {
                    assertTrue(row.isConsistent());
                    assertFalse(row.isMapped("version_id"));
                    if (index == 2 && "FIB-".equals(row.get("nutrient_code"))) {
                        unit = "g".equals(row.get("unit"));
                    }
                    if (index == 3 && "01039".equals(row.get("food_no")) && "FIB-".equals(row.get("nutrient_code"))) {
                        estimated = "1.3000".equals(row.get("amount")) && "ESTIMATED".equals(row.get("value_status"));
                    }
                    count++;
                }
            }
            assertEquals(counts.get(index), count, key);
        }
        assertTrue(unit && estimated);
    }

    /**
     * 模擬 S3 の4表を実際の分析処理に渡し、改行を含む原表の復元と日付指定での参照を確認する。
     *
     * @throws IOException
     *     圧縮ファイルの保存または Python の起動に失敗した場合
     * @throws InterruptedException
     *     分析処理の待機中に割り込まれた場合
     */
    private void checkAnalytics() throws IOException, InterruptedException {
        Files.createDirectories(results.resolve(PREFIX));
        for (var entry : objects.entrySet()) {
            Files.write(results.resolve(entry.getKey()), entry.getValue());
        }
        var command = new ProcessBuilder(System.getProperty("food.analysis.python", "python3"), "-B", "-c", """
                import sys
                from pathlib import Path
                from nutrition import load_daily

                root, day = sys.argv[1:]
                tables = load_daily(lambda key: (Path(root) / key).read_bytes(), [day])[day]
                print(*(len(tables[name]) for name in ('food_category', 'food', 'nutrient', 'food_nutrition')))
                print(tables['food_nutrition']['01039', 'FIB-']['amount'], tables['nutrient']['FIB-',]['unit'])
                """, results.toAbsolutePath().toString(), EXPORT_DAY);
        command.directory(Path.of("../ha-infra/terraform/02_analytics").toFile());
        var process = command.redirectErrorStream(true).start();
        try (var reader = process.inputReader()) {
            assertTrue(process.waitFor(1, TimeUnit.MINUTES));
            var output = reader.lines().toList();
            assertEquals(0, process.exitValue(), () -> "分析側の読取失敗 " +
                    (output.isEmpty() ? "" : output.getLast().split(":", 2)[0]));
            assertEquals(List.of("18 2538 53 134514", "1.3000 g"), output);
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    /**
     * 処理対象日だけを指定した出力ジョブの終了値を照合する。
     *
     * @param mysql
     *     専用 DB
     * @param server
     *     取込と同じ模擬 S3
     * @param exit
     *     期待する終了値
     * @throws IOException
     *     起動できない場合
     * @throws InterruptedException
     *     終了待ちが中断された場合
     */
    private void export(MySQLContainer mysql, HttpServer server, int exit)
            throws IOException, InterruptedException {
        var command = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", "target/batch-1.0.0.jar", "--spring.profiles.active=local",
                "--spring.batch.job.name=dailyNutritionJob",
                "--logging.config=" + Path.of("src/test/resources/logback-spring.xml").toUri(),
                "--logging.level.root=WARN", "run.id=export", "d=" + EXPORT_DAY);
        execute(mysql, server, command, exit);
    }

    /**
     * DB 接続先を環境変数で渡して配布用 JAR の終了を待つ。
     *
     * @param mysql
     *     専用 DB
     * @param server
     *     模擬 S3
     * @param command
     *     起動コマンド
     * @param exit
     *     期待する終了値
     * @throws IOException
     *     起動できない場合
     * @throws InterruptedException
     *     終了待ちが中断された場合
     */
    private void execute(MySQLContainer mysql, HttpServer server, ProcessBuilder command, int exit)
            throws IOException, InterruptedException {
        command.environment().put("AWS_ENDPOINT_URL_S3", "http://127.0.0.1:" + server.getAddress().getPort());
        command.environment().put("AWS_PROFILE", "test");
        command.environment().put("AWS_SHARED_CREDENTIALS_FILE", results.resolve("credentials").toString());
        command.environment().put("AWS_CONFIG_FILE", results.resolve("config").toString());
        command.environment().put("SPRING_DATASOURCE_URL", mysql.getJdbcUrl());
        command.environment().put("SPRING_DATASOURCE_USERNAME", mysql.getUsername());
        command.environment().put("SPRING_DATASOURCE_PASSWORD", mysql.getPassword());
        if (command.redirectOutput() == ProcessBuilder.Redirect.PIPE) {
            command.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        }
        var process = command.redirectErrorStream(true).start();
        try {
            assertTrue(process.waitFor(3, TimeUnit.MINUTES));
            assertEquals(exit, process.exitValue());
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }
}
