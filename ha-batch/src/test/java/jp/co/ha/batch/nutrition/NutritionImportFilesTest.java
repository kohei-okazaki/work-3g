package jp.co.ha.batch.nutrition;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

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

    /** 承認済みファイル名と出力先の定義 */
    private final NutritionImportConfig config = new NutritionImportConfig();
    /** 承認済み原本 */
    private final FoodTableRevision revision = config.march2026Revision("https://example.invalid");
    /** うるう日の配置キー */
    private final String key = "foods/import/20240229/" + revision.fileName();
    /** 外部通信を行わない共通部品 */
    private final AwsS3Component s3 = mock(AwsS3Component.class);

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
     * 手動取込は設定バケットに固定し、分析出力の指定を制限する。
     *
     * @throws Exception
     *     検証またはファイル作成に失敗した場合
     */
    @Test
    void acceptsManualInput() throws Exception {
        var validator = validator(Environment.LOCAL);
        validator.validate(source().addString("retryOf", "1").toJobParameters());
        for (String name : List.of("bucketName", "filePath", "eventId")) {
            var mixed = source().addString(name, "extra").toJobParameters();
            assertThrows(InvalidJobParametersException.class, () -> validator.validate(mixed));
        }
        validator.validate(source().addString("export", "true").toJobParameters());
        assertThrows(InvalidJobParametersException.class,
                () -> validator.validate(source().addString("export", "unknown").toJobParameters()));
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
     * 予定時刻だけから配置日と原本を決定し、手動入力と混在させない。
     *
     * @throws InvalidJobParametersException
     *     正常な定時実行の入力が拒否された場合
     */
    @Test
    void validatesScheduleAndRejectsSourceOverrides() throws InvalidJobParametersException {
        var dev = validator(Environment.DEV);
        dev.validate(source().addString("retryOf", "40").toJobParameters());
        var time = "2024-02-29T16:00:00Z";
        var schedule = new JobParametersBuilder().addString("run.id", "run").addString("requestId", "request")
                .addString("scheduledTime", time).toJobParameters();
        dev.validate(schedule);
        assertThrows(InvalidJobParametersException.class, () -> validator(Environment.LOCAL).validate(schedule));
        for (String name : List.of("objectKey", "bucketName", "eventId", "targetDate", "retryOf", "export")) {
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
