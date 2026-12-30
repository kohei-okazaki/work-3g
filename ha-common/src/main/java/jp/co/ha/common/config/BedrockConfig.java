package jp.co.ha.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import jp.co.ha.common.aws.AwsBedrockComponent;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.impl.StubBedrockClient;

/**
 * Dashboard と Batch が明示的に取り込む新規生成の設定。停止時は履歴照会に依存を増やさない。
 *
 * @version 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "aws.bedrock", name = "enabled", havingValue = "true")
@Import(AwsBedrockComponent.class)
public class BedrockConfig {

    /**
     * スタブには AWS の設定や認証処理を渡さない。
     *
     * @return 固定の回答を返す推論クライアント
     */
    @Bean
    @ConditionalOnProperty(prefix = "aws.bedrock", name = "stubflag", havingValue = "true")
    BedrockClient stubBedrockClient() {
        return new StubBedrockClient();
    }
}
