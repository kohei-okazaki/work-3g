package jp.co.ha.common.io.file.excel.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Excelダウンロードモデルアノテーション
 *
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ExcelDownloadModel {

    /**
     * Excel出力で作成するワークシートの名前を指定する。
     *
     * @return 出力先ワークシートの名前
     */
    String sheetName() default "Sheet1";

    /**
     * 表の先頭に書き込むヘッダーを指定する。
     *
     * @return 出力順に並べたヘッダーの値
     */
    String[] headerNames() default "";

    /**
     * 表の末尾に書き込むフッターを指定する。
     *
     * @return 出力順に並べたフッターの値
     */
    String[] footerNames() default "";
}
