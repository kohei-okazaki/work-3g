package jp.co.ha.business.healthInfo.service.impl;

import static jp.co.ha.common.exception.CommonErrorCode.FILE_UPLOAD_ERROR;

import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;

import jp.co.ha.business.io.file.csv.model.HealthInfoCsvUploadModel;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.file.csv.service.CsvUploadService;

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
        if (record.size() != 3 || record.get(2).isEmpty()) {
            throw new SystemException(FILE_UPLOAD_ERROR, "CSV1行あたりのレコードが一致しません。");
        }
        var model = new HealthInfoCsvUploadModel();
        model.setSeqUserId(record.get(0));
        model.setHeight(record.get(1));
        model.setWeight(record.get(2));
        return model;
    }
}
