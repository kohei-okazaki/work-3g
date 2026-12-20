package jp.co.ha.business;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * ha-business の本番クラスの配置と依存方向を検証する。
 *
 * @version 1.0.0
 */
public class BusinessArchitectureTest {

    /** テスト用の型を除いた検査対象 */
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("jp.co.ha");

    /**
     * Service の契約と実装を機能別に配置する。
     */
    @Test
    void placesServicesByFeature() {
        classes().that().resideInAPackage("jp.co.ha.business..")
                .and().haveSimpleNameEndingWith("Service").and().areInterfaces()
                .should().resideInAnyPackage("jp.co.ha.business.*.service",
                        "jp.co.ha.business.db.crud")
                .check(CLASSES);
        classes().that().resideInAPackage("jp.co.ha.business..")
                .and().haveSimpleNameEndingWith("ServiceImpl")
                .should().resideInAnyPackage("jp.co.ha.business.*.service.impl",
                        "jp.co.ha.business.db.crud.impl")
                .check(CLASSES);
        classes().that().resideInAPackage("jp.co.ha.business..")
                .and().areAnnotatedWith(org.springframework.stereotype.Service.class)
                .should().haveSimpleNameEndingWith("ServiceImpl").check(CLASSES);
    }

    /**
     * CRUD が機能用 Service を呼び出す逆依存を禁止する。
     */
    @Test
    void keepsCrudIndependent() {
        noClasses().that().resideInAPackage("jp.co.ha.business.db.crud..")
                .should().dependOnClassesThat().resideInAPackage("jp.co.ha.business.*.service..")
                .check(CLASSES);
    }

    /**
     * 検査対象の読み込みとモジュールの依存方向を確認する。
     */
    @Test
    void checksModuleDependencies() {
        assertTrue(CLASSES.contain(jp.co.ha.business.config.BusinessConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.db.config.DbConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.common.config.CommonConfig.class));
        noClasses().that().resideInAPackage("jp.co.ha.business..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.api..",
                        "jp.co.ha.root..",
                        "jp.co.ha.dashboard..",
                        "jp.co.ha.batch..")
                .check(CLASSES);
        slices().matching("jp.co.ha.(*)..").should().beFreeOfCycles().check(CLASSES);
        slices().matching("jp.co.ha.business.(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
