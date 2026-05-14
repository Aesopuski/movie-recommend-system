package com.movie.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.dto.MovieReviewDto;
import com.movie.dto.MovieReviewRequest;
import com.movie.entity.Movie;
import com.movie.entity.User;
import com.movie.service.*;
import com.movie.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/movies")
public class MovieController {

    @Autowired
    private MovieService movieService;

    @Autowired
    private SmartRecommendService smartRecommendService;

    @Autowired
    private UserService userService;

    @Autowired
    private MovieReviewService movieReviewService;

    @GetMapping("/smart-recommend")
    public List<Movie> smartRecommend(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String genre,
            @RequestParam(defaultValue = "20") int limit,
            Authentication authentication) {
        Long userId = resolveUserId(authentication);
        return smartRecommendService.recommend(keyword, genre, userId, limit);
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetails ud)) {
            return null;
        }
        User user = userService.getUserByUsername(ud.getUsername());
        return user != null ? user.getId() : null;
    }

    @GetMapping("/page")
    public Page<Movie> getMoviePage(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String year,
            @RequestParam(required = false) String category) {
        return movieService.getMoviePage(pageNum, pageSize, keyword, year, category);
    }

    @GetMapping("/hot")
    public List<Movie> getHotMovies(@RequestParam(defaultValue = "10") int limit) {
        return movieService.getHotMovies(limit);
    }

    @GetMapping("/recommended")
    public List<Movie> getRecommendedMovies(@RequestParam(defaultValue = "10") int limit) {
        return movieService.getRecommendedMovies(limit);
    }

    @GetMapping("/new")
    public List<Movie> getNewMovies(@RequestParam(defaultValue = "10") int limit) {
        return movieService.getNewMovies(limit);
    }

    @GetMapping("/search")
    public List<Movie> searchMovies(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "20") int limit) {
        return movieService.searchMovies(keyword, limit);
    }

    @GetMapping("/{id}/reviews")
    public List<MovieReviewDto> listReviews(@PathVariable Long id) {
        return movieReviewService.listReviewsForMovie(id);
    }

    @Autowired
    private UserCFRecommendService userCFRecommendService;

    @GetMapping("/user-cf-recommend")
    public Result<List<Movie>> getUserCFRecommend(@RequestParam Long userId) {
        List<Movie> movies = userCFRecommendService.recommendByUserCF(userId, 10);
        return Result.success(movies);
    }

    @PostMapping("/{id}/reviews")
    public Map<String, Object> addReview(@PathVariable Long id, @RequestBody MovieReviewRequest body,
                                          Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        Long userId = resolveUserId(authentication);
        if (userId == null) {
            res.put("success", false);
            res.put("message", "请先登录");
            return res;
        }
        try {
            movieReviewService.addReview(id, userId, body);
            res.put("success", true);
            res.put("message", "发表成功");
        } catch (IllegalArgumentException e) {
            res.put("success", false);
            res.put("message", e.getMessage());
        }
        return res;
    }

    @GetMapping("/{id}")
    public Movie getMovieById(@PathVariable Long id) {
        return movieService.getById(id);
    }

    @PostMapping
    public boolean addMovie(@RequestBody Movie movie) {
        return movieService.addMovie(movie);
    }

    @PutMapping("/{id}")
    public boolean updateMovie(@PathVariable Long id, @RequestBody Movie movie) {
        movie.setId(id);
        return movieService.updateMovie(movie);
    }

    @DeleteMapping("/{id}")
    public boolean deleteMovie(@PathVariable Long id) {
        return movieService.deleteMovie(id);
    }
}