package jp.co.ha.common.log;

/**
 * ロガーファクトリークラス
 *
 * @version 1.0.0
 */
public class LoggerFactory {

    /**
     * プライベートコンストラクタ
     */
    private LoggerFactory() {
    }

    /**
     * <code>Logger</code>を返す
     *
     * @param clazz
     *     クラス型
     * @return 対象クラスの名前を使って生成したロガー
     */
    public static Logger getLogger(Class<?> clazz) {
        return new Logger(org.slf4j.LoggerFactory.getLogger(clazz));
    }

}
