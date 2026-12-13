package jp.co.ha.business.io.file.csv.writer;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS;

import java.io.PrintWriter;
import java.util.StringJoiner;

import jp.co.ha.business.io.file.csv.model.HealthInfoCsvDownloadModel;
import jp.co.ha.common.io.file.csv.CsvConfig;
import jp.co.ha.common.io.file.csv.writer.CsvWriter;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.log.MaskExecutor;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.StringUtil;

/**
 * 健康情報CSVWriterクラス
 *
 * @version 1.0.0
 */
public class HealthInfoCsvWriter extends CsvWriter<HealthInfoCsvDownloadModel> {

    /** 健康情報CSVに出力する行データを記録するロガー */
    private static final Logger LOG = LoggerFactory.getLogger(HealthInfoCsvWriter.class);

    /**
     * 指定された出力設定と書き込み先で健康情報CSVを生成する準備をする。
     *
     * @param conf
     *     CSV設定情報
     * @param pw
     *     CSVの出力先となるライター
     */
    public HealthInfoCsvWriter(CsvConfig conf, PrintWriter pw) {
        super(conf, pw);
    }

    @Override
    protected void writeData(StringJoiner record, HealthInfoCsvDownloadModel model) {

        LOG.debugBean(model);
        // 1項目ごと区切る
        StringJoiner body = new StringJoiner(StringUtil.COMMA);

        // ユーザID
        write(body, String.valueOf(model.getSeqUserId()));
        // 身長
        write(body, conf.useMask() ? MaskExecutor.MASK : model.getHeight().toString());
        // 体重
        write(body, conf.useMask() ? MaskExecutor.MASK : model.getWeight().toString());
        // BMI
        write(body, conf.useMask() ? MaskExecutor.MASK : model.getBmi().toString());
        // 標準体重
        write(body, conf.useMask() ? MaskExecutor.MASK
                : model.getStandardWeight().toString());
        // 健康情報作成日時
        write(body, DateTimeUtil.toString(model.getHealthInfoRegDate(), YYYYMMDDHHMMSS));

        // 1行書き込む
        record.add(body.toString());
    }

}
