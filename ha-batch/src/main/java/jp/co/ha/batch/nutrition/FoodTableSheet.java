package jp.co.ha.batch.nutrition;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.model.SharedStrings;

import jp.co.ha.batch.nutrition.FoodTableParser.Problem;
import jp.co.ha.batch.nutrition.FoodTableParser.Result;
import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.db.entity.FoodCategoryMt;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;
import jp.co.ha.db.entity.NutrientMt;

/**
 * 表全体のシートを1行ずつ読み、末尾に記録される結合情報まで検査する。<br>
 * ブックごとに生成し、XML の全セルや群別シートを保持しない。
 *
 * @version 1.0.0
 */
public final class FoodTableSheet {

    /** 成分識別子までの行数 */
    private static final int HEADER_ROWS = 12;
    /** 今回の版 ID */
    private final long versionId;
    /** 版ごとの件数・単位 */
    private final FoodImportCheck expected;
    /** 承認した原本の更新日見出し */
    private final String updateHeading;
    /** 承認された食品数から決めるデータ最終行 */
    private final int lastRow;
    /** 見出しの左上セルと原文 */
    private final Map<String, String> headers = new HashMap<>();
    /** 実際に定義されたセルの結合範囲 */
    private final Set<String> merges = new HashSet<>();
    /** 版内一意の食品番号 */
    private final Set<String> foodNumbers = new HashSet<>();
    /** 変換した食品 */
    private final List<FoodMt> foods = new ArrayList<>();
    /** 変換した食品別成分 */
    private final List<FoodNutritionMt> values = new ArrayList<>();
    /** 入力を含まない異常の一覧 */
    private final List<Problem> errors = new ArrayList<>();
    /** 直前の物理行番号 */
    private int previous;
    /** 末尾の空行などを除いた読込行数 */
    private int readCount;
    /** 対象外の物理行数 */
    private int excludedCount;

    /**
     * 食品行の範囲を確定する。
     *
     * @param versionId
     *     取込対象の版 ID
     * @param expected
     *     検証用の版別定義
     * @param updatedOn
     *     承認した原表更新日
     */
    FoodTableSheet(long versionId, FoodImportCheck expected, LocalDate updatedOn) {
        this.versionId = versionId;
        this.expected = expected;
        updateHeading = "更新日：" + updatedOn.format(DateTimeFormatter.ofPattern("uuuu年M月d日", Locale.JAPAN));
        lastRow = HEADER_ROWS + expected.categoryCounts().values().stream().mapToInt(Long::intValue).sum();
    }

    /**
     * 期待する群別シートと同じ定義を保存用に変換する。
     *
     * @return 版に属する分類
     */
    List<FoodCategoryMt> categories() {
        return FoodTableLayout.GROUPS.stream()
                .filter(group -> expected.categoryCounts().containsKey(group.code()))
                .map(group -> new FoodCategoryMt(versionId, group.code(), group.name())).toList();
    }

    /**
     * 表示書式を適用せず、セルの型と十進表記を読み取る。
     *
     * @param stream
     *     表全体の XML
     * @param strings
     *     ふりがなを除いた共有文字列
     * @throws XMLStreamException
     *     シートを解析できない場合
     */
    void read(InputStream stream, SharedStrings strings) throws XMLStreamException {
        var xml = XMLHelper.newXMLInputFactory().createXMLStreamReader(stream);
        try {
            while (xml.hasNext()) {
                if (xml.next() == XMLStreamConstants.START_ELEMENT) {
                    switch (xml.getLocalName()) {
                        case "row" -> readRow(xml, strings);
                        case "mergeCell" -> {
                            String range = xml.getAttributeValue(null, "ref");
                            if (!merges.add(range)) {
                                headerError(range, "結合範囲が重複しています");
                            }
                        }
                        default -> {
                            // 印刷設定や列幅は検査の対象外。
                        }
                    }
                }
            }
        } finally {
            xml.close();
        }
        validateHeaders();
    }

    /**
     * 群別件数、全組合せ、状態の分布を確認し、正常時だけ登録行を確定する。
     *
     * @return 取込へ渡す結果
     */
    Result result() {
        if (readCount == 0) {
            error(0, "", "食品件数", "食品がありません");
        } else if (errors.isEmpty()) {
            var groups = foods.stream().collect(Collectors.groupingBy(FoodMt::categoryCode, Collectors.counting()));
            var statuses = values.stream().collect(Collectors.groupingBy(
                    FoodNutritionMt::valueStatus, Collectors.counting()));
            if (!groups.equals(expected.categoryCounts())) {
                error(0, "A", "群別件数", "食品数が承認済みの定義と一致しません");
            }
            if (values.size() != foods.size() * expected.units().size() || !statuses.equals(expected.statusCounts())) {
                error(0, "", "成分件数", "全組合せまたは状態別件数が一致しません");
            }
        }
        int invalid = (int) errors.stream().mapToInt(Problem::row).filter(row -> row > HEADER_ROWS)
                .distinct().count();
        FoodChunk chunk = errors.isEmpty() ? new FoodChunk(categories(), nutrients(), foods, values) : null;
        return new Result(chunk, expected, readCount, excludedCount, invalid, errors);
    }

    /**
     * 位置が省略された空セルを詰めず、セル参照で項目を割り当てる。
     *
     * @param xml
     *     行開始位置のリーダー
     * @param strings
     *     共有文字列
     * @throws XMLStreamException
     *     行構造を解析できない場合
     */
    private void readRow(XMLStreamReader xml, SharedStrings strings) throws XMLStreamException {
        int row = Integer.parseInt(xml.getAttributeValue(null, "r"));
        if (row <= previous) {
            error(row, "A", "行番号", "重複または逆順の行です");
        }
        for (int missing = previous + 1; missing < row && missing <= lastRow; missing++) {
            if (missing <= HEADER_ROWS || row <= lastRow) {
                error(missing, "A", "行番号", "途中の行がありません");
            }
        }
        previous = row;
        Map<String, Cell> cells = new HashMap<>();
        while (xml.hasNext()) {
            int event = xml.next();
            if (event == XMLStreamConstants.END_ELEMENT && "row".equals(xml.getLocalName())) {
                break;
            }
            if (event == XMLStreamConstants.START_ELEMENT && "c".equals(xml.getLocalName())) {
                var ref = new CellReference(xml.getAttributeValue(null, "r"));
                String column = ref.getCellRefParts()[2];
                Cell cell = readCell(xml, strings, row, column);
                if (ref.getRow() + 1 != row || cells.putIfAbsent(column, cell) != null) {
                    error(row, column, "セル番地", "行番号の不一致または列の重複です");
                }
            }
        }
        cells.values().removeIf(cell -> cell.raw().isEmpty());
        if (row <= HEADER_ROWS) {
            excludedCount++;
            cells.forEach((column, cell) -> headers.put(column + row, cell.raw()));
        } else if (row > lastRow) {
            if (cells.isEmpty()) {
                excludedCount++;
            } else {
                cells.keySet().forEach(column -> error(row, column, "データ範囲", "最終行の後に値があります"));
            }
        } else {
            readCount++;
            if (cells.isEmpty()) {
                error(row, "A", "食品", "食品の範囲内に空行があります");
            } else {
                var data = new FoodTableRow(row, cells);
                var food = data.convert(versionId, expected, foodNumbers, values);
                errors.addAll(data.errors());
                foods.add(food);
            }
        }
    }

    /**
     * 数式のキャッシュ値や Excel エラーを数値として扱わない。
     *
     * @param xml
     *     セル開始位置のリーダー
     * @param strings
     *     共有文字列
     * @param row
     *     行番号
     * @param column
     *     列名
     * @return 原文と数値セルかどうか
     * @throws XMLStreamException
     *     セルの構造が不正な場合
     */
    private Cell readCell(XMLStreamReader xml, SharedStrings strings, int row, String column)
            throws XMLStreamException {
        String type = xml.getAttributeValue(null, "t");
        String raw = "";
        while (xml.hasNext()) {
            int event = xml.next();
            if (event == XMLStreamConstants.END_ELEMENT && "c".equals(xml.getLocalName())) {
                break;
            }
            if (event == XMLStreamConstants.START_ELEMENT) {
                if ("v".equals(xml.getLocalName())) {
                    raw = xml.getElementText();
                } else if ("f".equals(xml.getLocalName())) {
                    error(row, column, "数式", "数式セルは使用できません");
                }
            }
        }
        if ("s".equals(type)) {
            int index;
            try {
                index = Integer.parseInt(raw);
            } catch (NumberFormatException e) {
                error(row, column, "共有文字列", "参照番号が不正です");
                return Cell.EMPTY;
            }
            if (index < 0 || index >= strings.getUniqueCount()) {
                error(row, column, "共有文字列", "参照先がありません");
                return Cell.EMPTY;
            }
            return new Cell(strings.getItemAt(index).getString(), false);
        }
        if (type != null && !"n".equals(type)) {
            error(row, column, "セル型", "数値・共有文字列以外の型です");
            return Cell.EMPTY;
        }
        return new Cell(raw, true);
    }

    /**
     * 左上の見出しと結合範囲の両方を照合し、余計なセルや成分の入替も拒否する。
     */
    private void validateHeaders() {
        FoodTableLayout.HEADINGS.forEach((range, label) -> {
            String address = range.split(":")[0];
            if (range.contains(":") && !merges.remove(range)) {
                headerError(address, "結合範囲が一致しません");
            }
            String text = headers.getOrDefault(address, "").replaceAll("[\\s　]", "");
            headers.remove(address);
            String expectedLabel = "BJ1".equals(address) ? updateHeading : label;
            if (!expectedLabel.equals(text)) {
                headerError(address, "承認済みの表記と一致しません");
            }
        });
        merges.forEach(range -> headerError(range, "想定外の結合です"));
        Set<String> codes = new HashSet<>();
        for (var nutrient : FoodTableLayout.NUTRIENTS) {
            String address = nutrient.column() + HEADER_ROWS;
            String code = headers.getOrDefault(address, "").strip();
            headers.remove(address);
            if (!codes.add(code)) {
                error(HEADER_ROWS, nutrient.column(), "成分識別子", "重複しています");
            } else if (!nutrient.code().equals(code)) {
                error(HEADER_ROWS, nutrient.column(), "成分識別子", "欠落または列順の不一致です");
            }
        }
        headers.keySet().forEach(address -> headerError(address, "想定外の見出しです"));
    }

    /**
     * 確認済みの列順で成分を作成する。
     *
     * @return 表示順を付与した成分定義
     */
    private List<NutrientMt> nutrients() {
        List<NutrientMt> result = new ArrayList<>();
        for (var item : FoodTableLayout.NUTRIENTS) {
            result.add(new NutrientMt(versionId, item.code(), item.name(), item.unit(), item.scale(),
                    result.size() + 1));
        }
        return result;
    }

    /**
     * セルまたは結合範囲の先頭をエラー位置とする。
     *
     * @param range
     *     Excel の番地または範囲
     * @param reason
     *     不一致の理由
     */
    private void headerError(String range, String reason) {
        var ref = new CellReference(range.split(":")[0]);
        int row = ref.getRow() + 1;
        String field = switch (row) {
            case 1 -> "更新日";
            case 11 -> "単位";
            case 12 -> "成分識別子";
            default -> row <= HEADER_ROWS ? "見出し" : "データ範囲";
        };
        error(row, ref.getCellRefParts()[2], field, reason);
    }

    /**
     * 入力内容を転記せず異常を記録する。
     *
     * @param row
     *     行番号
     * @param column
     *     列名
     * @param field
     *     検証項目
     * @param reason
     *     異常の理由
     */
    private void error(int row, String column, String field, String reason) {
        errors.add(new Problem(FoodTableParser.SHEET, row, column, field, reason));
    }

    /**
     * 表示変換前のセル値。
     *
     * @param raw
     *     共有文字列の本文または XML の数値表記
     * @param numeric
     *     数値型の場合に真
     * @version 1.0.0
     */
    record Cell(String raw, boolean numeric) {

        /** 未定義セルと空文字は同じ空欄として扱う */
        static final Cell EMPTY = new Cell("", false);
    }
}
