package jp.co.ha.batch.nutrition;

import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_IMPORT_JOB_NAME;
import static jp.co.ha.batch.base.BatchConfigConst.NUTRITION_IMPORT_STEP_NAME;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.batch.autoconfigure.JobExecutionEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.PlatformTransactionManager;

import jp.co.ha.batch.base.BatchConfig;
import jp.co.ha.common.aws.AwsAuthComponent;
import jp.co.ha.common.aws.AwsProperties;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * 栄養情報取込ジョブと実行環境に応じた原本・結果の保存先を構成する。
 *
 * @version 1.0.0
 */
@Configuration
public class NutritionImportConfig extends BatchConfig {

    /**
     * 調査済みの本表第2章と訂正情報を登録する。
     *
     * @param sourceUrl
     *     版に保存する出典リンク
     * @return 承認済みの原本定義
     */
    @Bean
    FoodTableRevision march2026Revision(@Value("${ha-batch.nutrition-import.source-url}") String sourceUrl) {
        return new FoodTableRevision("20260327-mxt_kagsei-mext-000029402_02.xlsx", FoodTableLayout.SHA256,
                FoodTableLayout.UPDATED_ON, LocalDate.of(2026, 3, 27), 1, FoodTableLayout.EXPECTED, sourceUrl,
                "正誤表67項目中66項目一致。11316の備考は配布表の「油で調理」を保持");
    }

    /**
     * local では AWS 接続を生成せず、入力と結果のディレクトリを分ける。
     *
     * @param input
     *     入力ディレクトリ
     * @param results
     *     結果ディレクトリ
     * @return ローカル入出力
     */
    @Bean
    @Profile("local & !dev")
    NutritionImportFiles localNutritionFiles(@Value("${ha-batch.nutrition-import.input-dir}") String input,
            @Value("${ha-batch.nutrition-import.result-dir}") String results) {
        return new NutritionImportFiles.Local(Path.of(input).toAbsolutePath().normalize(),
                Path.of(results).toAbsolutePath().normalize());
    }

    /**
     * 指定版の取得と条件付き書き込みに使うクライアントをアプリケーション終了時に閉じる。
     *
     * @param aws
     *     共通のリージョンとタイムアウト
     * @param auth
     *     実行環境に応じた認証情報の取得元
     * @return S3 クライアント
     */
    @Bean
    @Profile("dev & !local")
    S3Client nutritionS3Client(AwsProperties aws, AwsAuthComponent auth) {
        return S3Client.builder().region(aws.region()).credentialsProvider(auth.getProvider())
                .httpClientBuilder(Apache5HttpClient.builder()
                        .connectionTimeout(Duration.ofMillis(aws.s3ConnnectionTimeout()))
                        .socketTimeout(Duration.ofMillis(aws.s3SocketTimeout())))
                .build();
    }

    /**
     * dev 用に配置先を設定から固定する。
     *
     * @param client
     *     取込用 S3 クライアント
     * @param aws
     *     許可バケットの設定
     * @param revisions
     *     承認済みの原本定義
     * @return S3 入出力
     */
    @Bean
    @Profile("dev & !local")
    NutritionImportFiles s3NutritionFiles(S3Client client, AwsProperties aws, List<FoodTableRevision> revisions) {
        return new NutritionImportFiles.S3(client, aws.backet(),
                revisions.stream().map(FoodTableRevision::fileName).collect(Collectors.toUnmodifiableSet()));
    }

    /**
     * 再試行では必ず新しい起動識別子と取込 ID を使う。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param step
     *     原本取得から結果受渡しまでのステップ
     * @param files
     *     起動元の検査に使う環境別設定
     * @return 栄養情報取込ジョブ
     */
    @Bean(NUTRITION_IMPORT_JOB_NAME)
    Job nutritionImportBatchJob(JobRepository repository, @Qualifier(NUTRITION_IMPORT_STEP_NAME) Step step,
            NutritionImportFiles files) {
        return new JobBuilder(NUTRITION_IMPORT_JOB_NAME, repository)
                .validator(new NutritionImportValidator(files)).preventRestart().start(step).build();
    }

    /**
     * 解析は原本全体で行い、業務データは取込サービスの独立した取引で確定する。
     *
     * @param repository
     *     ステップ管理情報の保存先
     * @param manager
     *     ステップのトランザクション管理
     * @param tasklet
     *     取込処理
     * @return 取込ステップ
     */
    @Bean(NUTRITION_IMPORT_STEP_NAME)
    Step nutritionImportStep(JobRepository repository, PlatformTransactionManager manager,
            NutritionImportTasklet tasklet) {
        return new StepBuilder(NUTRITION_IMPORT_STEP_NAME, repository).tasklet(tasklet, manager).build();
    }

    /**
     * 起動ランナーが返す取込ジョブの異常をプロセス終了値に反映する。
     *
     * @param event
     *     起動ランナーが受け取った最終実行結果
     * @throws IllegalStateException
     *     取込ジョブが正常終了しなかった場合
     */
    @EventListener
    void verifyImportExit(JobExecutionEvent event) {
        var execution = event.getJobExecution();
        if (NUTRITION_IMPORT_JOB_NAME.equals(execution.getJobInstance().getJobName())
                && execution.getStatus() != BatchStatus.COMPLETED) {
            throw new IllegalStateException("栄養情報取込が異常終了しました。jobExecutionId=" + execution.getId());
        }
    }

    /**
     * 取込を指定したプロセスだけ管理表の同時作成時のロック競合を避ける。公開の排他は業務側で行う。
     *
     * @version 1.0.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "spring.batch.job.name", havingValue = NUTRITION_IMPORT_JOB_NAME)
    @PropertySource("classpath:nutrition-import.properties")
    public static class ImportRepositoryConfig {
    }
}
