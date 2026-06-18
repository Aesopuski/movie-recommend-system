package com.movie.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.dto.MovieReviewDto;
import com.movie.dto.MovieReviewRequest;
import com.movie.entity.Movie;
import com.movie.entity.User;
import com.movie.entity.CommentReport;
import com.movie.entity.ReviewLikeDislike;
import com.movie.mapper.CommentReportMapper;
import com.movie.mapper.ReviewLikeDislikeMapper;
import com.movie.mapper.UserHistoryMapper;
import com.movie.service.*;
import com.movie.utils.Result;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/movies")
public class MovieController {

    @Autowired
    private MovieService movieService;

    @Autowired
    private VectorStoreService vectorStoreService;

    @Autowired
    private SmartRecommendService smartRecommendService;

    @Autowired
    private UserService userService;

    @Autowired
    private MovieReviewService movieReviewService;

    @Autowired
    private ReviewLikeDislikeMapper reviewLikeDislikeMapper;

    @Autowired
    private CommentReportMapper commentReportMapper;

    @Autowired
    private UserHistoryMapper userHistoryMapper;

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

    private boolean canManageMovies(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return false;
        }
        User user = userService.getUserByUsername(authentication.getName());
        return user != null && ("ADMIN".equals(user.getRole()) || "EDITOR".equals(user.getRole()));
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

    @PostMapping("/vector/sync")
    public Map<String, Object> syncAllMoviesToVectorStore(Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        if (!canManageMovies(authentication)) {
            res.put("success", false);
            res.put("message", "无权同步候选池");
            return res;
        }
        try {
            int count = vectorStoreService.syncAllMoviesToVectorStore();
            res.put("success", true);
            res.put("synced", count);
            res.put("message", "已同步 " + count + " 部电影到 Milvus 候选池");
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "同步候选池失败：" + e.getMessage());
        }
        return res;
    }

    @PostMapping("/{id}/vector/sync")
    public Map<String, Object> syncMovieToVectorStore(@PathVariable Long id, Authentication authentication) {
        Map<String, Object> res = new HashMap<>();
        if (!canManageMovies(authentication)) {
            res.put("success", false);
            res.put("message", "无权同步候选池");
            return res;
        }
        Movie movie = movieService.getById(id);
        if (movie == null) {
            res.put("success", false);
            res.put("message", "电影不存在");
            return res;
        }
        try {
            vectorStoreService.upsertMovieToVectorStore(movie);
            res.put("success", true);
            res.put("message", "已同步《" + movie.getTitle() + "》到 Milvus 候选池");
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", "同步候选池失败：" + e.getMessage());
        }
        return res;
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
    // 💡 通过分类查找电影
    @GetMapping("/category")
    public List<Movie> getMoviesByCategory(@RequestParam String genre) {
        // 使用 like 模糊查询，比如包含“科幻”的所有电影
        return movieService.list(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Movie>()
                .like("genre", genre));
    }
    // 💡 通过导演查找电影
    @GetMapping("/search/director")
    public List<Movie> getMoviesByDirector(@RequestParam String name) {
        return movieService.list(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Movie>()
                .like("director", name));
    }

    // 💡 通过主演查找电影
    @GetMapping("/search/actor")
    public List<Movie> getMoviesByActor(@RequestParam String name) {
        return movieService.list(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Movie>()
                .like("actors", name));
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
    // 前端调用删除的 API 接口
    @org.springframework.web.bind.annotation.DeleteMapping("/reviews/{reviewId}")
    public java.util.Map<String, Object> deleteReview(
            @org.springframework.web.bind.annotation.PathVariable Long reviewId,
            org.springframework.security.core.Authentication authentication) {

        java.util.Map<String, Object> res = new java.util.HashMap<>();
        if (authentication == null || authentication.getName() == null) {
            res.put("success", false);
            res.put("message", "请先登录");
            return res;
        }

        // 获取当前登录用户的信息
        com.movie.entity.User user = userService.getUserByUsername(authentication.getName());
        try {
            // 调用我们刚才写的 Service 方法
            movieReviewService.deleteReview(reviewId, user.getId(), user.getRole());
            res.put("success", true);
            res.put("message", "删除成功");
        } catch (Exception e) {
            res.put("success", false);
            res.put("message", e.getMessage());
        }
        return res;
    }

    // 💡 点赞/点踩评论
    @PostMapping("/reviews/{reviewId}/like-dislike")
    public Map<String, Object> toggleLikeDislike(
            @PathVariable Long reviewId,
            @RequestBody Map<String, Integer> data,
            Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false); res.put("message", "用户不存在"); return res;
        }

        Integer type = data.get("type"); // 1:点赞, 2:点踩
        if (type == null || (type != 1 && type != 2)) {
            res.put("success", false); res.put("message", "无效的操作类型"); return res;
        }

        QueryWrapper<ReviewLikeDislike> w = new QueryWrapper<>();
        w.eq("review_id", reviewId).eq("user_id", user.getId());
        ReviewLikeDislike existing = reviewLikeDislikeMapper.selectOne(w.last("limit 1"));

        if (existing != null) {
            if (existing.getType().equals(type)) {
                reviewLikeDislikeMapper.deleteById(existing.getId());
                res.put("userLikeType", 0);
                res.put("message", "已取消操作");
            } else {
                existing.setType(type);
                existing.setCreateTime(LocalDateTime.now());
                reviewLikeDislikeMapper.updateById(existing);
                res.put("userLikeType", type);
                res.put("message", type == 1 ? "已点赞" : "已点踩");
            }
        } else {
            ReviewLikeDislike item = new ReviewLikeDislike();
            item.setReviewId(reviewId);
            item.setUserId(user.getId());
            item.setType(type);
            item.setCreateTime(LocalDateTime.now());
            reviewLikeDislikeMapper.insert(item);
            res.put("userLikeType", type);
            res.put("message", type == 1 ? "已点赞" : "已点踩");
        }

        Long likeCount = reviewLikeDislikeMapper.selectCount(new QueryWrapper<ReviewLikeDislike>()
                .eq("review_id", reviewId).eq("type", 1));
        Long dislikeCount = reviewLikeDislikeMapper.selectCount(new QueryWrapper<ReviewLikeDislike>()
                .eq("review_id", reviewId).eq("type", 2));

        res.put("success", true);
        res.put("likeCount", likeCount.intValue());
        res.put("dislikeCount", dislikeCount.intValue());
        return res;
    }

    // 💡 影评人举报评论
    @PostMapping("/reviews/{reviewId}/report")
    public Map<String, Object> reportComment(
            @PathVariable Long reviewId,
            @RequestBody Map<String, String> data,
            Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false); res.put("message", "用户不存在"); return res;
        }

        if (!"PROFESSIONAL".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) {
            res.put("success", false); res.put("message", "只有认证影评人才能举报评论"); return res;
        }

        String reason = data.getOrDefault("reason", "").trim();
        if (reason.isEmpty()) {
            res.put("success", false); res.put("message", "举报原因不能为空"); return res;
        }

        Long duplicateCount = commentReportMapper.selectCount(new QueryWrapper<CommentReport>()
                .eq("review_id", reviewId).eq("reporter_id", user.getId()).eq("status", 0));
        if (duplicateCount > 0) {
            res.put("success", false); res.put("message", "您已经举报过该评论，请耐心等待管理员审核"); return res;
        }

        CommentReport report = new CommentReport();
        report.setReviewId(reviewId);
        report.setReporterId(user.getId());
        report.setReason(reason);
        report.setStatus(0);
        report.setCreateTime(LocalDateTime.now());
        commentReportMapper.insert(report);

        res.put("success", true);
        res.put("message", "举报成功，管理员会尽快处理");
        return res;
    }

    // 影评人：查看自己提交过的举报及处理状态
    @GetMapping("/reports/my")
    public Map<String, Object> listMyReports(Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false); res.put("message", "用户不存在"); return res;
        }
        if (!"PROFESSIONAL".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) {
            res.put("success", false); res.put("message", "只有认证影评人才能查看举报记录"); return res;
        }

        List<CommentReport> reports = commentReportMapper.selectList(new QueryWrapper<CommentReport>()
                .eq("reporter_id", user.getId())
                .orderByDesc("create_time"));

        List<Map<String, Object>> list = new java.util.ArrayList<>();
        for (CommentReport report : reports) {
            list.add(buildReportRow(report));
        }

        res.put("success", true);
        res.put("data", list);
        return res;
    }

    // 💡 管理员：获取所有待审核举报记录
    @GetMapping("/admin/reports")
    public Map<String, Object> listReports(Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null || !"ADMIN".equals(user.getRole())) {
            res.put("success", false); res.put("message", "无权访问，仅限管理员"); return res;
        }

        List<CommentReport> reports = commentReportMapper.selectList(new QueryWrapper<CommentReport>()
                .eq("status", 0)
                .orderByDesc("create_time"));

        List<Map<String, Object>> list = new java.util.ArrayList<>();
        for (CommentReport r : reports) {
            list.add(buildReportRow(r));
        }

        res.put("success", true);
        res.put("data", list);
        return res;
    }

    // 💡 管理员：处理举报（同意删除评论或忽略举报）
    @PostMapping("/admin/reports/{reportId}/handle")
    public Map<String, Object> handleReport(
            @PathVariable Long reportId,
            @RequestBody Map<String, String> data,
            Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null || !"ADMIN".equals(user.getRole())) {
            res.put("success", false); res.put("message", "无权操作，仅限管理员"); return res;
        }

        CommentReport report = commentReportMapper.selectById(reportId);
        if (report == null) {
            res.put("success", false); res.put("message", "举报记录不存在"); return res;
        }

        String action = data.get("action");
        if ("approve".equalsIgnoreCase(action)) {
            report.setStatus(1);
            commentReportMapper.updateById(report);

            movieReviewService.deleteReview(report.getReviewId(), user.getId(), user.getRole());
            res.put("message", "举报已处理：同意删除该评论！");
        } else if ("reject".equalsIgnoreCase(action)) {
            report.setStatus(2);
            commentReportMapper.updateById(report);
            res.put("message", "举报已处理：忽略本次举报。");
        } else {
            res.put("success", false); res.put("message", "未知操作"); return res;
        }

        res.put("success", true);
        return res;
    }

    private Map<String, Object> buildReportRow(CommentReport report) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", report.getId());
        map.put("reviewId", report.getReviewId());
        map.put("reason", report.getReason());
        map.put("status", report.getStatus());
        map.put("statusText", reportStatusText(report.getStatus()));
        map.put("createTime", report.getCreateTime());

        User reporter = userService.getById(report.getReporterId());
        map.put("reporterName", reporter != null ? reporter.getUsername() : "未知影评人");

        com.movie.entity.UserHistory review = userHistoryMapper.selectById(report.getReviewId());
        if (review != null) {
            map.put("comment", review.getComment());
            User author = userService.getById(review.getUserId());
            map.put("authorName", author != null ? author.getUsername() : "未知用户");

            Movie movie = movieService.getById(review.getMovieId());
            map.put("movieTitle", movie != null ? movie.getTitle() : "未知电影");
            map.put("movieId", review.getMovieId());
        } else {
            map.put("comment", "[该评论已被删除]");
            map.put("authorName", "-");
            map.put("movieTitle", "-");
            map.put("movieId", null);
        }
        return map;
    }

    private String reportStatusText(Integer status) {
        if (status == null || status == 0) {
            return "待管理员审核";
        }
        if (status == 1) {
            return "举报成功，评论已删除";
        }
        if (status == 2) {
            return "已忽略";
        }
        return "未知状态";
    }
}
