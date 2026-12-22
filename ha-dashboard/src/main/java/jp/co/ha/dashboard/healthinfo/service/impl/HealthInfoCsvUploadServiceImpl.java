package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_UPLOAD_ERROR;

import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;

/**
 * 健康情報ファイルアップロードサービス実装クラス
 *
 * @version 1.0.0
 */
@Service("healthInfoUploadCsv")
public class HealthInfoCsvUploadServiceImpl
        implements CsvUploadService<HealthInfoCsvUploadModel> {

    @Override
    public HealthInfoCsvUploadModel toModel(CSVRecord record) throws BaseException {
        // 旧仕様で末尾の空項目は列不足として扱う。
        if ((record.size() != 3 && record.size() != 6) || record.get(2).isEmpty()) {
            throw new SystemException(FILE_UPLOAD_ERROR, "CSV1行あたりのレコードが一致しません。");
        }
        var model = new HealthInfoCsvUploadModel();
        model.setSeqUserId(record.get(0));
        model.setHeight(record.get(1));
        model.setWeight(record.get(2));
        if (record.size() == 6) {
            model.setBodyFatPercentage(record.get(3));
            model.setMuscleMass(record.get(4));
            model.setWaistCircumference(record.get(5));
        }
        return model;
    }
}
