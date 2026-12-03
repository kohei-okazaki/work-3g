package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.util.DateTimeUtil.DateFormatType;
import jp.co.ha.common.util.DateTimeUtil.ZoneIdType;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.json.JsonMapper;

/**
 * 日付、JavaBean、HTTPステータス、関数インターフェースの共通処理を検証する。
 *
 * @version 1.0.0
 */
public class CommonUtilitiesTest {

    /** 閏日を扱う日時の変換、月末、範囲判定を確認する。 */
    @Test
    void handlesLeapYearAndDatesInStrictFormat() {
        LocalDate leapDay = LocalDate.of(2024, 2, 29);
        assertEquals(29, DateTimeUtil.getLastDayOfMonth(leapDay));
        assertEquals(leapDay, DateTimeUtil.getLocalDateList(leapDay).getLast());
        assertEquals("20240229", DateTimeUtil.toString(leapDay, DateFormatType.YYYYMMDD_NOSEP));
        assertTrue(DateTimeUtil.isDate("2024/02/29", DateFormatType.YYYYMMDD));
        assertFalse(DateTimeUtil.isDate("2023/02/29", DateFormatType.YYYYMMDD));
        assertEquals(LocalDateTime.of(2024, 2, 29, 23, 59, 59), DateTimeUtil.getEndDay(leapDay));
        assertEquals(ZoneId.of("Asia/Tokyo"), ZoneIdType.of("Asia/Tokyo").getZoneId());
    }

    /** Beanの継承項目がコピーされ、名前指定でコピーから外せることを確認する。 */
    @Test
    void copiesInheritedPropertiesWhileRespectingExclusions() {
        NamedBean source = new NamedBean();
        source.setLabel("source");
        NamedBean destination = new NamedBean();
        destination.setLabel("destination");

        BeanUtil.copy(source, destination, "label");
        assertEquals("destination", destination.getLabel());

        BeanUtil.copy(source, destination);
        assertEquals("source", destination.getLabel());
    }

    /** HTTPステータスがJSON上で数値として読み書きされることを確認する。 */
    @Test
    void roundTripsHttpStatusAsANumericCode() {
        JsonMapper mapper = JsonMapper.builder().build();
        String json = mapper.writeValueAsString(new HttpStatusValue(HttpStatus.ACCEPTED));
        assertEquals(202, mapper.readTree(json).get("status").asInt());
        assertEquals(HttpStatus.ACCEPTED, mapper.readValue(json, HttpStatusValue.class).status());
    }

    /** コレクションの選択処理とチェック例外の伝播を確認する。 */
    @Test
    void supportsListSelectionAndCheckedConsumerFailures() {
        ListOperatorFunction<String> selectLast = List::getLast;
        assertEquals("latest", selectLast.get(List.of("old", "latest")));

        BaseException failure = new SystemException(CommonErrorCode.VALIDATE_ERROR, "invalid value");
        ThrowableBiConsumer<String, Integer> rejectValue = (field, value) -> {
            throw failure;
        };
        assertSame(failure, assertThrows(BaseException.class, () -> rejectValue.accept("field", -1)));
    }

    /**
     * 継承階層から取得されるBean項目を持つ基底クラス。
     *
     * @version 1.0.0
     */
    public static class AbstractNamedBean {
        /** コピー可否を確認する項目。 */
        private String label;

        /**
         * 継承先から参照するプロパティの値を取得する。
         *
         * @return Beanへ保存したラベル
         */
        public String getLabel() {
            return label;
        }

        /**
         * 継承されたプロパティの読み書きを確認するための値を設定する。
         *
         * @param label コピー元またはコピー先のラベル
         */
        public void setLabel(String label) {
            this.label = label;
        }
    }

    /**
     * 基底クラスの項目を継承するBean。
     *
     * @version 1.0.0
     */
    public static class NamedBean extends AbstractNamedBean {
    }

    /**
     * 数値形式でHTTPステータスを入出力するJSON入力。
     *
     * @param status HTTPレスポンスの結果コード
     * @version 1.0.0
     */
    public record HttpStatusValue(
            @JsonSerialize(using = HttpStatusSerializer.class)
            @JsonDeserialize(using = HttpStatusDeserializer.class)
            HttpStatus status) {
    }
}
