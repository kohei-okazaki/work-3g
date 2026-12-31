package jp.co.ha.batch.analysis;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.transaction.PlatformTransactionManager;

import jp.co.ha.batch.base.DailyJobParametersValidator;
import jp.co.ha.business.food.service.FoodExportService;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;

/**
 * 日次栄養情報の出力試験と食品取込の結合試験で使うジョブと保存先を作成する。
 *
 * @version 1.0.0
 */
public final class DailyNutritionFixture {

    /** 試験用の生成メソッドのみを提供する。 */
    private DailyNutritionFixture() {
    }

    /**
     * 試験ごとに保存先を差し替えて日次栄養情報の連携ジョブを構成する。
     *
     * @param repository
     *     ジョブ管理情報の保存先
     * @param manager
     *     トランザクション管理
     * @param exportService
     *     現在の食品マスタを取得するサービス
     * @param files
     *     試験用の保存先
     * @param validator
     *     日付と実行識別子の検証
     * @return 日次栄養情報データ分析連携ジョブ
     */
    public static Job job(JobRepository repository, PlatformTransactionManager manager,
            FoodExportService exportService, DailyNutritionFiles files, DailyJobParametersValidator validator) {
        var config = new DailyNutritionConfig();
        var tasklet = new DailyNutritionTasklet(exportService, files);
        var step = config.dailyNutritionStep(repository, manager, tasklet);
        return config.dailyNutritionJob(repository, step, validator);
    }

    /**
     * 共通 S3 部品の代わりにキーごとの内容を保持し、新規作成と修復の条件を検証する。
     *
     * @param objects
     *     試験ごとのオブジェクト
     * @return 分析ファイルの保存先
     * @throws BaseException
     *     モックの設定に失敗した場合
     */
    public static DailyNutritionFiles exportFiles(Map<String, byte[]> objects) throws BaseException {
        var s3 = mock(AwsS3Component.class);
        when(s3.findObjectETag(anyString())).thenAnswer(call -> {
            byte[] stored = objects.get(call.getArgument(0));
            return stored == null ? null : revision(stored);
        });
        when(s3.matchesObject(anyString(), any())).thenAnswer(call ->
                Arrays.equals(objects.get(call.getArgument(0)), call.getArgument(1, byte[].class)));
        doAnswer(call -> {
            String key = call.getArgument(0);
            byte[] stored = objects.get(key);
            assertEquals(stored == null ? null : revision(stored), call.getArgument(3, String.class));
            assertTrue(key.endsWith(".csv.gz"));
            assertEquals("application/gzip", call.getArgument(2, String.class));
            objects.put(key, call.getArgument(1));
            return null;
        }).when(s3).putObjectConditionally(anyString(), any(), anyString(), nullable(String.class));
        return new DailyNutritionFiles(s3);
    }

    /**
     * 模擬 S3 の ETag として保存内容を識別する値を返す。
     *
     * @param content
     *     保存済みのファイル
     * @return 内容に対応する識別子
     * @throws NoSuchAlgorithmException
     *     SHA-256 を使用できない場合
     */
    static String revision(byte[] content) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }
}
