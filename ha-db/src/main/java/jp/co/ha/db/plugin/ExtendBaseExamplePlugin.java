package jp.co.ha.db.plugin;

import java.util.List;

import org.mybatis.generator.api.FullyQualifiedTable;
import org.mybatis.generator.api.IntrospectedTable;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;
import org.mybatis.generator.api.dom.java.TopLevelClass;

import jp.co.ha.db.entity.BaseExample;

/**
 * MyBatisが生成する検索条件クラスに共通の基底クラスを設定するプラグイン。
 *
 * @version 1.0.0
 */
public class ExtendBaseExamplePlugin extends PluginAdapter {

    /** 生成する検索条件クラスの親となる基底クラスの型情報。 */
    private FullyQualifiedJavaType bean;

    /**
     * 生成する検索条件クラスの親として使用する型情報を用意する。
     */
    public ExtendBaseExamplePlugin() {
        this.bean = new FullyQualifiedJavaType("jp.co.ha.db.entity.BaseExample");
    }

    @Override
    public boolean validate(List<String> warnings) {
        return true;
    }

    @Override
    public boolean modelExampleClassGenerated(TopLevelClass topLevelClass,
            IntrospectedTable introspectedTable) {
        extendsBaseExample(topLevelClass, introspectedTable.getFullyQualifiedTable());
        return true;
    }

    /**
     * {@linkplain BaseExample}を継承させる
     *
     * @param topLevelClass
     *     共通の基底クラスを継承させる生成中の検索条件クラス
     * @param table
     *     生成対象のテーブル情報。基底クラスの設定は全テーブルで共通
     */
    private void extendsBaseExample(TopLevelClass topLevelClass,
            FullyQualifiedTable table) {
        topLevelClass.addImportedType(bean);
        topLevelClass.setSuperClass(bean);
    }

}
