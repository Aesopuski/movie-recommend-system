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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class MovieReviewService {

    @Autowired
    private UserHistoryMapper userHistoryMapper;

    @Autowired
    private UserService userService;

    @Autowired
    private com.movie.mapper.ReviewLikeDislikeMapper reviewLikeDislikeMapper;

    @Autowired
    private com.movie.mapper.CommentReportMapper commentReportMapper;

    public List<MovieReviewDto> listReviewsForMovie(Long movieId) {
        QueryWrapper<UserHistory> w = new QueryWrapper<>();
        w.eq("movie_id", movieId);
        w.and(q -> q.isNotNull("comment").ne("comment", "").or().isNotNull("rating"));
        w.orderByAsc("watch_time"); // 评论通常按时间正序（旧的在上面）
        List<UserHistory> rows = userHistoryMapper.selectList(w);

        // 💡 尝试获取当前登录用户，用以填充 userLikeType 状态
        String loggedUsername = null;
        try {
            org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getName() != null && !auth.getName().equals("anonymousUser")) {
                loggedUsername = auth.getName();
            }
        } catch (Exception e) {
            // ignore
        }
        User currentUser = null;
        if (loggedUsername != null) {
            currentUser = userService.getUserByUsername(loggedUsername);
        }
        final Long currentUserId = currentUser != null ? currentUser.getId() : null;

        // 1. 把所有数据库记录转换为 DTO
        List<MovieReviewDto> allDtos = new ArrayList<>();
        for (UserHistory h : rows) {
            String authorName = "用户";
            String role = UserRoles.USER;
            User u = userService.getById(h.getUserId());
            if (u != null && StringUtils.hasText(u.getUsername())) authorName = u.getUsername();
            if (u != null && StringUtils.hasText(u.getRole())) role = u.getRole();

            // 💡 统计点赞点踩数
            Long likeCount = reviewLikeDislikeMapper.selectCount(new QueryWrapper<com.movie.entity.ReviewLikeDislike>()
                    .eq("review_id", h.getId()).eq("type", 1));
            Long dislikeCount = reviewLikeDislikeMapper.selectCount(new QueryWrapper<com.movie.entity.ReviewLikeDislike>()
                    .eq("review_id", h.getId()).eq("type", 2));

            Integer userLikeType = 0;
            if (currentUserId != null) {
                com.movie.entity.ReviewLikeDislike l = reviewLikeDislikeMapper.selectOne(
                        new QueryWrapper<com.movie.entity.ReviewLikeDislike>()
                                .eq("review_id", h.getId()).eq("user_id", currentUserId).last("limit 1"));
                if (l != null) {
                    userLikeType = l.getType();
                }
            }

            MovieReviewDto dto = new MovieReviewDto(h.getId(), authorName, h.getRating(), h.getComment(),
                    h.getWatchTime(), role, UserRoles.isFilmProfessional(role),
                    h.getParentId(), h.getReplyToUsername(), new ArrayList<>());

            dto.setLikeCount(likeCount.intValue());
            dto.setDislikeCount(dislikeCount.intValue());
            dto.setUserLikeType(userLikeType);
            allDtos.add(dto);
        }

        // 2. 核心算法：组装“楼中楼”树形结构 (O(N) 时间复杂度)
        List<MovieReviewDto> roots = new ArrayList<>(); // 存放主评论
        // 用一个 Map 把父 ID 相同的子评论归类在一起
        Map<Long, List<MovieReviewDto>> childrenMap = new HashMap<>();

        for (MovieReviewDto dto : allDtos) {
            if (dto.getParentId() == null) {
                // 没有 parentId，说明是主评论
                roots.add(dto);
            } else {
                // 有 parentId，说明是回复，放入对应的 Map 集合中
                childrenMap.computeIfAbsent(dto.getParentId(), k -> new ArrayList<>()).add(dto);
            }
        }

        // 3. 把整理好的子评论，塞回对应的主评论里（倒序，让最新的回复在最上面）
        for (MovieReviewDto root : roots) {
            List<MovieReviewDto> replies = childrenMap.getOrDefault(root.getId(), new ArrayList<>());
            replies.sort((a, b) -> b.getWatchTime().compareTo(a.getWatchTime()));
            root.setReplies(replies);
        }

        // 主评论倒序（最新发表的在最上面）
        roots.sort((a, b) -> b.getWatchTime().compareTo(a.getWatchTime()));
        return roots;
    }

    public void addReview(Long movieId, Long userId, MovieReviewRequest req) {
        if (userId == null) throw new IllegalStateException("未登录");
        String comment = req.getComment() != null ? req.getComment().trim() : "";
        if (!StringUtils.hasText(comment) && req.getRating() == null) {
            throw new IllegalArgumentException("请填写内容");
        }

        UserHistory h = new UserHistory();
        h.setUserId(userId);
        h.setMovieId(movieId);
        h.setRating(req.getRating()); // 子评论这里通常为 null
        h.setComment(StringUtils.hasText(comment) ? comment : null);
        h.setWatchTime(LocalDateTime.now());

        // 💡 记录楼中楼关联
        h.setParentId(req.getParentId());
        h.setReplyToUsername(req.getReplyToUsername());

        userHistoryMapper.insert(h);
    }
    // 💡 粘贴在这里：删除评论的核心逻辑
    public void deleteReview(Long reviewId, Long currentUserId, String currentRole) {
        // 1. 查出这条评论
        com.movie.entity.UserHistory history = userHistoryMapper.selectById(reviewId);
        if (history == null) return;

        // 2. 权限校验：如果当前登录的不是 ADMIN，并且这条评论也不是他自己发的，就拦截！
        if (!"ADMIN".equals(currentRole) && !history.getUserId().equals(currentUserId)) {
            throw new IllegalStateException("无权删除他人的评论");
        }

        // 3. 执行删除主评论
        userHistoryMapper.deleteById(reviewId);

        // 清理点赞、点踩；举报记录保留，用于影评人查看后续处理状态
        reviewLikeDislikeMapper.delete(new QueryWrapper<com.movie.entity.ReviewLikeDislike>().eq("review_id", reviewId));

        // 4. 顺带清理掉这条评论下的所有“楼中楼”回复（防止产生垃圾数据）
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<com.movie.entity.UserHistory> wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        wrapper.eq("parent_id", reviewId);

        // 💡 清理子回复的关联数据
        List<UserHistory> subReplies = userHistoryMapper.selectList(wrapper);
        for (UserHistory sh : subReplies) {
            reviewLikeDislikeMapper.delete(new QueryWrapper<com.movie.entity.ReviewLikeDislike>().eq("review_id", sh.getId()));
        }

        userHistoryMapper.delete(wrapper);
    }
}
