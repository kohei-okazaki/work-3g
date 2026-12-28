package jp.co.ha.dashboard.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jp.co.ha.dashboard.view.DashboardView;

/**
 * 確認画面を操作の識別子として、確認時の発行と確定時の照合を対にする。
 *
 * @see jp.co.ha.dashboard.login.auth.DashboardAuthInterceptor
 * @version 1.0.0
 */
@Inherited
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface MultiSubmitToken {

    /** 確定フォームの送信項目名とセッション属性名の接頭辞 */
    String TOKEN_NAME = "multiSubmitToken";

    /**
     * 発行と照合の対象となる確認画面を返す。
     *
     * @return 入力検証に成功した場合の確認画面
     */
    DashboardView value();

    /**
     * 確定時にトークンを消費するかを返す。
     *
     * @return 確定時はtrue、確認時はfalse
     */
    boolean check() default false;
}
