package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * 実行環境ごとの許可範囲と、S3 のキー指定・結果の上書き防止を確認する。
 *
 * @version 1.0.0
 */
public class NutritionImportFilesTest {

    /** 承認済みファイル名と出力先の定義 */
    private final NutritionImportConfig config = new NutritionImportConfig();
    /** 承認済み原本 */
    private final FoodTableRevision revision = config.march2026Revision("https://example.invalid");
    /** うるう日の配置キー */
    private final String key = "foods/import/20240229/" + revision.fileName();
    /** 外部通信を行わない共通部品 */
    private final AwsS3Component s3 = mock(AwsS3Component.class);
    /** 読み書きを隔離する一時領域 */
    @TempDir
    Path directory;

    /**
     * 実在日、必須項目、型、識別指定と再試行 ID の境界を確認する。
     */
    @Test
    void rejectsInvalidIdentifiersAndDates() {
        var validator = validator(Environment.LOCAL);
        for (var builder : List.of(new JobParametersBuilder(),
                new JobParametersBuilder().addString("targetDate", "20240229"),
                new JobParametersBuilder().addString("targetDate", "20240229").addString("requestId", "job"),
                source().addString("run.id", "a/b"),
                source().addString("requestId", "../a"), source().addString("targetDate", "20230229"),
                source().addString("targetDate", "2024041"), source().addString("retryOf", "0"),
                source().addString("retryOf", "9223372036854775808"), source().addString("sha256", "x"),
                source().addLong("retryOf", 1L), source().addString("retryOf", "1", false))) {
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
        }
        verifyNoInteractions(s3);
    }

    /**
     * local で起動元からのバケットやイベント指定を拒否し、結果は一度だけ作成する。
     *
     * @throws Exception
     *     検証またはファイル作成に失敗した場合
     */
    @Test
    void createsLocalResultOnce() throws Exception {
        var validator = validator(Environment.LOCAL);
        validator.validate(source().addString("retryOf", "1").toJobParameters());
        for (String name : List.of("bucketName", "filePath", "eventId")) {
            var mixed = source().addString(name, "extra").toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(mixed));
        }
        var local = config.localNutritionFiles(directory.toString());
        var bytes = new byte[] { 1, 2 };
        local.write("run", bytes);
        assertThrows(FileAlreadyExistsException.class, () -> local.write("run", new byte[0]));
        assertArrayEquals(bytes, Files.readAllBytes(directory.resolve("run.json")));
        verifyNoInteractions(s3);
    }

    /** 両環境で旧引数、配置日違い、想定外の階層やファイル名を拒否する。 */
    @Test
    void rejectsUnexpectedS3InputsBeforeOpening() {
        for (var environment : Environment.values()) {
            var validator = validator(environment);
            var base = base();
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(base.toJobParameters()));
            var obsolete = source().addString("versionId", "old").toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(obsolete));
            for (String invalid : List.of("analysis/20240229/main.xlsx", key + ".tmp", key + "/main.xlsx",
                    "foods/import/20240229/../main.xlsx", "foods/import/20240229/other.xlsx",
                    key.replace("20240229", "20240301"))) {
                var parameters = base.addString("objectKey", invalid).toJobParameters();
                assertThrows(InvalidJobParametersException.class, () -> validator.validate(parameters));
            }
        }
        verifyNoInteractions(s3);
    }

    /**
     * dev のイベントは設定バケットだけを受け付け、結果 JSON を新規作成する。
     *
     * @throws Exception
     *     検証または書込に失敗した場合
     */
    @Test
    void requiresConfiguredBucketAndCreatesS3Result() throws Exception {
        var validator = validator(Environment.DEV);
        validator.validate(source().toJobParameters());
        validator.validate(source().addString("retryOf", "40").toJobParameters());
        var builder = source().addString("eventId", "event-1");
        assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
        builder.addString("bucketName", "other");
        assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
        builder.addString("bucketName", "allowed");
        validator.validate(builder.toJobParameters());
        validator.validate(builder.addString("retryOf", "40").toJobParameters());
        for (var invalid : List.of(builder.addString("eventId", "../other").toJobParameters(),
                builder.addString("eventId", "event-1").addString("filePath", "main.xlsx").toJobParameters())) {
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(invalid));
        }
        byte[] bytes = { 3, 4 };
        config.s3NutritionFiles(s3).write("job-1", bytes);
        verify(s3).putObjectConditionally("foods/results/job-1.json", bytes, "application/json", null);
        verifyNoMoreInteractions(s3);
    }

    /**
     * 両環境の共通設定を読み、dev のイベントに local のバケットを指定できないことを確認する。
     *
     * @throws InvalidJobParametersException
     *     正しいイベントが拒否された場合
     */
    @Test
    void acceptsOnlyDevBucketForEvents() throws InvalidJobParametersException {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("common-dev.yml"));
        String dev = yaml.getObject().getProperty("aws.s3.backet");
        yaml.setResources(new ClassPathResource("common-local.yml"));
        String local = yaml.getObject().getProperty("aws.s3.backet");
        assertNotNull(local);
        assertNotEquals(local, dev);
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn(dev);
        var validator = new NutritionImportValidator(new SystemProperties("10", Environment.DEV), aws, List.of(revision));
        var event = source().addString("eventId", "event-1");
        validator.validate(event.addString("bucketName", dev).toJobParameters());
        assertThrows(InvalidJobParametersException.class,
                () -> validator.validate(event.addString("bucketName", local).toJobParameters()));
    }

    /**
     * 指定環境の許可条件を組み立てる。
     *
     * @param environment
     *     検証対象環境
     * @return 実行前検証
     */
    private NutritionImportValidator validator(Environment environment) {
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("allowed");
        return new NutritionImportValidator(new SystemProperties("10", environment), aws, List.of(revision));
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
     * @return キーを含むパラメータ
     */
    private JobParametersBuilder source() {
        return base().addString("objectKey", key);
    }
}
