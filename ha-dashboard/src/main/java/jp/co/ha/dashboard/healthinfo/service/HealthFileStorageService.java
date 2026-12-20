package jp.co.ha.dashboard.healthinfo.service;

import java.io.File;
import java.io.InputStream;

import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.exception.BaseException;

/**
 * 健康情報 CSV の利用者別の一時保存と照会結果の保管。
 *
 * @version 1.0.0
 */
public interface HealthFileStorageService {

    /**
     * 確認済みファイル名を保持するセッション属性名を返す。
     *
     * @param seqUserId
     *     認証済みのユーザID
     * @return セッション属性名
     */
    String sessionKey(Long seqUserId);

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
    String stage(Long seqUserId, MultipartFile file) throws BaseException;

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
    InputStream open(Long seqUserId, String fileName) throws BaseException;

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
    void remove(Long seqUserId, String fileName) throws BaseException;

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
    void archive(Long seqUserId, File file) throws BaseException;
}
