package jp.co.ha.batch.nutrition;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.xml.stream.XMLStreamException;

import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JRuntimeException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.xssf.eventusermodel.ReadOnlySharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.xml.sax.SAXException;

import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;

/**
 * 取得済みの日本食品標準成分表を承認済みの版と照合し、未公開版へ登録可能な行を返す。<br>
 * ファイルの取得、履歴管理、DB への書き込みは呼び出し側で行う。
 *
 * @version 1.0.0
 */
public final class FoodTableParser {

    /** 唯一の取込対象。群別シートは再掲のため名前だけ照合する */
    static final String SHEET = "表全体";
    /** 展開前の読込上限。承認済みの第2章のファイルサイズ */
    static final int MAX_BYTES = 1_973_402;
    /** 承認したバイト列のハッシュ値 */
    private final String sha256;
    /** 公開時にも照合する期待分布 */
    private final FoodImportCheck expected;
    /** 表全体の BJ1 と照合する原表更新日 */
    private final LocalDate updatedOn;

    /**
     * 八訂増補2023年の2026年3月27日訂正版を対象とする。
     */
    public FoodTableParser() {
        this(FoodTableLayout.SHA256, FoodTableLayout.EXPECTED);
    }

    /**
     * 同じ列構成で行数を絞った試験用の定義を指定する。
     *
     * @param sha256
     *     承認済みの SHA-256
     * @param expected
     *     期待分布
     */
    FoodTableParser(String sha256, FoodImportCheck expected) {
        this(sha256, expected, FoodTableLayout.UPDATED_ON);
    }

    /**
     * 承認時のチェックサム・期待分布・更新日を一組で使用する。
     *
     * @param sha256
     *     原本のチェックサム
     * @param expected
     *     版の期待分布
     * @param updatedOn
     *     原表更新日
     */
    FoodTableParser(String sha256, FoodImportCheck expected, LocalDate updatedOn) {
        this.sha256 = sha256;
        this.expected = expected;
        this.updatedOn = updatedOn;
    }

    /**
     * 原本を展開前に照合し、成功・失敗を問わず入力を閉じる。
     *
     * @param input
     *     先頭から読み込める原本のストリーム
     * @param versionId
     *     この取込に割り当てた成分表版 ID
     * @return 全件の検証結果。問題があるときは登録用データを返さない
     */
    public Result parse(InputStream input, long versionId) {
        byte[] bytes;
        try (input) {
            bytes = input.readNBytes(MAX_BYTES + 1);
        } catch (IOException e) {
            return failure("入力", "原本を読み込めません");
        }
        return parse(bytes, versionId);
    }

    /**
     * 取込履歴のチェックサム計算と同じ原本を検査し、全件を変換する。
     *
     * @param bytes
     *     取得済みの原本
     * @param versionId
     *     今回の未公開版ID
     * @return 登録行または異常の詳細
     */
    Result parse(byte[] bytes, long versionId) {
        if (bytes.length > MAX_BYTES || FileMagic.valueOf(bytes) != FileMagic.OOXML) {
            return failure("ファイル形式", "対象の Excel 形式またはサイズではありません");
        }
        if (!sha256.equals(digest(bytes))) {
            return failure("SHA-256", "承認済みの原本と一致しません");
        }
        try (var book = OPCPackage.open(new ByteArrayInputStream(bytes))) {
            var sheets = new XSSFReader(book).getSheetIterator();
            Set<String> remaining = new LinkedHashSet<>();
            remaining.add(SHEET);
            var table = new FoodTableSheet(versionId, expected, updatedOn);
            for (var category : table.categories()) {
                remaining.add(Integer.parseInt(category.categoryCode()) + category.categoryName());
            }
            while (sheets.hasNext()) {
                try (var stream = sheets.next()) {
                    String name = sheets.getSheetName();
                    if (!remaining.remove(name)) {
                        return failure("シート", "想定外または重複したシートがあります");
                    }
                    if (SHEET.equals(name)) {
                        table.read(stream, new ReadOnlySharedStringsTable(book, false));
                    }
                }
            }
            if (!remaining.isEmpty()) {
                return new Result(null, expected, 0, 0, 0,
                        List.of(new Problem(remaining.iterator().next(), 0, "", "シート", "必要なシートがありません")));
            }
            return table.result();
        } catch (IOException | OpenXML4JException | OpenXML4JRuntimeException | POIXMLException
                | SAXException | XMLStreamException | IllegalArgumentException e) {
            return failure("ブック", "Excel の構造またはセル情報が壊れています");
        }
    }

    /**
     * 原本または分析連携ファイルのバイト列そのものを識別する。
     *
     * @param bytes
     *     圧縮状態のファイル
     * @return SHA-256 の小文字16進表記
     * @throws IllegalStateException
     *     実行環境が SHA-256 を提供しない場合
     */
    static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 を使用できません", e);
        }
    }

    /**
     * ブック単位の異常を食品行のエラーと区別する。
     *
     * @param field
     *     検査項目
     * @param reason
     *     入力値を含まない理由
     * @return ファイル異常の結果
     */
    private Result failure(String field, String reason) {
        return new Result(null, expected, 0, 0, 0, List.of(new Problem(SHEET, 0, "", field, reason)));
    }

    /**
     * 入力値や例外本文を含めずに異常を特定するための情報。
     *
     * @param sheet
     *     対象シート名
     * @param row
     *     Excel の行番号。ファイル全体の場合は0
     * @param column
     *     Excel の列名。列を特定しないときは空文字
     * @param field
     *     項目名または成分識別子
     * @param reason
     *     検査で検出した問題
     * @version 1.0.0
     */
    public record Problem(String sheet, int row, String column, String field, String reason) {
    }

    /**
     * 解析結果。異常があれば全件の受け渡しを止める。
     *
     * @param chunk
     *     検証済みの分類・成分・食品・明細。異常時は null
     * @param check
     *     公開判定用の版別期待値
     * @param readCount
     *     不正行を含む食品行数
     * @param excludedCount
     *     ヘッダーと末尾の空行の件数
     * @param errorCount
     *     不正な食品行の件数。同じ行は一度だけ数える
     * @param errors
     *     ファイル、レイアウト、食品行の異常の一覧
     * @version 1.0.0
     */
    public record Result(FoodChunk chunk, FoodImportCheck check, int readCount, int excludedCount,
            int errorCount, List<Problem> errors) {

        /**
         * 判定後のエラー一覧を固定する。
         *
         * @param chunk
         *     検証済みの登録行
         * @param check
         *     版別の期待値
         * @param readCount
         *     読込行数
         * @param excludedCount
         *     除外行数
         * @param errorCount
         *     不正行数
         * @param errors
         *     検出した異常
         */
        public Result {
            errors = List.copyOf(errors);
        }
    }
}
