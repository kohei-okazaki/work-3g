package jp.co.ha.common.system;

import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;
import org.springframework.validation.annotation.Validated;

import jp.co.ha.common.type.BaseEnum;

/**
 * 共通処理が使用するページング設定と実行環境を保持する。
 *
 * @param paging
 *     ページング数
 * @param environment
 *     環境名
 * @version 1.0.0
 */
@ConfigurationProperties("system")
@Validated
public record SystemProperties(
        @NotNull String paging,
        @Name("env") @NotNull Environment environment) {

    /**
     * 環境名の列挙
     *
     * @version 1.0.0
     */
    public static enum Environment implements BaseEnum {

        /** ローカル環境 */
        LOCAL("local"),
        /** dev環境 */
        DEV("dev");

        /** 環境設定ファイルで指定する環境名。 */
        private String value;

        /**
         * 環境設定ファイルの値と実行環境を対応付ける。
         *
         * @param value
         *     環境設定ファイルで指定する実行環境名
         */
        private Environment(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * 設定上の実行環境名に対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static Environment of(String value) {
            return BaseEnum.of(Environment.class, value);
        }

    }

}
