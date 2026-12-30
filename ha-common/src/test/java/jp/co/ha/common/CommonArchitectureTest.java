package jp.co.ha.common;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import jp.co.ha.common.aws.AwsBedrockComponent;
import jp.co.ha.common.io.file.csv.service.CsvDownloadService;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;

/**
 * ha-common の本番クラスの配置と依存方向を検証する。
 *
 * @version 1.0.0
 */
public class CommonArchitectureTest {

    /** テスト用の型を除いた検査対象 */
    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("jp.co.ha.common");

    /**
     * 共通層にはアプリ側が行変換や帳票を実装する汎用ファイル入出力契約を置く。
     */
    @Test
    void keepsFileContractsIndependent() {
        var contracts = CLASSES.stream()
                .filter(type -> type.getSimpleName().endsWith("Service") && type.isInterface())
                .map(type -> type.getName()).sorted().toList();
        assertEquals(List.of(CsvDownloadService.class.getName(), CsvUploadService.class.getName(),
                ExcelDownloadService.class.getName()), contracts);
    }

    /** 推論用 SDK を実通信部品に閉じ、共通の契約やスタブへの流出を防ぐ。 */
    @Test
    void keepsBedrockSdkInsideComponent() {
        assertTrue(CLASSES.contain(AwsBedrockComponent.class));
        noClasses().that().doNotHaveFullyQualifiedName(AwsBedrockComponent.class.getName())
                .should().dependOnClassesThat().resideInAPackage(
                        "software.amazon.awssdk.services.bedrockruntime..")
                .check(CLASSES);
    }

    /**
     * 検査対象の読み込みとモジュールの依存方向を確認する。
     */
    @Test
    void checksModuleDependencies() {
        assertTrue(CLASSES.contain(jp.co.ha.common.config.CommonConfig.class));
        noClasses().that().resideInAPackage("jp.co.ha.common..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jp.co.ha.api..",
                        "jp.co.ha.root..",
                        "jp.co.ha.dashboard..",
                        "jp.co.ha.batch..",
                        "jp.co.ha.business..",
                        "jp.co.ha.db..")
                .check(CLASSES);
    }
}
