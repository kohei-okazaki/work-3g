package jp.co.ha.batch.healthInfoMigrate;

import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報を連携APIの要求形式に変換する。
 *
 * @version 1.0.0
 */
@Component
@StepScope
public class HealthInfoMigrateProcessor
        implements ItemProcessor<HealthInfo, HealthInfoMigrateApiRequest> {

    /** 健康情報設定ファイル */
    private final HealthInfoProperties healthInfoProperties;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoProperties
     *     健康情報設定ファイル
     */
    public HealthInfoMigrateProcessor(HealthInfoProperties healthInfoProperties) {
        this.healthInfoProperties = healthInfoProperties;
    }

    @Override
    public HealthInfoMigrateApiRequest process(HealthInfo item) throws Exception {

        HealthInfoMigrateApiRequest req = new HealthInfoMigrateApiRequest();
        req.setSeqUserId(item.getSeqUserId());
        req.setMigrateFlg(healthInfoProperties.trackApiDbMigrateFlg());

        HealthInfoMigrateApiRequest.HealthInfo bean = new HealthInfoMigrateApiRequest.HealthInfo();
        bean.setSeqHealthInfoId(item.getSeqHealthInfoId());
        bean.setHeight(item.getHeight());
        bean.setWeight(item.getWeight());
        bean.setBodyFatPercentage(item.getBodyFatPercentage());
        bean.setMuscleMass(item.getMuscleMass());
        bean.setWaistCircumference(item.getWaistCircumference());
        bean.setBmi(item.getBmi());
        bean.setStandardWeight(item.getStandardWeight());
        bean.setCreatedAt(item.getHealthInfoRegDate());
        req.setHealthInfoList(List.of(bean));

        return req;
    }

}
