package jp.co.ha.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.BaseRuntimeException;

/**
 * 各モジュールの本番クラスについて、名前や可視性にかかわらず自作例外の継承先を検査する。
 *
 * @version 1.0.0
 */
public class ExceptionArchitectureTest {

    /** 検査例外のないモジュールでも、実行時例外の検査は独立して行う。 */
    private static final ArchRule CHECKED = classes().that().areAssignableTo(Exception.class)
            .and().areNotAssignableTo(RuntimeException.class)
            .should().beAssignableTo(BaseException.class).allowEmptyShould(true);
    /** 基底クラス自身と、業務上の分類のために間接継承した例外も許可する。 */
    private static final ArchRule UNCHECKED = classes().that().areAssignableTo(RuntimeException.class)
            .should().beAssignableTo(BaseRuntimeException.class).allowEmptyShould(true);

    /** 依存先の JAR やテストを除き、当該モジュールの本番出力だけを検査する。 */
    @Test
    void checksProductionExceptions() {
        var production = new ClassFileImporter().importPath("target/classes");
        assertFalse(production.isEmpty(), "本番クラスを読み込めませんでした");
        assertAll(() -> CHECKED.check(production), () -> UNCHECKED.check(production));
    }

    /** 標準例外を経由した違反でも、対象のネストクラスと期待する基底クラスを報告する。 */
    @Test
    void reportsWrongBaseClasses() {
        var examples = new ClassFileImporter().importClasses(ReadFailure.class, InvalidState.class);
        var checked = assertThrows(AssertionError.class, () -> CHECKED.check(examples));
        assertTrue(checked.getMessage().contains(ReadFailure.class.getName()));
        assertTrue(checked.getMessage().contains(BaseException.class.getName()));
        assertFalse(checked.getMessage().contains(InvalidState.class.getName()));
        var unchecked = assertThrows(AssertionError.class, () -> UNCHECKED.check(examples));
        assertTrue(unchecked.getMessage().contains(InvalidState.class.getName()));
        assertTrue(unchecked.getMessage().contains(BaseRuntimeException.class.getName()));
    }

    /**
     * 検査例外の規約違反を再現するテスト専用の型。
     *
     * @version 1.0.0
     */
    public static final class ReadFailure extends IOException {
        /** 直列化バージョン */
        private static final long serialVersionUID = 1L;
    }

    /**
     * 非検査例外の規約違反を再現するテスト専用の型。
     *
     * @version 1.0.0
     */
    public static final class InvalidState extends IllegalStateException {
        /** 直列化バージョン */
        private static final long serialVersionUID = 1L;
    }
}
