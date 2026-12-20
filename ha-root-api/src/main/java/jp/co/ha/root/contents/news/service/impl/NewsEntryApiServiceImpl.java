package jp.co.ha.root.contents.news.service.impl;

import org.springframework.stereotype.Service;

import jp.co.ha.business.news.dto.NewsDto;
import jp.co.ha.business.news.service.NewsPublicationService;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.news.service.NewsEntryApiService;

/**
 * お知らせ登録リクエストの変換の実装。
 *
 * @version 1.0.0
 */
@Service
public class NewsEntryApiServiceImpl implements NewsEntryApiService {

    /** お知らせの登録 */
    private final NewsPublicationService newsPublicationService;

    /**
     * お知らせの登録を行う業務サービスを受け取る。
     *
     * @param newsPublicationService
     *     お知らせの登録
     */
    NewsEntryApiServiceImpl(NewsPublicationService newsPublicationService) {
        this.newsPublicationService = newsPublicationService;
    }

    @Override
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
