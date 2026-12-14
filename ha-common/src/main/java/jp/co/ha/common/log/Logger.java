package jp.co.ha.common.log;

import jp.co.ha.common.type.BaseEnum;

/**
 * ロガークラス
 *
 * @version 1.0.0
 */
public class Logger {

    /** ロガー */
    private org.slf4j.Logger logger;

    /**
     * アプリケーションのログ出力を指定したSLF4Jロガーに委譲する。
     *
     * @param logger
     *     実際のログ出力に使用するSLF4Jのロガー
     */
    Logger(org.slf4j.Logger logger) {
        this.logger = logger;
    }

    /**
     * Debugログを出力する
     *
     * @param bean
     *     対象となるJavaオブジェクト
     */
    public void debugBean(Object bean) {
        logger.debug(LogMessageFactory.toString(bean));
    }

    /**
     * Debugログを出力する
     *
     * @param msg
     *     ログメッセージ
     */
    public void debug(String msg) {
        logger.debug(msg);
    }

    /**
     * INFOログ用の計測や整形が必要かを判定する。
     *
     * @return INFOログが有効な場合はtrue
     */
    public boolean isInfoEnabled() {
        return logger.isInfoEnabled();
    }

    /**
     * Infoログを出力する
     *
     * @param bean
     *     対象となるJavaオブジェクト
     */
    public void infoBean(Object bean) {
        logger.info(LogMessageFactory.toString(bean));
    }

    /**
     * Infoログを出力する
     *
     * @param msg
     *     ログメッセージ
     */
    public void info(String msg) {
        logger.info(msg);
    }

    /**
     * Warnログを出力する
     *
     * @param bean
     *     対象となるJavaオブジェクト
     */
    public void warnBean(Object bean) {
        logger.warn(LogMessageFactory.toString(bean));
    }

    /**
     * Warnログを出力する
     *
     * @param bean
     *     対象となるJavaオブジェクト
     * @param t
     *     例外
     */
    public void warnBean(Object bean, Throwable t) {
        logger.warn(LogMessageFactory.toString(bean), t);
    }

    /**
     * Warnログを出力する
     *
     * @param msg
     *     ログメッセージ
     */
    public void warn(String msg) {
        logger.warn(msg);
    }

    /**
     * Warnログを出力する
     *
     * @param msg
     *     ログメッセージ
     * @param t
     *     例外
     */
    public void warn(String msg, Throwable t) {
        logger.warn(msg, t);
    }

    /**
     * Errorログを出力する
     *
     * @param bean
     *     対象となるJavaオブジェクト
     */
    public void errorBean(Object bean) {
        logger.error(LogMessageFactory.toString(bean));
    }

    /**
     * Errorログを出力する
     *
     * @param bean
     *     対象となるJavaオブジェクト
     * @param t
     *     例外
     */
    public void errorBean(Object bean, Throwable t) {
        logger.error(LogMessageFactory.toString(bean), t);
    }

    /**
     * Errorログを出力する
     *
     * @param msg
     *     ログメッセージ
     */
    public void error(String msg) {
        logger.error(msg);
    }

    /**
     * Errorログを出力する
     *
     * @param msg
     *     ログメッセージ
     * @param t
     *     例外
     */
    public void error(String msg, Throwable t) {
        logger.error(msg, t);
    }

    /**
     * ログレベルの列挙
     *
     * @version 1.0.0
     */
    public static enum LogLevel implements BaseEnum {

        /** デバッグ情報を出力するログレベル。 */
        DEBUG("DEBUG"),
        /** 処理の進行状況を通知するログレベル。 */
        INFO("INFO"),
        /** 継続できる異常を通知するログレベル。 */
        WARN("WARN"),
        /** 処理の失敗を通知するログレベル。 */
        ERROR("ERROR");

        /** ログ出力時に使用するレベル名。 */
        private String value;

        /**
         * SLF4Jの出力処理を選択するログレベル名を設定する。
         *
         * @param value
         *     ログレベルを識別する名前
         */
        private LogLevel(String value) {
            this.value = value;
        }

        @Override
        public String getValue() {
            return this.value;
        }

        /**
         * ログレベル名に対応する列挙定数を検索する。
         *
         * @see jp.co.ha.common.type.BaseEnum#of(Class, String)
         * @param value
         *     値
         * @return 対応する列挙定数。未定義の場合は{@code null}
         */
        public static LogLevel of(String value) {
            return BaseEnum.of(LogLevel.class, value);
        }
    }

}
