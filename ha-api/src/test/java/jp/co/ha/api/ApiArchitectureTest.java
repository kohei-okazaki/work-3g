package jp.co.ha.api;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Service;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import jp.co.ha.api.healthinfo.service.BaseAppApiService;
import jp.co.ha.api.healthinfo.service.HealthInfoReferenceApiService;
import jp.co.ha.api.healthinfo.service.HealthInfoRegistApiService;

/**
 * ha-api の本番クラスの配置と依存方向を検証する。
 *
 * @version 1.0.0
 */
public class ApiArchitectureTest {

    /** テスト用の型を除いた検査対象 */
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("jp.co.ha");

    /** 業務機能のパッケージ */
    private static final String FEATURES = "jp.co.ha.api";

    /**
     * Controller が同じアプリの Service を経由し、永続化層を直接利用しないことを検証する。
     */
    @Test
    void keepsWebLayerLocal() {
        classes().that().resideInAPackage("jp.co.ha.api..")
                .and().areMetaAnnotatedWith(org.springframework.stereotype.Controller.class)
                .should().resideInAPackage(FEATURES + ".*.controller")
                .andShould().dependOnClassesThat().resideInAPackage(FEATURES + ".*.service")
                .check(CLASSES);
        noClasses().that().resideInAPackage("jp.co.ha.api..controller..")
                .should().dependOnClassesThat().resideInAPackage("jp.co.ha.business..service..")
                .check(CLASSES);
        noClasses().that().resideInAPackage("jp.co.ha.api..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.business.db.crud..", "jp.co.ha.db.mapper..")
                .check(CLASSES);
    }

    /**
     * 各業務 Controller が同一機能の同名の具象 Service を注入することを確認する。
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
            assertFalse(service.isInterface(), service.getName());
            assertTrue(service.isAnnotatedWith(Service.class), service.getName());
            var services = controller.getFields().stream()
                    .map(field -> field.getRawType())
                    .filter(type -> type.getSimpleName().endsWith("Service"))
                    .toList();
            assertEquals(List.of(service), services, controller.getName());
        }
    }

    /**
     * 機能別の具象 Service の配置と Bean 登録を双方向に検査する。
     */
    @Test
    void placesServicesByFeature() {
        classes().that().resideInAPackage("jp.co.ha.api..")
                .and().haveNameMatching(".*Service(Impl)?")
                .and().doNotHaveFullyQualifiedName(BaseAppApiService.class.getName())
                .should().resideInAnyPackage(FEATURES + ".*.service")
                .andShould().notBeInterfaces()
                .andShould().notHaveModifier(JavaModifier.ABSTRACT)
                .andShould().beAnnotatedWith(Service.class)
                .check(CLASSES);
        classes().that().resideInAPackage("jp.co.ha.api..")
                .and().areAnnotatedWith(Service.class)
                .should().haveSimpleNameEndingWith("Service").check(CLASSES);
    }

    /**
     * 健康情報の登録・照会だけが共通のリクエスト検証・処理契約を実装する。
     */
    @Test
    void sharesHealthRequestContract() {
        var contract = CLASSES.get(BaseAppApiService.class);
        assertTrue(contract.isInterface());
        var implementations = CLASSES.stream()
                .filter(type -> type.isAssignableTo(BaseAppApiService.class) && !type.isInterface())
                .map(type -> type.getName()).sorted().toList();
        assertEquals(List.of(HealthInfoReferenceApiService.class.getName(),
                HealthInfoRegistApiService.class.getName()), implementations);
    }

    /**
     * 検査対象の読み込みとモジュールの依存方向を確認する。
     */
    @Test
    void checksModuleDependencies() {
        assertTrue(CLASSES.contain(jp.co.ha.api.Application.class));
        assertTrue(CLASSES.contain(jp.co.ha.business.config.BusinessConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.db.config.DbConfig.class));
        assertTrue(CLASSES.contain(jp.co.ha.common.config.CommonConfig.class));
        noClasses().that().resideInAPackage("jp.co.ha.api..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.root..",
                        "jp.co.ha.dashboard..",
                        "jp.co.ha.batch..")
                .check(CLASSES);
        slices().matching("jp.co.ha.(*)..").should().beFreeOfCycles().check(CLASSES);
        slices().matching("jp.co.ha.api.(*)..").should().beFreeOfCycles().check(CLASSES);
    }
}
