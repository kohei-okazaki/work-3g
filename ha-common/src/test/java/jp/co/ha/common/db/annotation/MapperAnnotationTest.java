package jp.co.ha.common.db.annotation;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Test;

/**
 * DBの暗号化アスペクトがエンティティーとCRUDメソッドの印を実行時に参照できることを検証する。
 *
 * @version 1.0.0
 */
public class MapperAnnotationTest {

    /** アスペクトが見る型とメソッドのアノテーションを実行時に使用できることを確認する。 */
    @Test
    void exposesCrudAndEntityAnnotationsAtRuntime() {
        assertEquals(RetentionPolicy.RUNTIME,
                Entity.class.getAnnotation(Retention.class).value());
        assertArrayEquals(new ElementType[] { ElementType.TYPE },
                Entity.class.getAnnotation(Target.class).value());
        for (var operation : java.util.List.of(Select.class, Insert.class, Update.class,
                Delete.class)) {
            assertEquals(RetentionPolicy.RUNTIME,
                    operation.getAnnotation(Retention.class).value(), operation::getName);
            assertArrayEquals(new ElementType[] { ElementType.METHOD },
                    operation.getAnnotation(Target.class).value(),
                    operation::getName);
        }
    }
}
