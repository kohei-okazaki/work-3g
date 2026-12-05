package jp.co.ha.common.io.file.excel.builder;

import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.servlet.view.AbstractView;

import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.annotation.ExcelDownloadModel;
import jp.co.ha.common.io.file.excel.model.BaseExcelModel;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.CollectionUtil;

/**
 * Excel出力の基底クラス
 *
 * @param <T>
 *     Excel出力モデル
 * @version 1.0.0
 */
public abstract class BaseExcelBuilder<T extends BaseExcelModel>
        extends AbstractView {

    /** XLSXデータを返すHTTPレスポンスのコンテンツタイプ。 */
    private static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /** ヘッダーを出力するときに使用する先頭行のインデックス。 */
    protected static final int HEADER_POSITION = 0;
    /** Excelモデルリスト */
    protected List<T> modelList;
    /** Excel設定情報 */
    protected ExcelConfig conf;

    /**
     * 出力設定と行データを保持し、レスポンスのコンテンツタイプにXLSXを指定する。
     *
     * @param conf
     *     Excel設定情報
     * @param modelList
     *     Excel出力モデルリスト
     */
    public BaseExcelBuilder(ExcelConfig conf, List<T> modelList) {
        setContentType(XLSX_CONTENT_TYPE);
        this.conf = conf;
        this.modelList = modelList;
    }

    @Override
    protected boolean generatesDownloadContent() {
        return true;
    }

    @Override
    protected final void renderMergedOutputModel(Map<String, Object> model,
            HttpServletRequest request, HttpServletResponse response) throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            buildExcelDocument(model, workbook, request, response);
            response.setContentType(getContentType());
            workbook.write(response.getOutputStream());
        }
    }

    /**
     * excelドキュメントを作成する
     *
     * @param model
     *     設定値Map
     * @param workbook
     *     Excelワークブック
     * @param request
     *     HTTPリクエスト
     * @param response
     *     HTTPレスポンス
     * @throws Exception
     *     初期化に失敗した場合
     */
    @SuppressWarnings("unchecked")
    protected void buildExcelDocument(Map<String, Object> model, Workbook workbook,
            HttpServletRequest request, HttpServletResponse response) throws Exception {

        init(response);
        String sheetName = getSheetName(
                (Class<BaseExcelModel>) BeanUtil.getParameterType(this.getClass()));
        Sheet sheet = workbook.createSheet(sheetName);

        if (this.conf.hasHeader()) {
            // ヘッダを書込
            writeHeader(sheet,
                    (Class<BaseExcelModel>) BeanUtil.getParameterType(this.getClass()));
        }

        // データを書込
        writeData(sheet);

        if (this.conf.hasFooter()) {
            // フッタを書込
            writeFooter(sheet,
                    (Class<BaseExcelModel>) BeanUtil.getParameterType(this.getClass()));
        }

    }

    /**
     * ヘッダを書込
     *
     * @param sheet
     *     書き込み対象のワークシート
     * @param clazz
     *     Excelモデルインターフェースクラス型
     */
    protected void writeHeader(Sheet sheet, Class<BaseExcelModel> clazz) {
        // ヘッダ名取得
        List<String> headerList = getHeaderList(clazz);
        for (int i = 0; i < headerList.size(); i++) {
            String header = headerList.get(i);
            Cell cell = getCell(sheet, HEADER_POSITION, i);
            setText(cell, header);
        }
    }

    /**
     * データを書込
     *
     * @param sheet
     *     書き込み対象のワークシート
     */
    protected abstract void writeData(Sheet sheet);

    /**
     * フッタを書込
     *
     * @param sheet
     *     書き込み対象のワークシート
     * @param clazz
     *     Excelモデルインターフェースクラス型
     */
    protected void writeFooter(Sheet sheet, Class<BaseExcelModel> clazz) {
        // フッタ名取得
        List<String> footer = getFooterList(clazz);
        for (int i = 0; i < footer.size(); i++) {
            String footerName = footer.get(i);
            Cell cell = null;
            if (conf.hasHeader()) {
                // ヘッダ利用する場合、ヘッダレコード + データレコードの行数にフッタを書き出す
                cell = getCell(sheet, modelList.size() + 1, i);
            } else {
                // ヘッダ利用しない場合、データレコードの行数のみ計算してフッタを書き出す
                cell = getCell(sheet, modelList.size(), i);
            }
            setText(cell, footerName);
        }
    }

    /**
     * 指定されたシートのrow行目のcol番目のセルを返す
     *
     * @param sheet
     *     書き込み対象のワークシート
     * @param row
     *     行数
     * @param col
     *     カラム位置
     * @return 指定行と列に対応するセル
     */
    protected Cell getCell(Sheet sheet, final int row, int col) {

        // row取得
        Row sheetRow = sheet.getRow(row);
        if (BeanUtil.isNull(sheetRow)) {
            sheetRow = sheet.createRow(row);
        }

        // cell取得
        Cell cell = sheetRow.getCell(col);
        if (BeanUtil.isNull(cell)) {
            cell = sheetRow.createCell(col);
        }
        return cell;
    }

    /**
     * 指定されたセルにtextを設定する
     *
     * @param cell
     *     文字列を設定するワークシートのセル
     * @param text
     *     テキスト
     */
    protected void setText(Cell cell, String text) {
        cell.setCellValue(text);
    }

    /**
     * シート名を取得する
     *
     * @param clazz
     *     ExcelDownloadModelアノテーションのついたクラス型
     * @return シート名
     */
    protected String getSheetName(Class<BaseExcelModel> clazz) {
        return clazz.getAnnotation(ExcelDownloadModel.class).sheetName();
    }

    /**
     * ヘッダ名を取得する
     *
     * @param clazz
     *     ExcelDownloadModelアノテーションのついたクラス型
     * @return 出力する順序に並んだExcelのヘッダー名
     */
    protected List<String> getHeaderList(Class<?> clazz) {
        return CollectionUtil
                .toList(clazz.getAnnotation(ExcelDownloadModel.class).headerNames());
    }

    /**
     * フッタ名を取得する
     *
     * @param clazz
     *     ExcelDownloadModelアノテーションのついたクラス型
     * @return 出力する順序に並んだExcelのフッター名
     */
    protected List<String> getFooterList(Class<?> clazz) {
        return CollectionUtil
                .toList(clazz.getAnnotation(ExcelDownloadModel.class).footerNames());
    }

    /**
     * 初期処理
     *
     * @param response
     *     Excelファイルを返すためのHTTPレスポンス
     * @throws UnsupportedEncodingException
     *     Encoding例外
     */
    private void init(HttpServletResponse response) throws UnsupportedEncodingException {

        String fileName = new String(
                "sample.xlsx".getBytes(conf.getCharsetType().getValue()), "ISO-8859-1");
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);
    }
}
