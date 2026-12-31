package jp.co.ha.batch.base;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

/**
 * 定期分析の識別引数と予定時刻からの日本日付の確定を検証する。
 *
 * @version 1.0.0
 */
public class AiHealthJobParametersValidatorTest {

    /** 日本時間で3月2日に再配送される状況 */
    private final AiHealthJobParametersValidator validator = new AiHealthJobParametersValidator(
            Clock.fixed(Instant.parse("2024-03-01T15:00:00Z"), ZoneOffset.UTC));

    /**
     * 月初の予定時刻を固定し、再配送時も手動再開と同じ基準日を得る。
     *
     * @throws Exception
     *     有効な日付が拒否された場合
     */
    @Test
    void fixesTokyoDayAcrossDelayedDelivery() throws Exception {
        for (String time : new String[] { "2024-02-29T15:00:00Z", "2024-03-01T06:00:00+09:00" }) {
            var scheduled = new JobParametersBuilder().addString("analysisType", "MONTHLY")
                    .addString("scheduledTime", time).addString("run.id", "scheduled").toJobParameters();
            validator.validate(scheduled);
            assertEquals(LocalDate.of(2024, 3, 1), AiHealthJobParametersValidator.baseDate(scheduled));
        }
        validator.validate(manual().toJobParameters());
        assertEquals(LocalDate.of(2024, 3, 1), AiHealthJobParametersValidator.baseDate(manual().toJobParameters()));
    }

    /**
     * 形式不正、存在しない日、当日以降、比較期間を取得できない日を拒否する。
     *
     * @param day
     *     分析終了日
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "2024029", "20240229Z", "20230229", "20240302", "20240303", "10010101" })
    void rejectsInvalidDay(String day) {
        reject(new JobParametersBuilder().addString("analysisType", "MONTHLY")
                .addString("run.id", "retry").addString("d", day).toJobParameters());
    }

    /**
     * オフセットなし、未来の時刻、存在しない予定日を拒否する。
     *
     * @param time
     *     予定時刻
     */
    @ParameterizedTest
    @ValueSource(strings = { "", "2024-02-29", "2024-03-01T06:00:00", "2024-03-01T15:00:01Z", "2024-02-30T01:00Z" })
    void rejectsInvalidScheduledTime(String time) {
        reject(new JobParametersBuilder().addString("analysisType", "WEEKLY").addString("scheduledTime", time)
                .addString("run.id", "scheduled").toJobParameters());
    }

    /** 不明な引数、形式、区分、識別子と引数の過不足を拒否する。 */
    @Test
    void requiresExactlyOneSourceAndValidIdentifyingStrings() {
        reject(new JobParameters());
        reject(manual().addString("scheduledTime", "2024-02-29T22:00:00Z").toJobParameters());
        reject(manual().addString("limit", "2").toJobParameters());
        reject(new JobParametersBuilder().addString("analysisType", "WEEKLY").addString("run.id", "a").toJobParameters());
        reject(new JobParametersBuilder().addString("analysisType", "WEEKLY").addString("d", "20240229").toJobParameters());
        var dated = new JobParametersBuilder().addString("run.id", "id").addString("d", "20240229").toJobParameters();
        reject(dated);
        reject(new JobParametersBuilder(dated).addString("analysisType", "DAILY").toJobParameters());
        reject(new JobParametersBuilder(dated).addString("analysisType", "MONTHLY", false).toJobParameters());
        reject(new JobParametersBuilder(dated).addLong("analysisType", 7L).toJobParameters());
        for (String id : new String[] { "scheduled", "", "x".repeat(129), "a/b" }) {
            reject(new JobParametersBuilder().addString("analysisType", "WEEKLY").addString("d", "20240229")
                    .addString("run.id", id).toJobParameters());
        }
    }

    /**
     * 閏日終了の再実行引数を用意する。
     *
     * @return 識別引数を設定したビルダー
     */
    private JobParametersBuilder manual() {
        return new JobParametersBuilder().addString("analysisType", "WEEKLY").addString("d", "20240229")
                .addString("run.id", "run_1-2.3");
    }

    /**
     * 不正な引数を業務処理開始前に拒否する。
     *
     * @param parameters
     *     検証する引数
     */
    private void reject(JobParameters parameters) {
        assertThrows(InvalidJobParametersException.class, () -> validator.validate(parameters));
    }
}
