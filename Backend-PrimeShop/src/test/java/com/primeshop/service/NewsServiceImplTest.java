package com.primeshop.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.primeshop.news.News;
import com.primeshop.news.NewsCategory;
import com.primeshop.news.NewsCategoryRepo;
import com.primeshop.news.NewsRepository;
import com.primeshop.news.NewsRequest;
import com.primeshop.news.NewsServiceImpl;
import com.primeshop.news.NewsStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NewsServiceImplTest {
    @Mock
    private NewsRepository newsRepository;

    @Mock
    private NewsCategoryRepo newsCategoryRepository;

    @InjectMocks
    private NewsServiceImpl newsService;

    @Test
    void createPublishedNewsGeneratesSlugAndPublicationTime() {
        NewsCategory category = new NewsCategory();
        category.setId(7L);
        when(newsCategoryRepository.findById(7L)).thenReturn(Optional.of(category));
        when(newsRepository.save(any(News.class))).thenAnswer(invocation -> {
            News news = invocation.getArgument(0);
            news.setId(11L);
            return news;
        });

        var response = newsService.createNews(request("Hello, Prime Shop!", 7L, "PUBLISHED"));

        assertEquals(11L, response.getId());
        assertEquals("hello-prime-shop", response.getSlug());
        assertEquals("PUBLISHED", response.getStatus());
        assertEquals(7L, response.getCategoryId());
        assertNotNull(response.getPublishedAt());
        ArgumentCaptor<News> newsCaptor = ArgumentCaptor.forClass(News.class);
        verify(newsRepository).save(newsCaptor.capture());
        assertEquals(0, newsCaptor.getValue().getViewCount());
        assertEquals(category, newsCaptor.getValue().getCategory());
    }

    @Test
    void readingPublishedNewsBySlugIncrementsViewCount() {
        News news = new News();
        news.setId(11L);
        news.setTitle("News");
        news.setSlug("news");
        news.setStatus(NewsStatus.PUBLISHED);
        news.setViewCount(4);
        when(newsRepository.findBySlugAndStatus("news", NewsStatus.PUBLISHED))
            .thenReturn(Optional.of(news));

        var response = newsService.getNewsBySlug("news");

        assertEquals("news", response.getSlug());
        assertEquals(4, response.getViewCount());
        verify(newsRepository).incrementViewCount(11L);
    }

    @Test
    void rejectsInvalidNewsRequestBeforeSaving() {
        NewsRequest request = request(" ", null, "PUBLISHED");

        assertThrows(IllegalArgumentException.class, () -> newsService.createNews(request));

        verify(newsRepository, never()).save(any(News.class));
        verify(newsCategoryRepository, never()).findById(any());
    }

    private NewsRequest request(String title, Long categoryId, String status) {
        NewsRequest request = new NewsRequest();
        request.setTitle(title);
        request.setTextUrl("https://example.test/article");
        request.setCategoryId(categoryId);
        request.setStatus(status);
        return request;
    }
}
