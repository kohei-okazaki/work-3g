package jp.co.ha.batch.nutrition;

import java.io.IOException;

import jp.co.ha.common.exception.BaseException;

/**
 * 確定した取込結果を環境別の保存先に一度だけ書き込む。
 *
 * @version 1.0.0
 */
@FunctionalInterface
public interface NutritionImportFiles {

    /**
     * 実行 ID 固有の結果を作成する。
     *
     * @param requestId
     *     ジョブの起動識別子
     * @param json
     *     確定済みの取込結果
     * @throws IOException
     *     ローカルに保存できない場合
     * @throws BaseException
     *     S3 に保存できない場合
     */
    void write(String requestId, byte[] json) throws IOException, BaseException;
}
