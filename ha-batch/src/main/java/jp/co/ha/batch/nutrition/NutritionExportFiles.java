package jp.co.ha.batch.nutrition;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * 取込ごとのロック下で、分析ファイルを照合して未完了分だけを保存する。
 *
 * @version 1.0.0
 */
public interface NutritionExportFiles {

    /**
     * 保存先の現行オブジェクトを識別する。権限エラーは欠落として扱わない。
     *
     * @param key
     *     出力キー
     * @return 更新用の識別子。未作成なら null
     * @throws IOException
     *     照会できない場合
     */
    String revision(String key) throws IOException;

    /**
     * 保存済みのバイト列を末尾まで照合する。
     *
     * @param key
     *     出力キー
     * @param expected
     *     今回の生成結果
     * @return 完全一致なら true
     * @throws IOException
     *     読み出せない場合
     */
    boolean matches(String key, byte[] expected) throws IOException;

    /**
     * 未作成のファイルを作成するか、未完了の転送で生じた不一致を修復する。
     *
     * @param key
     *     出力キー
     * @param content
     *     保存するバイト列
     * @param revision
     *     照合時の識別子。新規作成時は null
     * @throws IOException
     *     保存に失敗した場合
     */
    void write(String key, byte[] content, String revision) throws IOException;

    /**
     * local は同じディレクトリの一時ファイルから完成した内容だけを公開する。
     *
     * @param root
     *     出力専用ディレクトリ
     * @version 1.0.0
     */
    record Local(Path root) implements NutritionExportFiles {

        @Override
        public String revision(String key) throws IOException {
            Path path = resolve(key);
            if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
                return null;
            }
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("分析ファイルを確認できません");
            }
            return "local";
        }

        @Override
        public boolean matches(String key, byte[] expected) throws IOException {
            try (var stream = Files.newInputStream(resolve(key), LinkOption.NOFOLLOW_LINKS)) {
                return Arrays.equals(expected, stream.readNBytes(expected.length + 1));
            }
        }

        @Override
        public void write(String key, byte[] content, String revision) throws IOException {
            Path path = resolve(key);
            Path directory = path.getParent();
            if (directory == null) {
                throw new IOException("出力先のディレクトリがありません");
            }
            Files.createDirectories(directory);
            Path temp = Files.createTempFile(directory, ".nutrition-", ".tmp");
            try {
                Files.write(temp, content);
                if (revision == null) {
                    Files.createLink(path, temp);
                } else {
                    Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        }

        /**
         * 出力専用のディレクトリ下に限定し、中間のリンクによる転送先の変更を防ぐ。
         *
         * @param key
         *     出力キー
         * @return ローカルの対象ファイル
         * @throws IOException
         *     出力先の範囲外またはリンクを含む場合
         */
        private Path resolve(String key) throws IOException {
            Path base = root.toAbsolutePath().normalize();
            Path path = base.resolve(key).normalize();
            if (!path.startsWith(base) || path.equals(base)) {
                throw new IOException("分析ファイルの出力先が範囲外です");
            }
            for (Path dir = path.getParent(); dir != null && !dir.equals(base); dir = dir.getParent()) {
                if (Files.isSymbolicLink(dir)) {
                    throw new IOException("分析ファイルの出力先がリンクです");
                }
            }
            return path;
        }
    }

    /**
     * dev は許可バケットだけを扱い、S3 の条件付き書込で他の転送との競合を検出する。
     *
     * @version 1.0.0
     */
    final class S3 implements NutritionExportFiles {

        /** 食品用クライアント */
        private final S3Client client;
        /** 出力を許可した共用バケット名 */
        private final String bucket;

        /**
         * 実行環境のクライアントと出力先を固定する。
         *
         * @param client
         *     食品用クライアント
         * @param bucket
         *     共用バケット名
         */
        S3(S3Client client, String bucket) {
            this.client = client;
            this.bucket = bucket;
        }

        @Override
        public String revision(String key) {
            // ListBucket は食品の出力プレフィックスに限定する。GET の 403 では存在を推定しない。
            var request = ListObjectsV2Request.builder().bucket(bucket).prefix(key).maxKeys(1).build();
            return client.listObjectsV2(request).contents().stream()
                    .filter(object -> key.equals(object.key())).map(object -> object.eTag()).findFirst().orElse(null);
        }

        @Override
        public boolean matches(String key, byte[] expected) throws IOException {
            try (var stream = client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build())) {
                if (!Long.valueOf(expected.length).equals(stream.response().contentLength())) {
                    stream.abort();
                    return false;
                }
                return Arrays.equals(expected, stream.readNBytes(expected.length + 1));
            }
        }

        @Override
        public void write(String key, byte[] content, String revision) {
            var request = PutObjectRequest.builder().bucket(bucket).key(key)
                    .contentType(key.endsWith(".json") ? "application/json" : "application/gzip");
            if (revision == null) {
                request.ifNoneMatch("*");
            } else {
                request.ifMatch(revision);
            }
            client.putObject(request.build(), RequestBody.fromBytes(content));
        }
    }
}
