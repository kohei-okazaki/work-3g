package jp.co.ha.root.contents.news.service;

import org.springframework.stereotype.Service;

import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;

/**
 * お知らせ登録リクエストの変換。
 *
 * @version 1.0.0
 */
@Service
public class NewsEntryApiService {

    /** お知らせの登録 */
    private final NewsPublicationService newsPublicationService;

    /**
     * お知らせの登録を行う業務サービスを受け取る。
     *
     * @param newsPublicationService
     *     お知らせの登録
     */
    NewsEntryApiService(NewsPublicationService newsPublicationService) {
        this.newsPublicationService = newsPublicationService;
    }

    /**
     * お知らせ情報を登録する
     *
     * @param request
     *     おしらせ情報登録APIリクエスト
     * @throws BaseException
     *     お知らせ情報JSONのアップロードに失敗した場合
     */
    public void createNews(NewsEntryApiRequest request) throws BaseException {

        NewsDto dto = new NewsDto();
        BeanUtil.copy(request, dto);

        NewsDto.Tag tag = new NewsDto.Tag();
        BeanUtil.copy(request.getTag(), tag);
        dto.setTag(tag);

        // お知らせ情報の登録とJSONアップロード
        newsPublicationService.createNews(dto);
    }
}
