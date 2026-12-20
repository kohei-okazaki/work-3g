package jp.co.ha.db;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * ha-db の本番クラスの配置と依存方向を検証する。
 *
 * @version 1.0.0
 */
public class DbArchitectureTest {

    /** テスト用の型を除いた検査対象 */
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("jp.co.ha.db", "jp.co.ha.common");

    /**
     * Mapper を mapper 直下に配置する。
     */
    @Test
    void placesMappersTogether() {
        classes().that().resideInAPackage("jp.co.ha.db..")
                .and().haveSimpleNameEndingWith("Mapper")
                .should().resideInAPackage("jp.co.ha.db.mapper").check(CLASSES);
    }

    /**
     * 検査対象の読み込みとモジュールの依存方向を確認する。
     */
    @Test
    void checksModuleDependencies() {
        assertTrue(CLASSES.contain(jp.co.ha.db.config.DbConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.common.config.CommonConfig.class));
        noClasses().that().resideInAPackage("jp.co.ha.db..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.api..",
                        "jp.co.ha.root..",
                        "jp.co.ha.dashboard..",
                        "jp.co.ha.batch..",
                        "jp.co.ha.business..")
                .check(CLASSES);
        slices().matching("jp.co.ha.(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
