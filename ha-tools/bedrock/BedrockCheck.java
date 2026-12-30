import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

import jp.co.ha.common.aws.AwsAuthComponent;
import jp.co.ha.common.aws.AwsProperties;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.BedrockProperties;
import jp.co.ha.common.aws.BedrockRequest;
import jp.co.ha.common.aws.impl.StubBedrockClient;
import jp.co.ha.common.config.BedrockConfig;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.system.SystemProperties;

/**
 * ローカルの共通設定だけを読み、アプリや DB を起動せずに Bedrock の接続モードを確認する。
 *
 * @version 1.0.0
 */
@EnableConfigurationProperties({ AwsProperties.class, SystemProperties.class })
@Import({ BedrockConfig.class, AwsAuthComponent.class })
public class BedrockCheck {

    /**
     * 実通信は明示的な試験引数がある場合だけ、固定の疎通確認文で行う。
     *
     * @param args
     *     省略時はモード確認、--invoke 指定時は疎通試験
     */
    public static void main(String[] args) {
        if (args.length > 1 || args.length == 1 && !"--invoke".equals(args[0])) {
            throw new IllegalArgumentException("BedrockCheck.java [--invoke]");
        }
        var app = new SpringApplication(BedrockCheck.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setLogStartupInfo(false);
        try (var context = app.run("--spring.config.location=classpath:/common.yml",
                "--spring.profiles.active=local", "--spring.main.banner-mode=off")) {
            var client = context.getBeanProvider(BedrockClient.class).getIfAvailable();
            if (client == null) {
                System.out.println("STOPPED");
                if (args.length != 0) {
                    throw new IllegalStateException("生成停止中のため送信できません。");
                }
                return;
            }
            boolean stub = client instanceof StubBedrockClient;
            if (!stub && args.length == 0) {
                System.out.println("REAL (送信なし)");
                return;
            }
            var request = stub ? new BedrockRequest("stub", "sample", "sample", 1000, null)
                    : context.getBean(BedrockProperties.class).request("Reply with OK only.", "Connection test");
            var result = client.converse(request);
            if (!"end_turn".equals(result.stopReason()) || result.text().isBlank()) {
                throw new IllegalStateException("通常完了の回答を取得できませんでした。");
            }
            System.out.println(result.stub() ? "STUB" : "REAL (疎通成功)");
        } catch (SystemException e) {
            throw new IllegalStateException(e.getErrorCode().getOuterErrorCode());
        }
    }
}
