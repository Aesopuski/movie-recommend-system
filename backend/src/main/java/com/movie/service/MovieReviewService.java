package com.movie.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.dto.MovieReviewDto;
import com.movie.dto.MovieReviewRequest;
import com.movie.entity.User;
import com.movie.entity.UserHistory;
import com.movie.mapper.UserHistoryMapper;
import com.movie.security.UserRoles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class MovieReviewService {

    @Autowired
    private UserHistoryMapper userHistoryMapper;

    @Autowired
    private UserService userService;

    public List<MovieReviewDto> listReviewsForMovie(Long movieId) {
        QueryWrapper<UserHistory> w = new QueryWrapper<>();
        w.eq("movie_id", movieId);
        w.and(q -> q.isNotNull("comment").ne("comment", "").or().isNotNull("rating"));
        w.orderByDesc("watch_time");
        List<UserHistory> rows = userHistoryMapper.selectList(w);
        List<MovieReviewDto> out = new ArrayList<>(rows.size());
        for (UserHistory h : rows) {
            String username = "用户";
            String role = UserRoles.USER;
            User u = userService.getById(h.getUserId());
            if (u != null && StringUtils.hasText(u.getUsername())) {
                username = u.getUsername();
            }
            if (u != null && StringUtils.hasText(u.getRole())) {
                role = u.getRole();
            }
            boolean professional = UserRoles.isFilmProfessional(role);
            out.add(new MovieReviewDto(h.getId(), username, h.getRating(), h.getComment(), h.getWatchTime(), role, professional));
        }
        return out;
    }

    public void addReview(Long movieId, Long userId, MovieReviewRequest req) {
        if (userId == null) {
            throw new IllegalStateException("未登录");
        }
        String comment = req.getComment() != null ? req.getComment().trim() : "";
        if (!StringUtils.hasText(comment) && req.getRating() == null) {
            throw new IllegalArgumentException("请填写短评或评分");
        }
        UserHistory h = new UserHistory();
        h.setUserId(userId);
        h.setMovieId(movieId);
        h.setRating(req.getRating());
        h.setComment(StringUtils.hasText(comment) ? comment : null);
        h.setWatchTime(LocalDateTime.now());
        userHistoryMapper.insert(h);
    }
}
