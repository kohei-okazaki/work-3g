package jp.co.ha.batch;

import static jp.co.ha.batch.base.BatchConfigConst.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.Job;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import jp.co.ha.common.aws.AwsAuthComponent;
import jp.co.ha.common.aws.BedrockClient;
import jp.co.ha.common.aws.impl.StubBedrockClient;

/**
 * バッチの起動構成でジョブとその依存Beanの組み立てを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, webEnvironment = WebEnvironment.NONE, properties = {
        "spring.main.allow-circular-references=false",
        "aws.bedrock.enabled=true",
        "aws.bedrock.stubflag=true",
        "spring.datasource.url=jdbc:h2:mem:batch_startup",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.batch.job.enabled=false"
})
@ActiveProfiles("local")
public class ApplicationStartupTest {

    /** 使わない S3 接続のために認証処理が始まらないことを確認する。 */
    @MockitoBean
    private AwsAuthComponent awsAuthComponent;

    /**
     * Batch の起動時に認証を取得せずに推論クライアントを利用できる。
     *
     * @param client
     *     バッチ用の推論クライアント
     */
    @Test
    void selectsBedrockStub(@Autowired BedrockClient client) {
        assertInstanceOf(StubBedrockClient.class, client);
        verifyNoInteractions(awsAuthComponent);
    }

    /**
     * AWS の認証を開始せずにヘルスチェックジョブを生成できることを確認する。
     *
     * @param job
     *     Springが組み立てたヘルスチェックジョブ
     */
    @Test
    void startsWithHealthCheckJob(
            @Autowired @Qualifier(HEALTH_CHECK_BACTH_JOB_NAME) Job job) {
        assertEquals(HEALTH_CHECK_BACTH_JOB_NAME, job.getName());
        verifyNoInteractions(awsAuthComponent);
    }
}
