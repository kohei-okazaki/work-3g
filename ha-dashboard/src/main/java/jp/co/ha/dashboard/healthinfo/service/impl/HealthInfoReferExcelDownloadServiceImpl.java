package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_STRICT;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.View;

import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.io.file.excel.builder.HealthInfoExcelBuilder;
import jp.co.ha.business.io.file.excel.model.HealthInfoExcelModel;
import jp.co.ha.business.io.file.excel.model.ReferenceExcelComponent;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.excel.ExcelConfig;
import jp.co.ha.common.io.file.excel.service.ExcelDownloadService;
import jp.co.ha.common.util.DateTimeUtil;

/**
 * 健康情報照会画面Excelダウンロードサービス実装クラス
 *
 * @version 1.0.0
 */
@Service("referenceDownloadExcel")
public class HealthInfoReferExcelDownloadServiceImpl
        implements ExcelDownloadService<ReferenceExcelComponent> {

    @Override
    public View download(ReferenceExcelComponent component, ExcelConfig config)
            throws BaseException {
        return new HealthInfoExcelBuilder(config, toModelList(component.getResultList()));
    }

    /**
     * 健康情報照会リストをモデルリストに変換する
     *
     * @param resultList
     *     健康情報照会リスト
     * @return 照会結果と同じ順序のExcel出力用モデル一覧
     */
    private List<HealthInfoExcelModel> toModelList(
            List<HealthInfoReferenceDto> resultList) {

        return resultList.stream().map(e -> {
            HealthInfoExcelModel model = new HealthInfoExcelModel();
            model.setHeight(e.getHeight().toString());
            model.setWeight(e.getWeight().toString());
            model.setBmi(e.getBmi().toString());
            model.setStandardWeight(e.getStandardWeight().toString());
            model.setHealthInfoRegDate(DateTimeUtil
                    .toLocalDateTime(e.getHealthInfoRegDate(), YYYYMMDDHHMMSS_STRICT));
            return model;
        }).collect(Collectors.toList());
    }

}
