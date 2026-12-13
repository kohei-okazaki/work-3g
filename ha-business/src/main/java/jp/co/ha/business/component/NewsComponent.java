package jp.co.ha.business.component;

import static jp.co.ha.common.db.SelectOption.SortType.DESC;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.db.crud.create.NewsInfoCreateService;
import jp.co.ha.business.db.crud.read.NewsInfoSearchService;
import jp.co.ha.business.db.crud.update.NewsInfoUpdateService;
import jp.co.ha.business.dto.NewsDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.aws.AwsS3Component;
import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.SelectOption.SelectOptionBuilder;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.io.file.json.reader.JsonReader;
import jp.co.ha.common.type.Charset;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.db.entity.NewsInfo;

/**
 * お知らせの公開情報を管理し、本文の保存と登録・編集時の通知を行う。
 * 
 * @version 1.0.0
 */
@Service
public class NewsComponent {

    /** S3に保存するお知らせ本文をJSONとDTOの間で変換する処理 */
    private JsonReader jsonReader;

    /** お知らせ本文の格納先と公開状態をデータベースに登録するサービス */
    private final NewsInfoCreateService createService;
    /** お知らせの論理削除をデータベースに反映するサービス */
    private final NewsInfoUpdateService updateService;
    /** お知らせ一覧や詳細用にデータベースの管理情報を参照するサービス */
    private final NewsInfoSearchService searchService;
    /** お知らせ本文のS3への保存、読み出し、削除を行うコンポーネント */
    private final AwsS3Component s3;
    /** お知らせの登録・編集内容をSlackへ通知するコンポーネント */
    private final SlackApiComponent slack;

    /**
     * お知らせ本文の読み書きに使用するJSONリーダーを設定する。
     *
     * @param jsonReader
     *     保存済みのお知らせ本文を読み込み、更新内容をJSONに変換するリーダー
     * @param createService
     *     お知らせ本文の格納先と公開状態をデータベースに登録するサービス
     * @param updateService
     *     お知らせの論理削除をデータベースに反映するサービス
     * @param searchService
     *     お知らせ一覧や詳細用にデータベースの管理情報を参照するサービス
     * @param s3
     *     お知らせ本文のS3への保存、読み出し、削除を行うコンポーネント
     * @param slack
     *     お知らせの登録・編集内容をSlackへ通知するコンポーネント
     */
    NewsComponent(JsonReader jsonReader, NewsInfoCreateService createService,
            NewsInfoUpdateService updateService, NewsInfoSearchService searchService,
            AwsS3Component s3, SlackApiComponent slack) {
        this.createService = createService;
        this.updateService = updateService;
        this.searchService = searchService;
        this.s3 = s3;
        this.slack = slack;
        this.jsonReader = jsonReader;
    }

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
    public List<NewsDto> getNewsList(Pageable pageable) throws BaseException {

        SelectOption selectOption = new SelectOptionBuilder()
                .orderBy("SEQ_NEWS_INFO_ID", DESC)
                .pageable(pageable)
                .build();

        List<NewsDto> newsList = new ArrayList<>();
        for (NewsInfo entity : findAll(selectOption)) {
            // S3からお知らせJSONを取得
            newsList.add(getNewsDto(entity.getS3Key()));
        }
        return newsList;
    }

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
    public NewsDto getNewsDto(String s3Key) throws BaseException {
        // S3からお知らせJSONを取得
        try (InputStream is = s3.getS3ObjectByKey(s3Key)) {
            return jsonReader.read(is, NewsDto.class);
        } catch (IOException e) {
            throw new SystemRuntimeException(e);
        }
    }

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
    public void createNews(NewsDto dto) throws BaseException {

        // S3キーを取得
        String s3Key = getS3Key();
        NewsInfo news = new NewsInfo();
        news.setS3Key(s3Key);
        news.setDeleteFlag(false);

        // おしらせ情報 登録
        createService.create(news);

        // お知らせ情報JSON S3アップロード
        dto.setSeqNewsInfoId(news.getSeqNewsInfoId());

        upload(s3Key, dto);
    }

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
    public void updateNews(NewsDto dto, String s3Key) throws BaseException {
        // お知らせ情報JSON アップロード
        upload(s3Key, dto);
    }

    /**
     * お知らせ情報を削除
     *
     * @param s3Key
     *     S3キー
     * @throws BaseException
     *     お知らせ情報JSONの削除に失敗した場合
     */
    public void remove(String s3Key) throws BaseException {
        s3.removeS3ObjectByKeys(s3Key);
    }

    /**
     * お知らせ情報一覧を取得
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return お知らせ情報一覧
     */
    public List<NewsInfo> findAll(SelectOption selectOption) {
        return searchService.findAll(selectOption);
    }

    /**
     * お知らせ情報の総件数を取得する
     *
     * @return 総件数
     */
    public long count() {
        return searchService.countBySeqNewsInfoId(null);
    }

    /**
     * お知らせ情報を取得
     *
     * @param seqNewsInfoId
     *     お知らせ情報ID
     * @return お知らせ情報
     */
    public Optional<NewsInfo> findById(Long seqNewsInfoId) {
        return searchService.findById(seqNewsInfoId);
    }

    /**
     * お知らせ情報を論理削除
     *
     * @param news
     *     お知らせ情報
     */
    public void updateLongicalDelete(NewsInfo news) {
        news.setDeleteFlag(true);
        updateService.update(news);
    }

    /**
     * S3キーを返す
     *
     * @return S3キー
     */
    private String getS3Key() {
        return new StringJoiner(StringUtil.THRASH)
                .add(AwsS3Key.NEWS_JSON.getValue())
                .add(DateTimeUtil.toString(DateTimeUtil.getSysDate(),
                        YYYYMMDDHHMMSS_NOSEP) + FileExtension.JSON)
                .toString();
    }

    /**
     * お知らせ本文をJSONとして保存し、同じ内容をSlackに共有する。
     *
     * @param s3Key
     *     S3キー
     * @param dto
     *     お知らせ情報Dto
     * @throws BaseException
     *     JSONのアップロードに失敗した場合
     * @throws SystemRuntimeException
     *     お知らせ本文のJSON変換またはSlack共有に失敗した場合
     */
    private void upload(String s3Key, NewsDto dto) throws BaseException {

        try {
            byte[] jsonByte = jsonReader.read(dto).getBytes(Charset.UTF_8.getValue());

            try (InputStream is = new ByteArrayInputStream(jsonByte)) {
                s3.putFile(s3Key, Long.valueOf(jsonByte.length), is);
            } catch (IOException e) {
                throw new BusinessException(e);
            }

            // Slack通知
            slack.sendFile(ContentType.ROOT, jsonByte, s3Key, "お知らせ登録/編集");

        } catch (UnsupportedEncodingException e) {
            // 文字コードが不正な場合
            throw new BusinessException(e);
        }
    }

}
