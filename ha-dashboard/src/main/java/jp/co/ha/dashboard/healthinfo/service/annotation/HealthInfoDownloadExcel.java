package jp.co.ha.dashboard.healthinfo.service.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.beans.factory.annotation.Qualifier;

/**
 * 健康情報登録画面の Excel 出力サービスを選択するための修飾子。
 *
 * @version 1.0.0
 */
@Inherited
@Documented
@Qualifier("healthInfoDownloadExcel")
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface HealthInfoDownloadExcel {

}
