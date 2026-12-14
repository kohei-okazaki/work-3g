package jp.co.ha.common.system;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

/**
 * セッションの共通機能および旧来のBean検索クラスの廃止を検証する。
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

    /** 共通モジュールから旧来のBean検索クラスが読み込めないことを確認する。 */
    @Test
    void doesNotExposeLegacyBeanLookup() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName(
                "jp.co.ha.common.system.BeanLoader", false, getClass().getClassLoader()));
    }
}
