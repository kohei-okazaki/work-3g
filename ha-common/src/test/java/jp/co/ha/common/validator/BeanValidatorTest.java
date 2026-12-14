package jp.co.ha.common.validator;

import static jp.co.ha.common.validator.LengthMode.GREATER_EQUAL;
import static jp.co.ha.common.validator.LengthMode.GREATER_THAN;
import static jp.co.ha.common.validator.LengthMode.LESS_EQUAL;
import static jp.co.ha.common.validator.LengthMode.LESS_THAN;
import static org.junit.jupiter.api.Assertions.*;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import jp.co.ha.common.BaseCommonTest;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.RegexType;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.validator.annotation.Pattern;

/**
 * {@linkplain BeanValidator} のjUnit
 *
 * @version 1.0.0
 */
public class BeanValidatorTest extends BaseCommonTest {

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    /** 共通エラー変換まで確認する入力検証処理。 */
    private BeanValidator validator = new BeanValidator(validatorFactory.getValidator());

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /** 入力検証のテストケースを識別するためのロガー。 */
    private final static Logger LOG = LoggerFactory.getLogger(BeanValidatorTest.class);

    /**
     * 必須入力の有無に応じた検証結果を確認する。
     *
     * @see BeanValidator#validate
     */
    @Test
    public void requiredTest() {
        {
            LOG.debug("#requiredTest");
            RequiredTestBean bean = new RequiredTestBean();

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }
        {
            LOG.debug("#requiredTest");
            RequiredTestBean bean = new RequiredTestBean();
            bean.setName("test");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }
    }

    /**
     * 最小文字数の境界を含む場合と含まない場合の検証結果を確認する。
     *
     * @see BeanValidator#validate
     */
    @Test
    public void minLengthTest() {

        // =を含むケース
        {
            LOG.debug("#minLengthTest");
            MinEqualsLengthTestBean bean = new MinEqualsLengthTestBean();
            bean.setName("1234");

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }
        {
            LOG.debug("#minLengthTest");
            MinEqualsLengthTestBean bean = new MinEqualsLengthTestBean();
            bean.setName("123");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }
        {
            LOG.debug("#minLengthTest");
            MinEqualsLengthTestBean bean = new MinEqualsLengthTestBean();
            bean.setName("12");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }

        // =を含まないケース
        {
            LOG.debug("#minLengthTest");
            MinLengthTestBean bean = new MinLengthTestBean();
            bean.setName("1234");

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }
        {
            LOG.debug("#minLengthTest");
            MinLengthTestBean bean = new MinLengthTestBean();
            bean.setName("123");

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }
        {
            LOG.debug("#minLengthTest");
            MinLengthTestBean bean = new MinLengthTestBean();
            bean.setName("12");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }
    }

    /**
     * 最大文字数の境界を含む場合と含まない場合の検証結果を確認する。
     *
     * @see BeanValidator#validate
     */
    @Test
    public void maxLengthTest() {

        // =を含むケース
        {
            LOG.debug("#maxLengthTest");
            MaxEqualsLengthTestBean bean = new MaxEqualsLengthTestBean();
            bean.setName("1234");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }
        {
            LOG.debug("#maxLengthTest");
            MaxEqualsLengthTestBean bean = new MaxEqualsLengthTestBean();
            bean.setName("123");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }
        {
            LOG.debug("#maxLengthTest");
            MaxEqualsLengthTestBean bean = new MaxEqualsLengthTestBean();
            bean.setName("12");

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }

        // =を含まないケース
        {
            LOG.debug("#maxLengthTest");
            MaxLengthTestBean bean = new MaxLengthTestBean();
            bean.setName("1234");

            ValidateErrorResult result = validator.validate(bean);
            assertFalse(result.hasError());
        }
        {
            LOG.debug("#maxLengthTest");
            MaxLengthTestBean bean = new MaxLengthTestBean();
            bean.setName("123");

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }
        {
            LOG.debug("#maxLengthTest");
            MaxLengthTestBean bean = new MaxLengthTestBean();
            bean.setName("12");

            ValidateErrorResult result = validator.validate(bean);
            assertTrue(result.hasError());
        }
    }

    /**
     * 半角数字と半角英字について正規表現の適合性を判定できることを確認する。
     *
     * @see BeanValidator#validate
     */
    @Test
    public void patternTest() {
        {
            // 半角数字
            {
                LOG.debug("#patternTest");
                HalfNumberPatternTestBean bean = new HalfNumberPatternTestBean();
                bean.setValue("1");

                ValidateErrorResult result = validator.validate(bean);
                assertFalse(result.hasError());
            }
            {
                LOG.debug("#patternTest");
                HalfNumberPatternTestBean bean = new HalfNumberPatternTestBean();
                bean.setValue("a");

                ValidateErrorResult result = validator.validate(bean);
                assertTrue(result.hasError());
            }
            {
                LOG.debug("#patternTest");
                HalfNumberPatternTestBean bean = new HalfNumberPatternTestBean();
                bean.setValue("1a");

                ValidateErrorResult result = validator.validate(bean);
                assertTrue(result.hasError());
            }
        }

        {
            // 半角英数字
            {
                LOG.debug("#patternTest");
                HalfCharPatternTestBean bean = new HalfCharPatternTestBean();
                bean.setValue("1");

                ValidateErrorResult result = validator.validate(bean);
                assertFalse(result.hasError());
            }
            {
                LOG.debug("#patternTest");
                HalfCharPatternTestBean bean = new HalfCharPatternTestBean();
                bean.setValue("a");

                ValidateErrorResult result = validator.validate(bean);
                assertFalse(result.hasError());
            }
            {
                LOG.debug("#patternTest");
                HalfCharPatternTestBean bean = new HalfCharPatternTestBean();
                bean.setValue("1a");

                ValidateErrorResult result = validator.validate(bean);
                assertFalse(result.hasError());
            }
            {
                LOG.debug("#patternTest");
                HalfCharPatternTestBean bean = new HalfCharPatternTestBean();
                bean.setValue("あ");

                ValidateErrorResult result = validator.validate(bean);
                assertTrue(result.hasError());
            }
        }

    }

    /**
     * 必須入力の検証に使うテストデータ。
     *
     * @version 1.0.0
     */
    public static class RequiredTestBean {

        /** 必須入力の検証に使う文字列。 */
        @NotBlank
        private String name;

        /**
         * nameを設定する
         *
         * @param name
         *     文字数または必須制約を検証する入力文字列
         */
        public void setName(String name) {
            this.name = name;
        }

        /**
         * nameを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getName() {
            return name;
        }
    }

    /**
     * MinEqualsLengthTestBean<br>
     * XX以下のテストで使用
     *
     * @version 1.0.0
     */
    public static class MinEqualsLengthTestBean {

        /** 最小文字数の境界を含む検証に使う文字列。 */
        @Length(length = 3, mode = LESS_EQUAL)
        private String name;

        /**
         * nameを設定する
         *
         * @param name
         *     文字数または必須制約を検証する入力文字列
         */
        public void setName(String name) {
            this.name = name;
        }

        /**
         * nameを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getName() {
            return name;
        }
    }

    /**
     * MinLengthTestBean<br>
     * XX未満のテストで使用
     *
     * @version 1.0.0
     */
    public static class MinLengthTestBean {

        /** 最小文字数の境界を含まない検証に使う文字列。 */
        @Length(length = 3, mode = LESS_THAN)
        private String name;

        /**
         * nameを設定する
         *
         * @param name
         *     文字数または必須制約を検証する入力文字列
         */
        public void setName(String name) {
            this.name = name;
        }

        /**
         * nameを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getName() {
            return name;
        }

    }

    /**
     * MaxEqualsLengthTestBean<br>
     * XX以上のテストで使用
     *
     * @version 1.0.0
     */
    public static class MaxEqualsLengthTestBean {

        /** 最大文字数の境界を含む検証に使う文字列。 */
        @Length(length = 3, mode = GREATER_EQUAL)
        private String name;

        /**
         * nameを設定する
         *
         * @param name
         *     文字数または必須制約を検証する入力文字列
         */
        public void setName(String name) {
            this.name = name;
        }

        /**
         * nameを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getName() {
            return name;
        }
    }

    /**
     * MaxLengthTestBean<br>
     * XXより大きいのテストで使用
     *
     * @version 1.0.0
     */
    public static class MaxLengthTestBean {

        /** 最大文字数の境界を含まない検証に使う文字列。 */
        @Length(length = 3, mode = GREATER_THAN)
        private String name;

        /**
         * nameを設定する
         *
         * @param name
         *     文字数または必須制約を検証する入力文字列
         */
        public void setName(String name) {
            this.name = name;
        }

        /**
         * nameを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getName() {
            return name;
        }

    }

    /**
     * 半角数字の正規表現による検証に使うテストデータ。
     *
     * @version 1.0.0
     */
    public static class HalfNumberPatternTestBean {

        /** 半角数字の検証に使う文字列。 */
        @Pattern(regixPattern = RegexType.HALF_NUMBER)
        private String value;

        /**
         * valueを設定する
         *
         * @param value
         *     正規表現による検証対象の入力文字列
         */
        public void setValue(String value) {
            this.value = value;
        }

        /**
         * valueを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getValue() {
            return value;
        }

    }

    /**
     * 半角英字の正規表現による検証に使うテストデータ。
     *
     * @version 1.0.0
     */
    public static class HalfCharPatternTestBean {

        /** 半角英字の検証に使う文字列。 */
        @Pattern(regixPattern = RegexType.HALF_CHAR)
        private String value;

        /**
         * valueを設定する
         *
         * @param value
         *     正規表現による検証対象の入力文字列
         */
        public void setValue(String value) {
            this.value = value;
        }

        /**
         * valueを返す
         *
         * @return 検証対象の入力文字列
         */
        public String getValue() {
            return value;
        }

    }
}
