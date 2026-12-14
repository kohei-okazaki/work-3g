package jp.co.ha.common.io.file.csv;

import java.nio.file.Path;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.QuoteMode;

/**
 * ダウンロードするファイルと利用者が選択した出力条件を保持する。
 *
 * @param file
 *     応答用のファイル名、保存時は保存先を含むパス
 * @param hasHeader
 *     先頭に列名を出力するか
 * @param hasFooter
 *     末尾に列名を出力するか
 * @param useMask
 *     健康情報をマスクするか
 * @param hasEnclosure
 *     全項目を二重引用符で囲むか
 * @version 1.0.0
 */
public record CsvDownloadOptions(Path file, boolean hasHeader, boolean hasFooter,
        boolean useMask, boolean hasEnclosure) {

    /**
     * 実行環境の改行と利用者の囲み設定を反映した出力形式を返す。
     *
     * @return CSV出力形式
     */
    public CSVFormat format() {
        return CSVFormat.RFC4180.builder()
                .setQuoteMode(hasEnclosure ? QuoteMode.ALL : QuoteMode.MINIMAL)
                .setRecordSeparator(System.lineSeparator()).get();
    }
}
