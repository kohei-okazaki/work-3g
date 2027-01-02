package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import jp.co.ha.batch.base.DailyJobParametersValidator;
import jp.co.ha.batch.base.NutritionImportJobParametersValidator;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.system.SystemProperties;
import jp.co.ha.common.system.SystemProperties.Environment;

/**
 * 実行環境ごとの定時・手動取込の許可範囲を確認する。
 *
 * @version 1.0.0
 */
public class NutritionImportFilesTest {

    /** 外部通信を行わない共通部品 */
    private final AwsS3Component s3 = mock(AwsS3Component.class);

    /**
     * 取込は実行 ID と dev の定期実行の予定時刻だけを受け付ける。
     *
     * @throws InvalidJobParametersException
     *     正しい引数が拒否された場合
     */
    @Test
    void validatesImportWithoutDate() throws InvalidJobParametersException {
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("allowed");
        var manual = new JobParametersBuilder().addString("run.id", "manual").toJobParameters();
        var scheduled = new JobParametersBuilder().addString("run.id", "scheduled")
                .addString("scheduledTime", "2026-12-22T16:00:00Z").toJobParameters();
        for (var environment : Environment.values()) {
            var validator = new NutritionImportJobParametersValidator(new SystemProperties("10", environment), aws);
            validator.validate(manual);
            if (environment == Environment.DEV) {
                validator.validate(scheduled);
            } else {
                assertThrows(InvalidJobParametersException.class, () -> validator.validate(scheduled));
            }
            for (var builder : List.of(new JobParametersBuilder(), new JobParametersBuilder().addString("run.id", "a/b"),
                    new JobParametersBuilder().addString("run.id", "scheduled"),
                    new JobParametersBuilder().addLong("run.id", 42L),
                    new JobParametersBuilder().addString("run.id", "manual", false),
                    new JobParametersBuilder(scheduled).addString("scheduledTime", "2026-12-22"),
                    new JobParametersBuilder(scheduled).addString("run.id", "other"))) {
                assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
            }
            for (var valid : List.of(manual, scheduled)) {
                for (String key : List.of("d", "m", "requestId", "objectKey", "bucketName", "targetDate", "sha256")) {
                    var mixed = new JobParametersBuilder(valid).addString(key, "20261222").toJobParameters();
                    assertThrows(InvalidJobParametersException.class, () -> validator.validate(mixed));
                }
            }
        }
        var missing = new NutritionImportJobParametersValidator(new SystemProperties("10", Environment.LOCAL),
                mock(AwsProperties.class));
        assertThrows(InvalidJobParametersException.class, () -> missing.validate(manual));
        verifyNoInteractions(s3);
    }

    /**
     * 日次分析の手動入力を実在日と識別子に限定する。
     *
     * @throws InvalidJobParametersException
     *     正しい引数が拒否された場合
     */
    @Test
    void acceptsOnlyDateAndRunId() throws InvalidJobParametersException {
        for (var environment : Environment.values()) {
            var validator = validator(environment);
            validator.validate(source().toJobParameters());
            for (var builder : List.of(new JobParametersBuilder(), new JobParametersBuilder().addString("d", "20240229"),
                    new JobParametersBuilder().addString("run.id", "1"), source().addString("run.id", "a/b"),
                    source().addString("d", "20230229"), source().addString("d", "2024041"),
                    source().addString("d", "20240229", false), source().addLong("d", 20240229L))) {
                assertThrows(InvalidJobParametersException.class, () -> validator.validate(builder.toJobParameters()));
            }
            for (String name : List.of("bucketName", "filePath", "eventId", "objectKey", "requestId", "export",
                    "retryOf", "targetDate", "sha256", "versionId", "importId", "publishedVersionId")) {
                var mixed = source().addString(name, "1").toJobParameters();
                assertThrows(InvalidJobParametersException.class, () -> validator.validate(mixed));
            }
        }
        verifyNoInteractions(s3);
    }

    /**
     * 定時実行は予定時刻と固定の実行識別子で重複配送を判定する。
     *
     * @throws InvalidJobParametersException
     *     正しい予定時刻が拒否された場合
     */
    @Test
    void validatesScheduleAndRejectsSourceOverrides() throws InvalidJobParametersException {
        var dev = validator(Environment.DEV);
        var schedule = new JobParametersBuilder().addString("run.id", "scheduled")
                .addString("scheduledTime", "2024-02-29T16:00:00Z").toJobParameters();
        dev.validate(schedule);
        assertEquals("2024-02-29", DailyJobParametersValidator.targetDate(schedule).toString());
        var yearEnd = new JobParametersBuilder(schedule).addString("scheduledTime", "2025-12-31T18:00:00Z");
        assertEquals("2025-12-31", DailyJobParametersValidator.targetDate(yearEnd.toJobParameters()).toString());
        assertThrows(InvalidJobParametersException.class, () -> validator(Environment.LOCAL).validate(schedule));
        for (String name : List.of("objectKey", "bucketName", "eventId", "d", "retryOf", "export", "run.id")) {
            var mixed = new JobParametersBuilder(schedule).addString(name, "1").toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> dev.validate(mixed));
        }
        for (String invalid : List.of("not-a-date", "2026-02-29T16:00:00Z", "<aws.scheduler.scheduled-time>")) {
            var parameters = new JobParametersBuilder(schedule).addString("scheduledTime", invalid).toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> dev.validate(parameters));
        }
        verifyNoInteractions(s3);
    }

    /**
     * 両環境のバケットは設定で切り替え、旧イベントの引数を拒否する。
     */
    @Test
    void rejectsEventBucketInDev() {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("common-dev.yml"));
        String dev = yaml.getObject().getProperty("aws.s3.backet");
        yaml.setResources(new ClassPathResource("common-local.yml"));
        String local = yaml.getObject().getProperty("aws.s3.backet");
        assertNotNull(local);
        assertNotEquals(local, dev);
        for (String bucket : List.of(dev, local)) {
            var event = source().addString("eventId", "event-1").addString("bucketName", bucket).toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> validator(Environment.DEV).validate(event));
        }
    }

    /**
     * 指定環境の許可条件を組み立てる。
     *
     * @param environment
     *     検証対象環境
     * @return 実行前検証
     */
    private DailyJobParametersValidator validator(Environment environment) {
        var aws = mock(AwsProperties.class);
        when(aws.backet()).thenReturn("allowed");
        return new DailyJobParametersValidator(new SystemProperties("10", environment), aws);
    }

    /**
     * 実行元が発行する識別パラメータを作る。
     *
     * @return 取得元を含まないパラメータ
     */
    private JobParametersBuilder source() {
        return new JobParametersBuilder().addString("run.id", "run-1").addString("d", "20240229");
    }
}
