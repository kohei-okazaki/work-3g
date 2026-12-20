package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.io.File;
import java.io.InputStream;
import java.util.StringJoiner;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.dashboard.healthinfo.service.HealthFileStorageService;

/**
 * 健康情報 CSV の利用者別の一時保存と照会結果の保管の実装。
 *
 * @version 1.0.0
 */
@Service
public class HealthFileStorageServiceImpl implements HealthFileStorageService {

    /** 健康情報ファイルの保存先 */
    private final AwsS3Component storage;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param storage
     *     健康情報ファイルの保存先
     */
    HealthFileStorageServiceImpl(AwsS3Component storage) {
        this.storage = storage;
    }

    @Override
    public String sessionKey(Long userId) {
        return AwsS3Key.HEALTHINFO_FILE_REGIST.getValue() + "/" + userId;
    }

    @Override
    public String stage(Long userId, MultipartFile file) throws BaseException {
        String fileName = DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                YYYYMMDDHHMMSS_NOSEP) + FileExtension.CSV;
        storage.putFile(sessionKey(userId) + "/" + fileName, file);
        return fileName;
    }

    @Override
    public InputStream open(Long userId, String fileName) throws BaseException {
        return storage.getS3ObjectByKey(sessionKey(userId) + "/" + fileName);
    }

    @Override
    public void remove(Long userId, String fileName) throws BaseException {
        storage.removeS3ObjectByKeys(sessionKey(userId) + "/" + fileName);
    }

    @Override
    public void archive(Long userId, File file) throws BaseException {
        String key = new StringJoiner(StringUtil.THRASH)
                .add(AwsS3Key.HEALTHINFO_FILE_REFERENCE.getValue())
                .add(userId.toString())
                .add(file.getName())
                .toString();
        storage.putFile(key, file);
    }
}
