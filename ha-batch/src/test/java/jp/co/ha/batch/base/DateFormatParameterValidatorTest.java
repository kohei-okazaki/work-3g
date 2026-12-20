package jp.co.ha.batch.base;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;

/**
 * 日付パラメータの必須判定と形式検証を区別して確認する。
 *
 * @version 1.0.0
 */
public class DateFormatParameterValidatorTest {

    /**
     * 指定がない場合だけ必須判定で失敗し、正しい日付は受け付ける。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void required() throws Exception {
        var validator = new DateFormatParameterValidator("d", YYYYMMDD_NOSEP, true);
        var builder = new JobParametersBuilder();
        var missing = assertThrows(InvalidJobParametersException.class,
                () -> validator.validate(builder.toJobParameters()));
        assertEquals("job parameter required d", missing.getMessage());
        validator.validate(builder.addString("d", "20240229").toJobParameters());
    }

    /**
     * 省略可能な場合も指定された日付の形式は検証する。
     *
     * @throws Exception
     *     テスト対象の処理に失敗した場合
     */
    @Test
    void optional() throws Exception {
        var validator = new DateFormatParameterValidator("d", YYYYMMDD_NOSEP, false);
        var builder = new JobParametersBuilder();
        validator.validate(builder.toJobParameters());
        var invalid = builder.addString("d", "invalid").toJobParameters();
        var error = assertThrows(InvalidJobParametersException.class,
                () -> validator.validate(invalid));
        assertEquals("job parameter invalid d=invalid", error.getMessage());
    }
}
