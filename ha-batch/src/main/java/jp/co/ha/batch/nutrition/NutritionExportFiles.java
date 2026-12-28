package jp.co.ha.batch.nutrition;

import java.io.IOException;

import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.exception.BaseException;

/**
 * 取込と同じ設定の S3 バケットで分析ファイルの照合と条件付き書込を行う。
 *
 * @version 1.0.0
 */
@Component
public final class NutritionExportFiles {

    /** 共通の S3 操作 */
    private final AwsS3Component s3;

    /**
     * @param s3
     *     取込と共通の S3 操作
     */
    NutritionExportFiles(AwsS3Component s3) {
        this.s3 = s3;
    }

    /**
     * 保存先の現行オブジェクトを識別する。権限エラーは欠落として扱わない。
     *
     * @param key
     *     出力キー
     * @return 更新用の識別子。未作成なら null
     * @throws IOException
     *     照会できない場合
     */
    public String revision(String key) throws IOException {
        try {
            return s3.findObjectETag(key);
        } catch (BaseException e) {
            throw new IOException("分析ファイルの存在確認に失敗しました", e);
        }
    }

    /**
     * 保存済みのバイト列を末尾まで照合する。
     *
     * @param key
     *     出力キー
     * @param expected
     *     今回の生成結果
     * @return 完全一致なら true
     * @throws IOException
     *     読み出せない場合
     */
    public boolean matches(String key, byte[] expected) throws IOException {
        try {
            return s3.matchesObject(key, expected);
        } catch (BaseException e) {
            throw new IOException("分析ファイルの照合に失敗しました", e);
        }
    }

    /**
     * 未作成のファイルを作成するか、照合時の ETag が一致するファイルを上書きする。
     *
     * @param key
     *     出力キー
     * @param content
     *     保存するバイト列
     * @param revision
     *     照合時の識別子。新規作成時は null
     * @throws IOException
     *     保存に失敗した場合
     */
    public void write(String key, byte[] content, String revision) throws IOException {
        try {
            s3.putObjectConditionally(key, content, "application/gzip", revision);
        } catch (BaseException e) {
            throw new IOException("分析ファイルの保存に失敗しました", e);
        }
    }
}
