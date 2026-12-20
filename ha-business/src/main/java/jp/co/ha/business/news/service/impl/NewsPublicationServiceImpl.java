package jp.co.ha.business.news.service.impl;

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
import jp.co.ha.business.db.crud.NewsInfoSearchService;
import jp.co.ha.business.db.crud.NewsInfoWriteService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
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
 * お知らせの公開と取得を担当する業務サービス。
 *
 * @version 1.0.0
 */
@Service
public class NewsPublicationServiceImpl implements NewsPublicationService {

    /** S3に保存するお知らせ本文をJSONとDTOの間で変換する処理 */
    private final JsonReader jsonReader;

    /** 管理情報の書き込み */
    private final NewsInfoWriteService newsInfoWriteService;
    /** お知らせ一覧や詳細用にデータベースの管理情報を参照するサービス */
    private final NewsInfoSearchService newsInfoSearchService;
    /** お知らせ本文のS3への保存、読み出し、削除を行うコンポーネント */
    private final AwsS3Component s3;
    /** お知らせの登録・編集内容をSlackへ通知するコンポーネント */
    private final SlackApiComponent slack;

    /**
     * お知らせ本文の読み書きに使用するJSONリーダーを設定する。
     *
     * @param jsonReader
     *     保存済みのお知らせ本文を読み込み、更新内容をJSONに変換するリーダー
     * @param newsInfoWriteService
     *     管理情報の書き込み
     * @param newsInfoSearchService
     *     お知らせ一覧や詳細用にデータベースの管理情報を参照するサービス
     * @param s3
     *     お知らせ本文のS3への保存、読み出し、削除を行うコンポーネント
     * @param slack
     *     お知らせの登録・編集内容をSlackへ通知するコンポーネント
     */
    NewsPublicationServiceImpl(JsonReader jsonReader,
            NewsInfoWriteService newsInfoWriteService,
            NewsInfoSearchService newsInfoSearchService,
            AwsS3Component s3,
            SlackApiComponent slack) {
        this.newsInfoWriteService = newsInfoWriteService;
        this.newsInfoSearchService = newsInfoSearchService;
        this.s3 = s3;
        this.slack = slack;
        this.jsonReader = jsonReader;
    }

    @Override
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

    @Override
    public NewsDto getNewsDto(String s3Key) throws BaseException {
        // S3からお知らせJSONを取得
        try (InputStream is = s3.getS3ObjectByKey(s3Key)) {
            return jsonReader.read(is, NewsDto.class);
        } catch (IOException e) {
            throw new SystemRuntimeException(e);
        }
    }

    @Override
    public void createNews(NewsDto dto) throws BaseException {

        // S3キーを取得
        String s3Key = getS3Key();
        NewsInfo news = new NewsInfo();
        news.setS3Key(s3Key);
        news.setDeleteFlag(false);

        // おしらせ情報 登録
        newsInfoWriteService.create(news);

        // お知らせ情報JSON S3アップロード
        dto.setSeqNewsInfoId(news.getSeqNewsInfoId());

        upload(s3Key, dto);
    }

    @Override
    public void updateNews(NewsDto dto, String s3Key) throws BaseException {
        // お知らせ情報JSON アップロード
        upload(s3Key, dto);
    }

    @Override
    public void remove(String s3Key) throws BaseException {
        s3.removeS3ObjectByKeys(s3Key);
    }

    @Override
    public List<NewsInfo> findAll(SelectOption selectOption) {
        return newsInfoSearchService.findAll(selectOption);
    }

    @Override
    public long count() {
        return newsInfoSearchService.countBySeqNewsInfoId(null);
    }

    @Override
    public Optional<NewsInfo> findById(Long seqNewsInfoId) {
        return newsInfoSearchService.findById(seqNewsInfoId);
    }

    @Override
    public void updateLogicalDelete(NewsInfo news) {
        news.setDeleteFlag(true);
        newsInfoWriteService.update(news);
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
