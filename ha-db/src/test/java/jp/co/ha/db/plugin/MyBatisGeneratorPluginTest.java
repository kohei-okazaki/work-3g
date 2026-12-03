package jp.co.ha.db.plugin;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mybatis.generator.api.IntrospectedTable;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.api.dom.xml.TextElement;
import org.mybatis.generator.api.dom.xml.XmlElement;

import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.log.annotation.Ignore;
import jp.co.ha.db.entity.BaseExample;

/**
 * MyBatis Generatorの拡張が生成JavaとSQLへ反映する契約を検証する。
 *
 * @version 1.0.0
 */
public class MyBatisGeneratorPluginTest {

    /**
     * Entity識別とログ対象外のserialVersionUIDを付与し、再適用時に重複しないことを確認する。
     */
    @Test
    void annotatesGeneratedEntityAndAddsOneIgnoredSerialVersion() {
        var type = new TopLevelClass("example.SampleEntity");
        var table = mock(IntrospectedTable.class);
        assertTrue(new EntityAnnotationPlugin().modelBaseRecordClassGenerated(type, table));
        var serialization = new AnnotatedSerializablePlugin();
        assertTrue(serialization.modelBaseRecordClassGenerated(type, table));
        assertTrue(serialization.modelBaseRecordClassGenerated(type, table));

        assertTrue(type.getAnnotations().contains("@Entity"));
        assertTrue(type.getImportedTypes().contains(new FullyQualifiedJavaType(Entity.class.getName())));
        assertTrue(type.getImportedTypes().contains(new FullyQualifiedJavaType(Ignore.class.getName())));
        assertEquals(1, type.getFields().size());
        var field = type.getFields().getFirst();
        assertEquals("serialVersionUID", field.getName());
        assertEquals("1L", field.getInitializationString().orElseThrow());
        assertTrue(field.getAnnotations().contains("@Ignore"));
        assertTrue(field.isStatic());
        assertTrue(field.isFinal());
    }

    /**
     * 生成Exampleが共通の検索オプションを継承することを確認する。
     */
    @Test
    void givesGeneratedExampleTheSharedBaseType() {
        var type = new TopLevelClass("example.SampleExample");
        assertTrue(new ExtendBaseExamplePlugin()
                .modelExampleClassGenerated(type, mock(IntrospectedTable.class)));
        var baseType = new FullyQualifiedJavaType(BaseExample.class.getName());
        assertEquals(baseType, type.getSuperClass().orElseThrow());
        assertTrue(type.getImportedTypes().contains(baseType));
    }

    /**
     * 生成した検索SQLでテーブル名だけが大文字化されることを確認する。
     */
    @Test
    void uppercasesTheGeneratedSqlTableName() {
        var table = mock(IntrospectedTable.class);
        when(table.getFullyQualifiedTableNameAtRuntime()).thenReturn("health_info");
        XmlElement statement = new XmlElement("select");
        statement.addElement(new TextElement("select * from health_info where id = #{id}"));

        assertTrue(new UpperCaseTableNamePlugin()
                .sqlMapSelectByPrimaryKeyElementGenerated(statement, table));
        var sql = assertInstanceOf(TextElement.class, statement.getElements().getFirst());
        assertEquals("select * from HEALTH_INFO where id = #{id}", sql.content());
    }
}
