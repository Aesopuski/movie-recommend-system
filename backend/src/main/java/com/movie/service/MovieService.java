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

import java.util.List;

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
        wrapper.orderByDesc("score");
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
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public List<Movie> getRecommendedMovies(int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.ge("score", 8.0);
        wrapper.orderByDesc("score");
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public List<Movie> getNewMovies(int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.orderByDesc("year");
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public List<Movie> searchMovies(String keyword, int limit) {
        QueryWrapper<Movie> wrapper = new QueryWrapper<>();
        wrapper.and(w -> w.like("title", keyword).or().like("description", keyword));
        wrapper.last("LIMIT " + limit);
        return this.list(wrapper);
    }

    public boolean addMovie(Movie movie) {
        boolean ok = this.save(movie);
        if (ok && movie.getId() != null) {
            try {
                vectorStoreService.upsertMovieToVectorStore(this.getById(movie.getId()));
            } catch (Exception ignored) {
            }
        }
        return ok;
    }

    public boolean updateMovie(Movie movie) {
        boolean ok = this.updateById(movie);
        if (ok && movie.getId() != null) {
            try {
                vectorStoreService.upsertMovieToVectorStore(this.getById(movie.getId()));
            } catch (Exception ignored) {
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
}