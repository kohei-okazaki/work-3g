package jp.co.ha.dashboard;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * ha-dashboard の本番クラスの配置と依存方向を検証する。
 *
 * @version 1.0.0
 */
public class DashboardArchitectureTest {

    /** テスト用の型を除いた検査対象 */
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("jp.co.ha");

    /** 業務機能のパッケージ */
    private static final String FEATURES = "jp.co.ha.dashboard";

    /**
     * Controller が同じアプリの Service を経由し、永続化層を直接利用しないことを検証する。
     */
    @Test
    void keepsWebLayerLocal() {
        classes().that().resideInAPackage("jp.co.ha.dashboard..")
                .and().areMetaAnnotatedWith(org.springframework.stereotype.Controller.class)
                .should().resideInAPackage(FEATURES + ".*.controller")
                .andShould().dependOnClassesThat().resideInAPackage(FEATURES + ".*.service")
                .check(CLASSES);
        noClasses().that().resideInAPackage("jp.co.ha.dashboard..controller..")
                .should().dependOnClassesThat().resideInAPackage("jp.co.ha.business..service..")
                .check(CLASSES);
        noClasses().that().resideInAPackage("jp.co.ha.dashboard..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.business.db.crud..", "jp.co.ha.db.mapper..")
                .check(CLASSES);
    }

    /**
     * 各業務 Controller が同一機能の同名 Service を注入し、対応する実装を持つことを確認する。
     */
    @Test
    void eachControllerHasItsOwnService() {
        var controllers = CLASSES.stream()
                .filter(type -> type.getPackageName().startsWith(FEATURES + "."))
                .filter(type -> type.isMetaAnnotatedWith(org.springframework.stereotype.Controller.class))
                .toList();
        assertFalse(controllers.isEmpty());
        for (var controller : controllers) {
            String servicePackage = controller.getPackageName().replaceFirst("[.]controller$", ".service");
            String serviceName = controller.getSimpleName().replaceFirst("Controller$", "Service");
            var service = CLASSES.get(servicePackage + "." + serviceName);
            assertTrue(service.isInterface(), service.getName());
            var services = controller.getFields().stream()
                    .map(field -> field.getRawType())
                    .filter(type -> type.getSimpleName().endsWith("Service"))
                    .toList();
            assertEquals(List.of(service), services, controller.getName());
            var implementation = CLASSES.get(servicePackage + ".impl." + serviceName + "Impl");
            assertTrue(implementation.isAssignableTo(service.getName()), implementation.getName());
            assertTrue(implementation.isAnnotatedWith(org.springframework.stereotype.Service.class),
                    implementation.getName());
        }
    }

    /**
     * Service の契約と実装を機能別に配置する。
     */
    @Test
    void placesServicesByFeature() {
        classes().that().resideInAPackage("jp.co.ha.dashboard..")
                .and().haveSimpleNameEndingWith("Service").and().areInterfaces()
                .should().resideInAnyPackage(FEATURES + ".*.service")
                .check(CLASSES);
        classes().that().resideInAPackage("jp.co.ha.dashboard..")
                .and().haveSimpleNameEndingWith("ServiceImpl")
                .should().resideInAnyPackage(FEATURES + ".*.service.impl")
                .check(CLASSES);
        classes().that().resideInAPackage("jp.co.ha.dashboard..")
                .and().areAnnotatedWith(org.springframework.stereotype.Service.class)
                .should().haveSimpleNameEndingWith("ServiceImpl").check(CLASSES);
    }

    /**
     * 検査対象の読み込みとモジュールの依存方向を確認する。
     */
    @Test
    void checksModuleDependencies() {
        assertTrue(CLASSES.contain(jp.co.ha.dashboard.Application.class));
        assertTrue(CLASSES.contain(jp.co.ha.business.config.BusinessConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.db.config.DbConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.common.config.CommonConfig.class));
        noClasses().that().resideInAPackage("jp.co.ha.dashboard..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.api..",
                        "jp.co.ha.root..",
                        "jp.co.ha.batch..")
                .check(CLASSES);
        slices().matching("jp.co.ha.(*)..").should().beFreeOfCycles().check(CLASSES);
        slices().matching("jp.co.ha.dashboard.(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
