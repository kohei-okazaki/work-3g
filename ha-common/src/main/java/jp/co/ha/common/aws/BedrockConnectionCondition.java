package jp.co.ha.common.aws;

import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import software.amazon.awssdk.regions.Region;

/**
 * 実通信用の設定 Bean を登録する前に、CI からの送信と設定不備によるアプリ全体の起動失敗を防ぐ。
 *
 * @version 1.0.0
 */
public class BedrockConnectionCondition implements Condition {

    /** 設定値や例外に含まれる入力を出力せず、停止理由だけを記録する。 */
    private static final Logger logger = LoggerFactory
            .getLogger(BedrockConnectionCondition.class);

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        var env = context.getEnvironment();
        String ci = env.getProperty("CI");
        if (StringUtils.hasText(env.getProperty("CODEBUILD_BUILD_ID"))
                || StringUtils.hasText(ci) && !"false".equalsIgnoreCase(ci)) {
            return false;
        }
        try {
            var settings = Binder.get(env).bind("aws.bedrock", BedrockProperties.class)
                    .orElse(null);
            if (Region.AP_NORTHEAST_1.equals(Region.of(env.getProperty("aws.region")))
                    && settings != null && settings.isValid()) {
                return true;
            }
            logger.warn("Bedrock の推論先または通信設定が不正なため新規生成を停止します。");
        } catch (BindException e) {
            logger.warn("Bedrock の通信設定を変換できないため新規生成を停止します。");
        }
        return false;
    }
}
