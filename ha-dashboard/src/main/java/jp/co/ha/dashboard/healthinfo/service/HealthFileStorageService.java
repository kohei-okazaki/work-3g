package jp.co.ha.dashboard.healthinfo.service;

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

/**
 * 健康情報 CSV の利用者別の一時保存と照会結果の保管。
 *
 * @version 1.0.0
 */
@Service
public class HealthFileStorageService {

    /** 健康情報ファイルの保存先 */
    private final AwsS3Component s3;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param s3
     *     健康情報ファイルの保存先
     */
    HealthFileStorageService(AwsS3Component s3) {
        this.s3 = s3;
    }

    /**
     * 確認済みファイル名を保持するセッション属性名を返す。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @return セッション属性名
     */
    public String sessionKey(Long seqUserId) {
        return AwsS3Key.HEALTHINFO_FILE_REGIST.getValue() + "/" + seqUserId;
    }

    /**
     * 確認済みの登録ファイルを一時保存する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param file
     *     登録ファイル
     * @return 保存したファイル名
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public String stage(Long seqUserId, MultipartFile file) throws BaseException {
        String fileName = DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                YYYYMMDDHHMMSS_NOSEP) + FileExtension.CSV;
        s3.putFile(sessionKey(seqUserId) + "/" + fileName, file);
        return fileName;
    }

    /**
     * 確認済みの登録ファイルを開く。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param fileName
     *     確認画面で保存したファイル名
     * @return 呼び出し元の CSV リーダーが閉じる入力ストリーム
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public InputStream open(Long seqUserId, String fileName) throws BaseException {
        return s3.getS3ObjectByKey(sessionKey(seqUserId) + "/" + fileName);
    }

    /**
     * 登録が完了した一時ファイルを削除する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param fileName
     *     確認画面で保存したファイル名
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void remove(Long seqUserId, String fileName) throws BaseException {
        s3.removeS3ObjectByKeys(sessionKey(seqUserId) + "/" + fileName);
    }

    /**
     * 照会結果としてダウンロードしたファイルを保存する。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @param file
     *     照会結果の CSV
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public void archive(Long seqUserId, File file) throws BaseException {
        String key = new StringJoiner(StringUtil.THRASH)
                .add(AwsS3Key.HEALTHINFO_FILE_REFERENCE.getValue())
                .add(seqUserId.toString())
                .add(file.getName())
                .toString();
        s3.putFile(key, file);
    }
}
