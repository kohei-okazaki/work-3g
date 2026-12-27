package jp.co.ha.batch.nutrition;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;

import org.springframework.batch.core.job.parameters.JobParameters;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * 実行環境ごとに原本の取得範囲と、一度だけ書き込める結果の保存先を決める。
 *
 * @version 1.0.0
 */
public interface NutritionImportFiles {

    /**
     * 入力元とパラメータが許可範囲にあるか調べる。存在確認は履歴作成後に行う。
     *
     * @param parameters
     *     起動引数
     * @return この環境で受け付けられる場合は true
     */
    boolean accepts(JobParameters parameters);

    /**
     * 検証済みの指定先から原本を一度だけ取得する。
     *
     * @param parameters
     *     検証済みの起動引数
     * @return サイズ上限に検査用の1バイトを加えた範囲の原本
     * @throws IOException
     *     指定どおりに取得できない場合
     */
    byte[] read(JobParameters parameters) throws IOException;

    /**
     * 実行 ID 固有の結果を作成する。
     *
     * @param requestId
     *     ジョブの起動識別子
     * @param json
     *     確定済みの取込結果
     * @throws IOException
     *     保存できない場合
     */
    void write(String requestId, byte[] json) throws IOException;

    /**
     * local では読取専用で渡されたディレクトリ直下の通常ファイルだけを扱う。
     *
     * @param inputDir
     *     許可された入力ディレクトリ
     * @param resultDir
     *     実行結果の保存先
     * @version 1.0.0
     */
    record Local(Path inputDir, Path resultDir) implements NutritionImportFiles {

        @Override
        public boolean accepts(JobParameters parameters) {
            String path = parameters.getString("filePath");
            if (path == null || !path.endsWith(".xlsx") || path.length() > 1024 || path.contains(",")
                    || path.chars().anyMatch(Character::isISOControl)) {
                return false;
            }
            return inputDir.equals(Path.of(path).getParent())
                    && parameters.getParameter("bucketName") == null
                    && parameters.getParameter("objectKey") == null
                    && parameters.getParameter("versionId") == null
                    && parameters.getParameter("eventId") == null;
        }

        @Override
        public byte[] read(JobParameters parameters) throws IOException {
            Path path = Path.of(parameters.getString("filePath"));
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("入力ファイルを参照できません");
            }
            try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
                return stream.readNBytes(FoodTableParser.MAX_BYTES + 1);
            }
        }

        @Override
        public void write(String requestId, byte[] json) throws IOException {
            Files.write(resultDir.resolve(requestId + ".json"), json, StandardOpenOption.CREATE_NEW);
        }
    }

    /**
     * dev では設定したバケットと承認した本表名を使い、取得対象をイベントの版に固定する。
     *
     * @version 1.0.0
     */
    final class S3 implements NutritionImportFiles {

        /** 取込用 S3 クライアント */
        private final S3Client client;
        /** 許可されたバケット */
        private final String bucket;
        /** 承認済みの本表名 */
        private final Set<String> names;

        /**
         * 実行前に許可ファイル名を固定する。
         *
         * @param client
         *     S3 クライアント
         * @param bucket
         *     許可バケット
         * @param names
         *     受け付ける本表名
         */
        S3(S3Client client, String bucket, Set<String> names) {
            this.client = client;
            this.bucket = bucket;
            this.names = Set.copyOf(names);
        }

        @Override
        public boolean accepts(JobParameters parameters) {
            String key = parameters.getString("objectKey");
            String prefix = "foods/import/" + parameters.getString("targetDate") + "/";
            String version = parameters.getString("versionId");
            String event = parameters.getString("eventId");
            return parameters.getParameter("filePath") == null
                    && !bucket.isBlank() && bucket.equals(parameters.getString("bucketName"))
                    && key != null && key.startsWith(prefix) && names.contains(key.substring(prefix.length()))
                    && version != null && !"null".equalsIgnoreCase(version)
                    && version.matches("[a-zA-Z0-9._+=/~-]{1,1024}")
                    && (event == null || event.matches("[a-zA-Z0-9_-]{1,128}"));
        }

        @Override
        public byte[] read(JobParameters parameters) throws IOException {
            var request = GetObjectRequest.builder().bucket(bucket).key(parameters.getString("objectKey"))
                    .versionId(parameters.getString("versionId")).build();
            try (var stream = client.getObject(request)) {
                Long length = stream.response().contentLength();
                if (!request.versionId().equals(stream.response().versionId())
                        || length == null || length > FoodTableParser.MAX_BYTES) {
                    stream.abort();
                    throw new IOException("S3 の版またはサイズが不正です");
                }
                return stream.readNBytes(FoodTableParser.MAX_BYTES + 1);
            }
        }

        @Override
        public void write(String requestId, byte[] json) {
            var request = PutObjectRequest.builder().bucket(bucket).key("foods/results/" + requestId + ".json")
                    .ifNoneMatch("*").contentType("application/json").build();
            client.putObject(request, RequestBody.fromBytes(json));
        }
    }
}
