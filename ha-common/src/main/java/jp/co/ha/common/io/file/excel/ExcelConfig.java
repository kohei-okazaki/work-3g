package jp.co.ha.common.io.file.excel;

import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.Builder;

/**
 * Excel設定情報保持クラス<br>
 * 今後、追加するExcel設定情報は本クラスで定義する<br>
 *
 * @version 1.0.0
 */
public class ExcelConfig {

    /** ファイル名 */
    private final String FILE_NAME;
    /** ダウンロードレスポンスに含めるファイル名の変換に使用する文字コード。 */
    private final Charset CHARSET;
    /** ヘッダ有無 */
    private final boolean HAS_HEADER;
    /** フッタ有無 */
    private final boolean HAS_FOOTER;
    /** マスク利用有無 */
    private final boolean USE_MASK;

    /**
     * ExcelConfigのビルダー
     *
     * @version 1.0.0
     */
    public static class ExcelConfigBuilder implements Builder<ExcelConfig> {

        /* 必須項目 */
        /** ファイル名 */
        private final String FILE_NAME;

        /* 任意項目 */
        /** ファイル名の変換に使用する文字コード。指定がなければUTF-8。 */
        private Charset charset = Charset.UTF_8;
        /** ヘッダ有無 */
        private boolean hasHeader = false;
        /** フッタ有無 */
        private boolean hasFooter = false;
        /** マスク利用有無 */
        private boolean useMask = false;

        /**
         * Excelファイル名を指定してダウンロード設定の組み立てを開始する。
         *
         * @param fileName
         *     ファイル名
         */
        public ExcelConfigBuilder(String fileName) {
            this.FILE_NAME = fileName;
        }

        /**
         * 文字コードを設定
         *
         * @param charset
         *     文字コード
         * @return 指定された条件を反映した、このビルダー
         */
        public ExcelConfigBuilder charset(Charset charset) {
            this.charset = charset;
            return this;
        }

        /**
         * ヘッダ有無を設定
         *
         * @param hasHeader
         *     ヘッダ有無
         * @return 指定された条件を反映した、このビルダー
         */
        public ExcelConfigBuilder hasHeader(boolean hasHeader) {
            this.hasHeader = hasHeader;
            return this;
        }

        /**
         * フッタ有無を設定
         *
         * @param hasFooter
         *     フッタ有無
         * @return 指定された条件を反映した、このビルダー
         */
        public ExcelConfigBuilder hasFooter(boolean hasFooter) {
            this.hasFooter = hasFooter;
            return this;
        }

        /**
         * マスク利用有無を設定
         *
         * @param useMask
         *     マスク利用有無
         * @return 指定された条件を反映した、このビルダー
         */
        public ExcelConfigBuilder useMask(boolean useMask) {
            this.useMask = useMask;
            return this;
        }

        @Override
        public ExcelConfig build() {
            return new ExcelConfig(this);
        }

    }

    /**
     * プライベートコンストラクタ<br>
     * ビルダーからのみインスタンスの生成を行うためprivateにする
     *
     * @param builder
     *     ExcelConfigのビルダー
     */
    private ExcelConfig(ExcelConfigBuilder builder) {
        this.FILE_NAME = builder.FILE_NAME;
        this.CHARSET = builder.charset;
        this.HAS_HEADER = builder.hasHeader;
        this.HAS_FOOTER = builder.hasFooter;
        this.USE_MASK = builder.useMask;
    }

    /**
     * fileNameを返す
     *
     * @return ダウンロード時に提示するExcelファイル名
     */
    public String getFileName() {
        return FILE_NAME;
    }

    /**
     * charsetを返す
     *
     * @return ダウンロードレスポンスに含めるファイル名の変換に使用する文字コード
     */
    public Charset getCharsetType() {
        return CHARSET;
    }

    /**
     * hasHeaderを返す
     *
     * @return ヘッダーを出力する場合は{@code true}
     */
    public boolean hasHeader() {
        return HAS_HEADER;
    }

    /**
     * hasFooterを返す
     *
     * @return フッターを出力する場合は{@code true}
     */
    public boolean hasFooter() {
        return HAS_FOOTER;
    }

    /**
     * useMaskを返す
     *
     * @return マスク処理を適用する場合は{@code true}
     */
    public boolean useMask() {
        return USE_MASK;
    }

}
