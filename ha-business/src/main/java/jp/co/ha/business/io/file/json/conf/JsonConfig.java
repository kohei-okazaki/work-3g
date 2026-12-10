package jp.co.ha.business.io.file.json.conf;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultTypeSerializer;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleModule;

/**
 * Spring Bootが自動構成するJSON変換器に、健康管理APIの結果コードの変換を追加する。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class JsonConfig {

    /**
     * 結果型を健康管理APIの公開済みコードで出力するシリアライザを登録する。
     *
     * @return APIの結果コード用シリアライザを登録したJacksonモジュール
     */
    @Bean
    JacksonModule resultTypeJacksonModule() {
        SimpleModule module = new SimpleModule();
        module.addSerializer(ResultType.class, new ResultTypeSerializer());
        return module;
    }
}
