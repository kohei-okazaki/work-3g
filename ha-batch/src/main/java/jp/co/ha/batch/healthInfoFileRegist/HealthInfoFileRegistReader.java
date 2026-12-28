package jp.co.ha.batch.healthInfoFileRegist;

import static jp.co.ha.common.exception.CommonErrorCode.RUNTIME_ERROR;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.support.AbstractItemCountingItemStreamItemReader;
import org.springframework.stereotype.Component;

import jp.co.ha.batch.base.BatchProperties;
import jp.co.ha.batch.healthInfoFileRegist.HealthInfoFileRegistDto.HealthInfoRequestData;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.FileUtil;

/**
 * JSONファイルからユーザと健康情報を読み込み、明細ごとに登録要求を組み立てる。
 *
 * @version 1.0.0
 */
@Component
@StepScope
public class HealthInfoFileRegistReader
        extends AbstractItemCountingItemStreamItemReader<HealthInfoRegistApiRequest> {

    /** 健康情報ファイルの読み込み状況を記録するロガー */
    private static final Logger logger = LoggerFactory
            .getLogger(HealthInfoFileRegistReader.class);
    /** 健康情報の入力ファイルをDTOへ変換するJSONリーダー */
    private final JsonReader jsonReader;

    /** 入力ファイルの配置先を取得するバッチ設定 */
    private final BatchProperties prop;
    /** 登録要求ごとにトランザクションIDを採番するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 直近の入力ファイルから作成した未処理の登録要求 */
    private Deque<HealthInfoRegistApiRequest> buffer = new ArrayDeque<>();
    /** 入力ディレクトリから列挙した読み込み対象ファイル */
    private List<File> fileList;
    /** 次に読み込む入力ファイルの位置 */
    private int fileIndex = 0;

    /**
     * 入力先の設定と要求ごとのトランザクションIDの採番処理を受け取る。
     *
     * @param prop
     *     入力ファイルの配置先を取得するバッチ設定
     * @param apiLogComponent
     *     登録要求ごとにトランザクションIDを採番するコンポーネント
     * @param jsonReader
     *     健康情報の入力ファイルをDTOへ変換するJSONリーダー
     */
    HealthInfoFileRegistReader(BatchProperties prop, ApiLogComponent apiLogComponent,
            JsonReader jsonReader) {
        setName(this.getClass().getName());

        this.prop = prop;
        this.apiLogComponent = apiLogComponent;
        this.jsonReader = jsonReader;
    }

    @Override
    public void doOpen() throws Exception {

        logger.debug("called doOpen");

        String path = prop.getHealthInfoFileRegist().getFilePath();
        if (!FileUtil.isExists(path)) {
            throw new BusinessException(RUNTIME_ERROR, "ディレクトリが存在しません: " + path);
        }
        this.fileList = FileUtil.getFileList(path);
        this.fileIndex = 0;
        this.buffer.clear();
    }

    @Override
    public HealthInfoRegistApiRequest doRead() throws Exception {

        logger.debug("called doRead");

        if (!buffer.isEmpty()) {
            // 直近で積んだデータが存在する場合、そのデータを返却
            return buffer.pollFirst();
        } else if (fileIndex >= fileList.size()) {
            // 次ファイルがない場合
            return null;
        }

        // 1ファイルのJSON
        HealthInfoFileRegistDto dto = jsonReader.read(fileList.get(fileIndex++),
                HealthInfoFileRegistDto.class);

        // health_info_request_data_list を 1件=1APIリクエストに
        List<HealthInfoRegistApiRequest> list = new ArrayList<>();

        for (HealthInfoRequestData healthInfoJson : dto.getHealthInfoRequestDataList()) {
            HealthInfoRegistApiRequest request = toRequest(dto, healthInfoJson);
            list.add(request);
        }

        buffer.addAll(list);
        return buffer.isEmpty() ? doRead() : buffer.pollFirst();
    }

    @Override
    public void doClose() throws Exception {
        // 操作なし
        logger.debug("called doClose");
    }

    /**
     * 健康情報登録APIのリクエスト形式に変換する
     *
     * @param dto
     *     同一ユーザの複数明細を含む入力ファイルのデータ
     * @param healthInfoJson
     *     1件の登録要求に変換する身長・体重の明細
     * @return ユーザIDとトランザクションIDを設定した健康情報の登録要求
     */
    private HealthInfoRegistApiRequest toRequest(HealthInfoFileRegistDto dto,
            HealthInfoRequestData healthInfoJson) {

        HealthInfoRegistApiRequest request = new HealthInfoRegistApiRequest();

        // ユーザID
        request.setSeqUserId(dto.getSeqUserId());
        // 身長
        request.setHeight(healthInfoJson.getHeight());
        // 体重
        request.setWeight(healthInfoJson.getWeight());
        request.setBodyFatPercentage(healthInfoJson.getBodyFatPercentage());
        request.setMuscleMass(healthInfoJson.getMuscleMass());
        request.setWaistCircumference(healthInfoJson.getWaistCircumference());
        // トランザクションID
        request.setTransactionId(apiLogComponent.transactionId());

        return request;
    }

}
