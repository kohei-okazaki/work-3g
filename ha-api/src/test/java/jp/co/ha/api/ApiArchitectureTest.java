package jp.co.ha.api;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestMapping;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import jp.co.ha.api.common.BaseAppApiController;
import jp.co.ha.api.common.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse;
import jp.co.ha.common.util.ThrowableBiConsumer;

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
     * 各APIと例外処理が応答の型を明示し、JSON文字列を直接返さないことを確認する。
     */
    @Test
    void returnsTypedResponseEntities() {
        var handlers = CLASSES.stream()
                .filter(type -> type.getPackageName().startsWith(FEATURES + "."))
                .flatMap(type -> type.getMethods().stream())
                .filter(method -> method.isMetaAnnotatedWith(RequestMapping.class)
                        || method.isAnnotatedWith(ExceptionHandler.class))
                .toList();
        assertFalse(handlers.isEmpty());
        for (var handler : handlers) {
            var type = ResolvableType.forMethodReturnType(handler.reflect());
            assertEquals(ResponseEntity.class, type.resolve(), handler.getFullName());
            assertFalse(type.hasUnresolvableGenerics(), handler.getFullName());
            assertTrue(BaseAppApiResponse.class.isAssignableFrom(type.getGeneric(0).toClass()),
                    handler.getFullName());
        }
    }

    /**
     * 各操作が専用の要求を検証して業務処理に渡し、同じ操作の応答型を公開することを検証する。
     */
    @Test
    void usesOperationSpecificMessages() {
        var operations = CLASSES.stream()
                .filter(type -> type.getPackageName().startsWith(FEATURES + "."))
                .flatMap(type -> type.getMethods().stream())
                .filter(method -> method.isMetaAnnotatedWith(RequestMapping.class))
                .toList();
        assertFalse(operations.isEmpty());
        var responses = new HashSet<Class<?>>();
        for (var operation : operations) {
            var name = operation.getFullName();
            var response = ResolvableType.forMethodReturnType(operation.reflect()).getGeneric(0).toClass();
            assertEquals(BaseAppApiResponse.class.getPackageName(), response.getPackageName(), name);
            assertTrue(response.getSimpleName().endsWith("ApiResponse"), name);
            assertTrue(responses.add(response), name);

            var methodNames = operation.getMethodCallsFromSelf().stream()
                    .map(call -> call.getTarget().getName()).toList();
            assertTrue(methodNames.contains("validate"), name);
            assertTrue(methodNames.contains("checkRequest"), name);
            var calls = operation.getMethodCallsFromSelf().stream()
                    .map(call -> call.getTarget())
                    .filter(target -> target.getName().equals("execute"))
                    .toList();
            assertEquals(1, calls.size(), name);
            var execution = calls.getFirst();
            var owner = operation.getOwner();
            var base = ResolvableType.forClass(owner.reflect()).getSuperType();
            assertEquals(response, base.getGeneric(1).resolve(), name);
            assertEquals(response.getSimpleName().replaceFirst("Response$", "Controller"),
                    owner.getSimpleName(), name);
            assertEquals(owner.getSimpleName().replaceFirst("Controller$", "Service"),
                    execution.getOwner().getSimpleName(), name);
            var parameters = execution.getRawParameterTypes();
            var request = parameters.getFirst();
            assertEquals(request.reflect(), base.getGeneric(0).resolve(), name);
            var checks = operation.getMethodCallsFromSelf().stream()
                    .map(call -> call.getTarget())
                    .filter(target -> target.getName().equals("checkRequest")).toList();
            assertEquals(1, checks.size(), name);
            assertEquals(execution.getOwner(), checks.getFirst().getOwner(), name);
            assertEquals(List.of(request), checks.getFirst().getRawParameterTypes(), name);
            assertEquals(BaseAppApiRequest.class.getPackageName(), request.getPackageName(), name);
            assertTrue(request.isAssignableTo(BaseAppApiRequest.class), name);
            assertEquals(response.getSimpleName().replaceFirst("Response$", "Request"),
                    request.getSimpleName(), name);
            assertEquals(2, parameters.size(), name);
            assertEquals(response, parameters.get(1).reflect(), name);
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

    /** 各業務 Controller が共通基底クラスを直接継承し、1操作だけを公開する。 */
    @Test
    void sharesApiControllerValidation() {
        var controllers = CLASSES.stream()
                .filter(type -> type.getPackageName().startsWith(FEATURES + "."))
                .filter(type -> type.isMetaAnnotatedWith(org.springframework.stereotype.Controller.class))
                .toList();
        assertFalse(controllers.isEmpty());
        for (var controller : controllers) {
            var name = controller.getName();
            assertEquals(BaseAppApiController.class, controller.reflect().getSuperclass(), name);
            assertFalse(controller.isAssignableTo(ThrowableBiConsumer.class), name);
            var base = ResolvableType.forClass(controller.reflect()).getSuperType();
            assertEquals(2, base.getGenerics().length, name);
            assertFalse(base.hasUnresolvableGenerics(), name);
            assertEquals(1, controller.getMethods().stream()
                    .filter(method -> method.isMetaAnnotatedWith(RequestMapping.class)).count(), name);
        }
    }

    /**
     * 全業務APIのServiceが同じ操作のControllerと同じ要求型・応答型で共通契約を実装する。
     */
    @Test
    void sharesAppApiServiceContract() {
        assertTrue(BaseAppApiService.class.isInterface());
        var services = CLASSES.stream()
                .filter(type -> type.getPackageName().startsWith(FEATURES + "."))
                .filter(type -> type.isAnnotatedWith(Service.class))
                .toList();
        assertFalse(services.isEmpty());
        for (var service : services) {
            var name = service.getName();
            assertTrue(service.isAssignableTo(BaseAppApiService.class), name);
            var contract = ResolvableType.forClass(service.reflect()).as(BaseAppApiService.class);
            assertFalse(contract.hasUnresolvableGenerics(), name);
            var controller = CLASSES.get(name.replace(".service.", ".controller.")
                    .replaceFirst("Service$", "Controller"));
            var base = ResolvableType.forClass(controller.reflect()).getSuperType();
            assertEquals(base.getGeneric(0).resolve(), contract.getGeneric(0).resolve(), name);
            assertEquals(base.getGeneric(1).resolve(), contract.getGeneric(1).resolve(), name);
        }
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
