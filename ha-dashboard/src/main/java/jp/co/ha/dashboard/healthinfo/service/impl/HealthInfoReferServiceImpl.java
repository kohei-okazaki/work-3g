package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP_STRICT;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_STRICT;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.healthinfo.service.HealthHistoryService;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvDownloadOptions;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvDownloadModel;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoReferService;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 健康情報照会画面サービスインターフェース実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoReferServiceImpl implements HealthInfoReferService {

    /** ログイン中の利用者の健康情報を、健康情報 ID または登録日で検索するサービス */
    private final HealthHistoryService history;
    /** 照会結果の CSV を一時保存する親ディレクトリを供給する設定 */
    private final HealthInfoProperties prop;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param history
     *     ログイン中の利用者の健康情報を、健康情報 ID または登録日で検索するサービス
     * @param prop
     *     照会結果の CSV を一時保存する親ディレクトリを供給する設定
     */
    HealthInfoReferServiceImpl(HealthHistoryService history,
            HealthInfoProperties prop) {
        this.history = history;
        this.prop = prop;
    }

    @Override
    public List<HealthInfoReferenceDto> getHealthInfoResponseList(
            HealthInfoReferenceDto dto, Long seqUserId, Pageable pageable)
            throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("HEALTH_INFO_REG_DATE", DESC)
                .pageable(pageable)
                .build();
        return history.find(dto, seqUserId, selectOption).stream().map(e -> {

            HealthInfoReferenceDto result = new HealthInfoReferenceDto();
            // リクエストDTOを設定(検索条件部の設定)
            BeanUtil.copy(dto, result);

            // 健康情報Entityを設定
            BeanUtil.copy(e, result, (src, dest) -> {
                HealthInfo srcEntity = (HealthInfo) src;
                HealthInfoReferenceDto destDto = (HealthInfoReferenceDto) dest;

                destDto.setHealthInfoRegDate(DateTimeUtil
                        .toString(srcEntity.getHealthInfoRegDate(), YYYYMMDDHHMMSS));
            });

            return result;
        }).collect(Collectors.toList());
    }

    @Override
    public long getCount(HealthInfoReferenceDto dto, Long seqUserId)
            throws BaseException {
        return history.count(dto, seqUserId);
    }

    @Override
    public CsvDownloadOptions getCsvDownloadOptions(HealthInfoFileSetting entity) throws BaseException {

        // ファイル名
        String fileName = DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                YYYYMMDDHHMMSS_NOSEP_STRICT) + FileExtension.CSV;
        Path file = Path.of(prop.referenceFilePath(), entity.getSeqUserId().toString(), fileName);
        return new CsvDownloadOptions(file, entity.getHeaderFlag(), entity.getFooterFlag(),
                entity.getMaskFlag(), entity.getEnclosureCharFlag());
    }

    @Override
    public List<HealthInfoCsvDownloadModel> toModelList(Long seqUserId,
            List<HealthInfoReferenceDto> resultList) {
        return resultList.stream().map(e -> {
            HealthInfoCsvDownloadModel model = new HealthInfoCsvDownloadModel();
            model.setSeqUserId(seqUserId);
            model.setHeight(e.getHeight());
            model.setWeight(e.getWeight());
            model.setBmi(e.getBmi());
            model.setStandardWeight(e.getStandardWeight());
            model.setHealthInfoRegDate(DateTimeUtil.toLocalDateTime(
                    e.getHealthInfoRegDate(), YYYYMMDDHHMMSS_STRICT));

            return model;
        }).collect(Collectors.toList());
    }
}
