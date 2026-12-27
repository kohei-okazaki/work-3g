package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

import jp.co.ha.common.aws.AwsProperties;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * 実行環境ごとの許可範囲と、S3 の版固定・結果の上書き防止を確認する。
 *
 * @version 1.0.0
 */
public class NutritionImportFilesTest {

    /** 試験用の設定と一致する本表キー */
    private static final String KEY = "foods/import/20240229/main.xlsx";
    /** 外部通信を行わない S3 クライアント */
    private final S3Client client = mock(S3Client.class);
    /** バケット名と本表名を固定した取得元 */
    private final NutritionImportFiles files = new NutritionImportFiles.S3(client, "allowed", Set.of("main.xlsx"));
    /** 読み書きを隔離する一時領域 */
    @TempDir
    Path directory;

    /**
     * 実在日、必須項目、型、識別指定と再試行 ID の境界を確認する。
     */
    @Test
    void rejectsInvalidIdentifiersAndDates() {
        var validator = new NutritionImportValidator(files);
        for (var builder : List.of(new JobParametersBuilder(),
                new JobParametersBuilder().addString("targetDate", "20240229"),
                new JobParametersBuilder().addString("targetDate", "20240229").addString("requestId", "job"),
                base().addString("run.id", "a/b"),
                base().addString("requestId", "../a"), base().addString("targetDate", "20230229"),
                base().addString("targetDate", "2024041"), base().addString("retryOf", "0"),
                base().addString("retryOf", "9223372036854775808"), base().addString("sha256", "x"),
                base().addLong("retryOf", 1L), base().addString("retryOf", "1", false))) {
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
        }
        verifyNoInteractions(client);
    }

    /**
     * local の入力元と出力先を限定し、別ディレクトリ・モードの混在・上書きを拒否する。
     *
     * @throws Exception
     *     試験ファイルの準備に失敗した場合
     */
    @Test
    void confinesLocalPathsAndCreatesResultOnce() throws Exception {
        var input = Files.createDirectory(directory.resolve("input"));
        var local = new NutritionImportConfig().localNutritionFiles(input.toString(), directory.toString());
        var validator = new NutritionImportValidator(local);
        String path = input.resolve("別名.xlsx").toString();
        var parameters = base().addString("filePath", path).addString("retryOf", "1").toJobParameters();
        validator.validate(parameters);
        assertThrows(IOException.class, () -> local.read(parameters));
        var bytes = new byte[] { 1, 2 };
        Files.write(Path.of(path), bytes);
        assertArrayEquals(bytes, local.read(parameters));
        local.write("run", bytes);
        assertThrows(FileAlreadyExistsException.class, () -> local.write("run", new byte[0]));
        assertArrayEquals(bytes, Files.readAllBytes(directory.resolve("run.json")));
        for (String value : List.of("main.xlsx", path + ".tmp", path + ",x.xlsx",
                input.resolve("../other.xlsx").toString(), directory.resolve("main.xlsx").toString(),
                input.resolve("a".repeat(1025) + ".xlsx").toString(), path + "\n.xlsx")) {
            assertThrows(InvalidJobParametersException.class,
                    () -> validator.validate(base().addString("filePath", value).toJobParameters()));
        }
        for (String name : List.of("bucketName", "objectKey", "versionId", "eventId")) {
            var mixed = new JobParametersBuilder(parameters).addString(name, "extra").toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(mixed));
        }
        assertThrows(InvalidJobParametersException.class, () -> validator.validate(s3().toJobParameters()));
    }

    /** 別バケット、配置日違い、想定外の階層・ファイル名、版の欠落では取得を開始しない。 */
    @Test
    void rejectsUnexpectedS3InputsBeforeOpening() {
        var validator = new NutritionImportValidator(files);
        for (var builder : List.of(base().addString("bucketName", "allowed"),
                base().addString("bucketName", "allowed").addString("objectKey", KEY),
                s3().addString("bucketName", "other"), s3().addString("versionId", "null"),
                s3().addString("versionId", "a\nb"), s3().addString("versionId", "X".repeat(1025)),
                s3().addString("targetDate", "20240301"), s3().addString("filePath", "/input/main.xlsx"),
                s3().addString("eventId", "../other"))) {
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
        }
        for (String key : List.of("analysis/20240229/main.xlsx", KEY + ".tmp", KEY + "/main.xlsx",
                "foods/import/20240229/../main.xlsx", "foods/import/20240229/other.xlsx")) {
            assertFalse(files.accepts(s3().addString("objectKey", key).toJobParameters()));
        }
        verifyNoInteractions(client);
    }

    /**
     * 指定版を要求し、返却版とサイズを検査する。結果は未作成のキーだけに書き込む。
     *
     * @throws Exception
     *     代替ストリームを読めない場合
     */
    @Test
    void requiresExactObjectVersionAndConditionalWrite() throws Exception {
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("allowed");
        var config = new NutritionImportConfig();
        var revision = config.march2026Revision("https://example.invalid");
        var configured = config.s3NutritionFiles(client, aws, List.of(revision));
        assertTrue(configured.accepts(s3().addString("objectKey", KEY.replace("main.xlsx", revision.fileName()))
                .toJobParameters()));

        JobParameters parameters = s3().addString("eventId", "event-1").toJobParameters();
        new NutritionImportValidator(files).validate(parameters);
        var request = GetObjectRequest.builder().bucket("allowed").key(KEY).versionId("A+/=.1").build();
        var bytes = new byte[] { 3, 4 };
        when(client.getObject(request)).thenReturn(response("other", 2, bytes))
                .thenReturn(new ResponseInputStream<>(GetObjectResponse.builder().versionId("A+/=.1").build(),
                        new ByteArrayInputStream(bytes)))
                .thenReturn(response("A+/=.1", FoodTableParser.MAX_BYTES + 1, bytes))
                .thenReturn(response("A+/=.1", 2, bytes));
        assertThrows(IOException.class, () -> files.read(parameters));
        assertThrows(IOException.class, () -> files.read(parameters));
        assertThrows(IOException.class, () -> files.read(parameters));
        assertArrayEquals(bytes, files.read(parameters));
        verify(client, times(4)).getObject(request);

        files.write("job-1", bytes);
        verify(client).putObject(eq(PutObjectRequest.builder().bucket("allowed").key("foods/results/job-1.json")
                .ifNoneMatch("*").contentType("application/json").build()), any(RequestBody.class));
        verifyNoMoreInteractions(client);
    }

    /**
     * 実行元が発行する識別パラメータを作る。
     *
     * @return 取得元を含まないパラメータ
     */
    private JobParametersBuilder base() {
        return new JobParametersBuilder().addString("run.id", "run-1").addString("requestId", "job-1")
                .addString("targetDate", "20240229");
    }

    /**
     * 正常な S3 入力を作る。
     *
     * @return 指定版を含むパラメータ
     */
    private JobParametersBuilder s3() {
        return base().addString("bucketName", "allowed").addString("objectKey", KEY).addString("versionId", "A+/=.1");
    }

    /**
     * S3 の版と応答サイズだけを外部接続なしで再現する。
     *
     * @param version
     *     応答の版
     * @param size
     *     応答のサイズ
     * @param bytes
     *     本文
     * @return 検証用のストリーム
     */
    private ResponseInputStream<GetObjectResponse> response(String version, long size, byte[] bytes) {
        return new ResponseInputStream<>(GetObjectResponse.builder().versionId(version).contentLength(size).build(),
                new ByteArrayInputStream(bytes));
    }
}
