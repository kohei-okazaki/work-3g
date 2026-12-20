package jp.co.ha.business.news.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;

import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.NewsInfo;

/**
 * お知らせの公開と取得。
 *
 * @version 1.0.0
 */
public interface NewsPublicationService {

    /**
     * 指定したページのお知らせ情報リストを取得する
     *
     * @param pageable
     *     取得するページの位置と件数
     * @return お知らせ情報リスト
     * @throws BaseException
     *     S3からお知らせ情報の取得に失敗した場合
     * @throws SystemRuntimeException
     *     お知らせ本文の入力ストリームを閉じる処理などで入出力に失敗した場合
     */
    List<NewsDto> getNewsList(Pageable pageable) throws BaseException;

    /**
     * S3からお知らせ本文を読み込み、画面で使うお知らせ情報に変換する。
     *
     * @param s3Key
     *     S3キー
     * @return お知らせ本文の変換結果。JSONを読み取れないかDTOに変換できない場合は {@code null}
     * @throws BaseException
     *     S3からお知らせ本文を取得できなかった場合
     * @throws SystemRuntimeException
     *     お知らせ本文の入力ストリームを閉じる処理などで入出力に失敗した場合
     */
    NewsDto getNewsDto(String s3Key) throws BaseException;

    /**
     * お知らせ情報を登録
     *
     * @param dto
     *     お知らせ情報Dto
     * @throws BaseException
     *     お知らせ情報JSONのアップロードに失敗した場合
     * @throws SystemRuntimeException
     *     お知らせ本文のJSON変換またはSlack共有に失敗した場合
     */
    void createNews(NewsDto dto) throws BaseException;

    /**
     * お知らせ情報を更新
     *
     * @param dto
     *     お知らせ情報Dto
     * @param s3Key
     *     S3キー
     * @throws BaseException
     *     お知らせ情報JSONのアップロードに失敗した場合
     * @throws SystemRuntimeException
     *     お知らせ本文のJSON変換またはSlack共有に失敗した場合
     */
    void updateNews(NewsDto dto, String s3Key) throws BaseException;

    /**
     * お知らせ情報を削除
     *
     * @param s3Key
     *     S3キー
     * @throws BaseException
     *     お知らせ情報JSONの削除に失敗した場合
     */
    void remove(String s3Key) throws BaseException;

    /**
     * お知らせ情報一覧を取得
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return お知らせ情報一覧
     */
    List<NewsInfo> findAll(SelectOption selectOption);

    /**
     * お知らせ情報の総件数を取得する
     *
     * @return 総件数
     */
    long count();

    /**
     * お知らせ情報を取得
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return お知らせ情報
     */
    Optional<NewsInfo> findById(Long seqNewsInfoId);

    /**
     * お知らせ情報を論理削除
     *
     * @param news
     *     お知らせ情報
     */
    void updateLogicalDelete(NewsInfo news);

}
