package jp.co.ha.common.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.NumberFormat;
import java.text.ParseException;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * セッション、Bean取得、メモリ表示の共通機能を検証する。
 *
 * @version 1.0.0
 */
public class SystemSupportTest {

    /** セッション属性の個別削除と一括削除を確認する。 */
    @Test
    void managesSessionAttributes() {
        SessionComponent component = new SessionComponent();
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertNull(component.getSessionId(request));

        MockHttpSession session = new MockHttpSession();
        request.setSession(session);
        component.setValue(session, "name", "unit");
        component.setValue(session, "count", 2);
        assertEquals(Optional.of("unit"), component.getValue(session, "name", String.class));
        assertEquals(session.getId(), component.getSessionId(request));

        component.removeValue(session, "name");
        assertEquals(Optional.empty(), component.getValue(session, "name", String.class));
        assertEquals(Optional.of(2), component.getValue(session, "count", Integer.class));
        component.removeValues(session);
        assertFalse(session.getAttributeNames().hasMoreElements());
    }

    /** Beanが一意の型だけを取得できることを確認する。 */
    @Test
    void resolvesOnlyUniqueBeans() {
        var original = (ApplicationContext)
                ReflectionTestUtils.getField(BeanLoader.class, "context");
        try (StaticApplicationContext context = new StaticApplicationContext()) {
            context.getBeanFactory().registerSingleton("text", "configured");
            context.getBeanFactory().registerSingleton("one", 1);
            context.getBeanFactory().registerSingleton("two", 2);
            context.refresh();
            BeanLoader.setContext(context);
            assertEquals("configured", BeanLoader.getBean(String.class));
            assertNull(BeanLoader.getBean(Long.class));
            assertNull(BeanLoader.getBean(Integer.class));
        } finally {
            BeanLoader.setContext(original);
        }
    }

    /**
     * JVMの使用量に単位が付き、割合が0から100で表されることを確認する。
     *
     * @throws ParseException
     *     表示された割合が数値として解釈できない場合
     */
    @Test
    void reportsProcessMemoryWithUnitAndPercentage() throws ParseException {
        SystemMemory memory = SystemMemory.getInstance();
        assertSame(memory, SystemMemory.getInstance());
        assertTrue(memory.getMemoryUsage().endsWith("KB"));
        double rate = NumberFormat.getInstance().parse(memory.getMemoryUsageRate()).doubleValue();
        assertTrue(rate >= 0 && rate <= 100, () -> "使用率: " + rate);
    }
}
