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

/**
 * バッチの起動構成でジョブとその依存Beanの組み立てを検証する。
 *
 * @version 1.0.0
 */
@SpringBootTest(classes = Application.class, webEnvironment = WebEnvironment.NONE, properties = {
        "spring.main.allow-circular-references=false",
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
