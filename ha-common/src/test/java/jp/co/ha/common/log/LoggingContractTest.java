package jp.co.ha.common.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.Set;

import org.junit.jupiter.api.Test;

import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.common.log.annotation.LogParam;
import jp.co.ha.common.log.annotation.Mask;

/**
 * ログのマスキング、属性名、出力委譲、リクエスト識別子の扱いを検証する。
 *
 * @version 1.0.0
 */
public class LoggingContractTest {

    /**
     * 秘密項目のマスクと除外項目の扱いを確認する。
     *
     * @throws NoSuchFieldException
     *     検証用フィールドが存在しない場合
     */
    @Test
    void masksSensitiveFieldsAndOmitsIgnoredFields() throws NoSuchFieldException {
        String message = LogMessageFactory.toString(new LogPayload());
        assertEquals(Set.of("authentication=redacted", "label=public"),
                Set.of(message.split(",")));
        assertFalse(message.contains("sensitive-value"));
        var credential = LogPayload.class.getDeclaredField("credential");
        assertTrue(MaskExecutor.isMask(credential));
        assertEquals("redacted", MaskExecutor.getMask(credential));
    }

    /** ログレベルに応じたメソッドに整形済みの値と原因が渡ることを確認する。 */
    @Test
    void delegatesToSlf4jAtTheRequestedLevel() {
        org.slf4j.Logger backend = mock(org.slf4j.Logger.class);
        Logger logger = new Logger(backend);
        var cause = new IllegalStateException("failure");

        logger.infoBean(null);
        logger.warn("retry", cause);
        logger.error("failure");

        verify(backend).info("<NULL>");
        verify(backend).warn("retry", cause);
        verify(backend).error("failure");
        assertNotNull(LoggerFactory.getLogger(LoggingContractTest.class));
        assertEquals(Logger.LogLevel.WARN, Logger.LogLevel.of("WARN"));
    }

    /** スレッドのコンテキストに入れた識別子が削除後に初期値へ戻ることを確認する。 */
    @Test
    void storesAndRemovesDiagnosticContext() {
        String key = "logging-contract-test";
        try {
            MDC.put(key, "request-123");
            assertEquals("request-123", MDC.get(key));
            assertTrue(MDC.isContains(key));
        } finally {
            MDC.remove(key);
        }
        assertEquals("<NULL>", MDC.get(key));
    }

    /**
     * マスク、別名、除外が必要なフィールドを持つログ入力。
     *
     * @version 1.0.0
     */
    public static class LogPayload {
        /** マスクを適用して別名で出力する認証情報。 */
        @LogParam(name = "authentication")
        @Mask("redacted")
        private String credential = "sensitive-value";
        /** ログに出力してよい項目。 */
        private String label = "public";
        /** ログから除外する内部情報。 */
        @Ignore
        private String internal = "ignore-me";

        /**
         * ログ出力で名前を変換する項目の値を取得する。
         *
         * @return ログ用に公開可能な文字列
         */
        public String getLabel() {
            return label;
        }

        /**
         * ログ上の表現を確認するための項目値を設定する。
         *
         * @param label
         *     検証用の公開文字列
         */
        public void setLabel(String label) {
            this.label = label;
        }
    }
}
