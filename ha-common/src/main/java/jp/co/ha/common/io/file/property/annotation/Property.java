package jp.co.ha.common.io.file.property.annotation;

import static java.lang.annotation.ElementType.*;
import static java.lang.annotation.RetentionPolicy.*;

import java.lang.annotation.Documented;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * プロパティに付与するアノテーション
 *
 * @version 1.0.0
 */
@Inherited
@Documented
@Retention(RUNTIME)
@Target(FIELD)
public @interface Property {

    /**
     * 名前
     *
     * @return フィールドと対応付けるプロパティのキー名
     */
    String name() default "";
}
