package com.movie.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.movie.entity.Movie;
import com.movie.entity.MovieCategory;
import com.movie.mapper.MovieCategoryMapper;
import com.movie.mapper.MovieMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MovieService extends ServiceImpl<MovieMapper, Movie> {

    @Autowired
    private MovieCategoryMapper categoryMapper;

    @Autowired
    @Lazy
    private VectorStoreService vectorStoreService;


    public Page<Movie> getMoviePage(int pageNum, int pageSize, String keyword, String year, String category) {
        Page<Movie> page = new Page<>(pageNum, pageSize);
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like("title", keyword).or().like("director", keyword));
        }
        if (year != null && !year.isEmpty()) {
            wrapper.eq("year", year);
        }
        wrapper.orderByAsc("id");
        Page<Movie> result = this.page(page, wrapper);

        if (category != null && !category.isEmpty()) {
            QueryWrapper<MovieCategory> catWrapper = new QueryWrapper<>();
            catWrapper.eq("category_name", category);
            List<MovieCategory> movieCategories = categoryMapper.selectList(catWrapper);
            result.getRecords().removeIf(movie ->
                movieCategories.stream().noneMatch(c -> c.getMovieId().equals(movie.getId()))
            );
        }
        return result;
    }

    public List<Movie> getHotMovies(int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.orderByDesc("id"); // 最新添加的优先展示在最前面
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public List<Movie> getRecommendedMovies(int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.ge("score", 8.5); // 高分精选：显示评分 8.5 及以上的电影
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public List<Movie> getNewMovies(int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        int currentYear = java.time.LocalDate.now().getYear();
        wrapper.ge("year", currentYear - 2); // 新片：显示近三年的电影 (例如 2024 - 2026)
        wrapper.orderByDesc("year");
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public List<Movie> searchMovies(String keyword, int limit) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }
        String q = keyword.trim();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        LinkedHashMap<Long, Movie> orderedResults = new LinkedHashMap<>();

        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.eq("title", q);
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + safeLimit);
        appendSearchResults(orderedResults, this.list(wrapper), safeLimit);

        wrapper = new QueryWrapper<>();
        wrapper.like("title", q);
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + safeLimit);
        appendSearchResults(orderedResults, this.list(wrapper), safeLimit);

        if (orderedResults.size() >= safeLimit) {
            return orderedResults.values().stream().limit(safeLimit).toList();
        }

        wrapper = new QueryWrapper<>();
        wrapper.and(w -> w.like("title", keyword)
                .or().like("description", keyword)
                .or().like("director", keyword)
                .or().like("actors", keyword)
                .or().like("genre", keyword)
                .or().like("country", keyword));
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + safeLimit);
        appendSearchResults(orderedResults, this.list(wrapper), safeLimit);

        return orderedResults.values().stream().limit(safeLimit).toList();
    }

    private void appendSearchResults(LinkedHashMap<Long, Movie> results, List<Movie> movies, int limit) {
        for (Movie movie : movies) {
            if (movie == null || movie.getId() == null) {
                continue;
            }
            results.putIfAbsent(movie.getId(), movie);
            if (results.size() >= limit) {
                return;
            }
        }
    }

    public List<Movie> findRelatedMoviesFromDatabase(String query, int limit) {
        if (!StringUtils.hasText(query)) {
            return getRecommendedMovies(limit);
        }

        int safeLimit = Math.max(1, limit);
        String normalizedQuery = query.trim();
        LinkedHashMap<Long, Movie> relatedCandidates = new LinkedHashMap<>();
        LinkedHashMap<Long, Movie> directMatches = new LinkedHashMap<>();

        List<Movie> mentionedMovies = findMentionedMovies(normalizedQuery, 5);
        List<Movie> fieldMentionedMovies = findFieldMentionedMovies(normalizedQuery, safeLimit);
        Set<String> searchTerms = extractSearchTerms(normalizedQuery);

        for (String term : searchTerms) {
            for (Movie movie : searchMovies(term, safeLimit * 2)) {
                directMatches.putIfAbsent(movie.getId(), movie);
            }
        }

        Set<Long> referenceIds = new LinkedHashSet<>();
        for (Movie movie : mentionedMovies) {
            referenceIds.add(movie.getId());
        }
        for (Movie movie : fieldMentionedMovies) {
            directMatches.putIfAbsent(movie.getId(), movie);
            referenceIds.add(movie.getId());
        }
        if (referenceIds.isEmpty()) {
            directMatches.values().stream()
                    .limit(3)
                    .forEach(movie -> referenceIds.add(movie.getId()));
        }

        List<Movie> referenceMovies = new ArrayList<>(mentionedMovies);
        for (Movie movie : fieldMentionedMovies) {
            if (referenceMovies.stream().noneMatch(m -> m.getId().equals(movie.getId()))) {
                referenceMovies.add(movie);
            }
        }
        for (Long id : referenceIds) {
            Movie movie = directMatches.get(id);
            if (movie != null && referenceMovies.stream().noneMatch(m -> m.getId().equals(movie.getId()))) {
                referenceMovies.add(movie);
            }
        }

        for (String genre : extractGenreSeeds(referenceMovies)) {
            for (Movie movie : findMoviesByGenreToken(genre, safeLimit * 3)) {
                if (!referenceIds.contains(movie.getId())) {
                    relatedCandidates.putIfAbsent(movie.getId(), movie);
                }
            }
        }

        for (Movie movie : directMatches.values()) {
            relatedCandidates.putIfAbsent(movie.getId(), movie);
        }
        for (Movie movie : mentionedMovies) {
            relatedCandidates.putIfAbsent(movie.getId(), movie);
        }
        for (Movie movie : fieldMentionedMovies) {
            relatedCandidates.putIfAbsent(movie.getId(), movie);
        }

        List<Movie> rankedCandidates = relatedCandidates.values().stream()
                .sorted(Comparator.comparingDouble((Movie m) -> m.getScore() != null ? m.getScore() : 0.0).reversed())
                .toList();

        LinkedHashMap<Long, Movie> orderedCandidates = new LinkedHashMap<>();
        for (Movie movie : mentionedMovies) {
            orderedCandidates.putIfAbsent(movie.getId(), movie);
        }
        for (Movie movie : rankedCandidates) {
            orderedCandidates.putIfAbsent(movie.getId(), movie);
        }

        return orderedCandidates.values().stream()
                .limit(safeLimit)
                .toList();
    }

    public boolean addMovie(Movie movie) {
        boolean ok = this.save(movie);
        if (ok && movie.getId() != null) {
            try {
                vectorStoreService.upsertMovieToVectorStore(this.getById(movie.getId()));
            } catch (Exception e) {
                System.err.println("新增电影后同步 Milvus 失败 ID " + movie.getId() + ": " + e.getMessage());
            }
        }
        return ok;
    }

    public boolean updateMovie(Movie movie) {
        boolean ok = this.updateById(movie);
        if (ok && movie.getId() != null) {
            try {
                vectorStoreService.upsertMovieToVectorStore(this.getById(movie.getId()));
            } catch (Exception e) {
                System.err.println("更新电影后同步 Milvus 失败 ID " + movie.getId() + ": " + e.getMessage());
            }
        }
        return ok;
    }

    public boolean deleteMovie(Long id) {
        boolean ok = this.removeById(id);
        if (ok) {
            vectorStoreService.deleteMovieFromVectorStore(id);
        }
        return ok;
    }

    public List<Movie> getAllMovies() {
        return this.list();
    }

    public List<Movie> getMoviesByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return this.listByIds(ids);
    }

    private List<Movie> findMentionedMovies(String query, int limit) {
        String lowerQuery = query.toLowerCase(Locale.ROOT);
        return this.list().stream()
                .filter(movie -> StringUtils.hasText(movie.getTitle()))
                .filter(movie -> titleMatchesQuery(movie.getTitle(), lowerQuery))
                .limit(limit)
                .toList();
    }

    private boolean titleMatchesQuery(String title, String lowerQuery) {
        String normalizedTitle = title.trim().toLowerCase(Locale.ROOT);
        if (normalizedTitle.length() >= 2 && lowerQuery.contains(normalizedTitle)) {
            return true;
        }
        for (String token : normalizedTitle.split("[：:·\\-—_\\s]+")) {
            if (token.length() >= 2 && lowerQuery.contains(token)) {
                return true;
            }
        }
        return lowerQuery.length() >= 2 && normalizedTitle.contains(lowerQuery);
    }

    private List<Movie> findFieldMentionedMovies(String query, int limit) {
        String lowerQuery = query.toLowerCase(Locale.ROOT);
        return this.list().stream()
                .filter(movie -> fieldMatchesQuery(movie, lowerQuery))
                .sorted(Comparator.comparingDouble((Movie m) -> m.getScore() != null ? m.getScore() : 0.0).reversed())
                .limit(limit)
                .toList();
    }

    private boolean fieldMatchesQuery(Movie movie, String lowerQuery) {
        return containsFieldToken(movie.getDirector(), lowerQuery)
                || containsFieldToken(movie.getActors(), lowerQuery)
                || containsFieldToken(movie.getCountry(), lowerQuery)
                || containsFieldToken(movie.getGenre(), lowerQuery);
    }

    private boolean containsFieldToken(String value, String lowerQuery) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() >= 2 && lowerQuery.contains(normalized)) {
            return true;
        }
        for (String token : normalized.split("[,，/、：:·\\-—_\\s]+")) {
            if (token.length() >= 2 && lowerQuery.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private Set<String> extractSearchTerms(String query) {
        Set<String> terms = new LinkedHashSet<>();
        addRegexTerms(terms, query, "《([^》]{1,50})》");
        addRegexTerms(terms, query, "“([^”]{1,50})”");
        addRegexTerms(terms, query, "\"([^\"]{1,50})\"");

        String cleaned = query
                .replaceAll("(?i)(现在|候选池|系统|内部|召回|里面|里|有|吗|了|类似|推荐|电影|影片|我想看|有没有|帮我找|同类型|相关|的)", " ")
                .replaceAll("[《》“”\"，。！？、,.;:：!？]", " ")
                .trim();
        for (String part : cleaned.split("\\s+")) {
            if (StringUtils.hasText(part) && part.length() >= 2 && part.length() <= 30) {
                terms.add(part);
                if (part.endsWith("片") && part.length() > 2) {
                    terms.add(part.substring(0, part.length() - 1));
                }
            }
        }
        if (terms.isEmpty() && query.length() <= 30) {
            terms.add(query);
        }
        return terms;
    }

    private void addRegexTerms(Set<String> terms, String query, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(query);
        while (matcher.find()) {
            String term = matcher.group(1).trim();
            if (StringUtils.hasText(term)) {
                terms.add(term);
            }
        }
    }

    private Set<String> extractGenreSeeds(List<Movie> movies) {
        Set<String> genres = new LinkedHashSet<>();
        for (Movie movie : movies) {
            if (!StringUtils.hasText(movie.getGenre())) {
                continue;
            }
            for (String genre : movie.getGenre().split("[,，/、\\s]+")) {
                String normalized = genre.trim();
                if (normalized.length() >= 2) {
                    genres.add(normalized);
                }
            }
        }
        return genres;
    }

    private List<Movie> findMoviesByGenreToken(String genre, int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.like("genre", genre);
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + Math.max(1, limit));
        return this.list(wrapper);
    }
}
