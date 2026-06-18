package com.movie.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.entity.UserFavorite;
import com.movie.entity.UserHistory;
import com.movie.entity.User;
import com.movie.mapper.UserFavoriteMapper;
import com.movie.mapper.UserHistoryMapper;
import com.movie.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.movie.entity.Movie;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import java.util.*;
import java.util.stream.Collectors;
@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired private UserService userService;
    @Autowired private UserFavoriteMapper favoriteMapper;
    @Autowired private UserHistoryMapper historyMapper;
    @Autowired private com.movie.mapper.MovieMapper movieMapper;

    // 点击“收藏”或“取消收藏”
    @PostMapping("/favorite/{movieId}")
    public Map<String, Object> toggleFavorite(@PathVariable Long movieId, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());

        QueryWrapper<UserFavorite> w = new QueryWrapper<>();
        w.eq("user_id", user.getId()).eq("movie_id", movieId);
        if (favoriteMapper.selectCount(w) > 0) {
            favoriteMapper.delete(w);
            res.put("status", false); // 返回 false，前端按钮变暗
            res.put("message", "已取消收藏");
        } else {
            UserFavorite f = new UserFavorite();
            f.setUserId(user.getId()); f.setMovieId(movieId); f.setCreateTime(LocalDateTime.now());
            favoriteMapper.insert(f);
            res.put("status", true); // 返回 true，前端按钮变亮
            res.put("message", "收藏成功！");
        }
        res.put("success", true);
        return res;
    }

    // 点击“我看过”
    // 点击“我看过” (升级版：带防重复检查)
    @PostMapping("/history/{movieId}")
    public Map<String, Object> toggleHistory(@PathVariable Long movieId, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());

        QueryWrapper<UserHistory> w = new QueryWrapper<>();
        w.eq("user_id", user.getId()).eq("movie_id", movieId);
        UserHistory existing = historyMapper.selectOne(w.last("limit 1"));

        if (existing != null) {
            // 如果只有“看过”记录，没有评论，也没有标记不喜欢，才直接删除整行
            if ((existing.getComment() == null || existing.getComment().isEmpty())
                    && (existing.getIsDislike() == null || existing.getIsDislike() == 0)) {
                historyMapper.deleteById(existing.getId());
                res.put("status", false);
                res.put("message", "已取消'我看过'");
            } else {
                res.put("status", true);
                res.put("message", "该电影包含您的评论或排雷记录，无法直接取消");
            }
        } else {
            // 没有记录，插入新记录
            UserHistory h = new UserHistory();
            h.setUserId(user.getId()); h.setMovieId(movieId); h.setWatchTime(LocalDateTime.now());
            historyMapper.insert(h);
            res.put("status", true);
            res.put("message", "已记录为看过！");
        }
        res.put("success", true);
        return res;
    }
    // 获取我的收藏
    @GetMapping("/favorites")
    public List<Movie> getMyFavorites(Authentication auth) {
        if (auth == null) return new ArrayList<>();
        User user = userService.getUserByUsername(auth.getName());

        List<UserFavorite> favs = favoriteMapper.selectList(new QueryWrapper<UserFavorite>().eq("user_id", user.getId()));
        if (favs.isEmpty()) return new ArrayList<>();

        List<Long> ids = favs.stream().map(UserFavorite::getMovieId).collect(Collectors.toList());
        return movieMapper.selectBatchIds(ids);
    }

    // 获取观影历史（去重版）
    @GetMapping("/history")
    public List<Movie> getMyHistory(Authentication auth) {
        if (auth == null) return new ArrayList<>();
        User user = userService.getUserByUsername(auth.getName());

        // 💡 优化：先查出该用户所有看过的 ID，在 Java 里去重，比 SQL 的 groupBy 更稳
        List<UserHistory> histories = historyMapper.selectList(new QueryWrapper<UserHistory>().eq("user_id", user.getId()));
        if (histories.isEmpty()) return new ArrayList<>();

        List<Long> ids = histories.stream()
                .map(UserHistory::getMovieId)
                .distinct() // 核心：去重
                .collect(Collectors.toList());
        return movieMapper.selectBatchIds(ids);
    }
    // 💡 获取我发表过的所有评论
    @GetMapping("/reviews")
    public List<Map<String, Object>> getMyReviews(Authentication auth) {
        if (auth == null) return new ArrayList<>();
        User user = userService.getUserByUsername(auth.getName());

        // 查出该用户所有填了评论的记录
        List<UserHistory> histories = historyMapper.selectList(new QueryWrapper<UserHistory>()
                .eq("user_id", user.getId())
                .isNotNull("comment")
                .orderByDesc("watch_time"));

        List<Map<String, Object>> result = new ArrayList<>();
        for (UserHistory h : histories) {
            Movie m = movieMapper.selectById(h.getMovieId());
            Map<String, Object> map = new HashMap<>();
            map.put("movieTitle", m != null ? m.getTitle() : "未知电影");
            map.put("movieId", h.getMovieId());
            map.put("comment", h.getComment());
            map.put("rating", h.getRating());
            map.put("watchTime", h.getWatchTime());
            result.add(map);
        }
        return result;
    }

    @GetMapping("/profile")
    public Map<String, Object> getProfile(Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false);
            res.put("message", "请先登录");
            return res;
        }

        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false);
            res.put("message", "用户不存在");
            return res;
        }

        res.put("success", true);
        res.put("data", buildProfileData(user));
        return res;
    }

    // 修改个人信息（支持论坛资料、联系方式和推荐偏好）
    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, String> data, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false);
            res.put("message", "请先登录");
            return res;
        }

        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false);
            res.put("message", "用户不存在");
            return res;
        }

        boolean updated = false;
        if (data.containsKey("nickname")) {
            String nickname = clean(data.get("nickname"));
            user.setNickname(nickname == null ? user.getUsername() : nickname);
            updated = true;
        }
        if (data.containsKey("email")) {
            user.setEmail(clean(data.get("email")));
            updated = true;
        }
        if (data.containsKey("avatar")) {
            user.setAvatar(clean(data.get("avatar")));
            updated = true;
        }
        if (data.containsKey("gender")) {
            user.setGender(clean(data.get("gender")));
            updated = true;
        }
        if (data.containsKey("birthday")) {
            String birthday = clean(data.get("birthday"));
            try {
                user.setBirthday(birthday == null ? null : LocalDate.parse(birthday));
            } catch (Exception e) {
                res.put("success", false);
                res.put("message", "生日格式不正确");
                return res;
            }
            updated = true;
        }
        if (data.containsKey("phone")) {
            user.setPhone(clean(data.get("phone")));
            updated = true;
        }
        if (data.containsKey("location")) {
            user.setLocation(clean(data.get("location")));
            updated = true;
        }
        if (data.containsKey("occupation")) {
            user.setOccupation(clean(data.get("occupation")));
            updated = true;
        }
        if (data.containsKey("website")) {
            user.setWebsite(clean(data.get("website")));
            updated = true;
        }
        if (data.containsKey("signature")) {
            user.setSignature(clean(data.get("signature")));
            updated = true;
        }
        if (data.containsKey("bio")) {
            user.setBio(clean(data.get("bio")));
            updated = true;
        }
        if (data.containsKey("preferenceTags")) {
            user.setPreferenceTags(clean(data.get("preferenceTags")));
            updated = true;
        }

        if (updated) {
            userService.updateById(user); // 保存进数据库
        }

        res.put("success", true);
        res.put("message", "个人信息已保存");
        res.put("data", buildProfileData(user));
        return res;
    }

    @PostMapping("/dislike/{movieId}")
    public Map<String, Object> toggleDislike(@PathVariable Long movieId, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); return res;
        }
        User user = userService.getUserByUsername(auth.getName());

        QueryWrapper<UserHistory> w = new QueryWrapper<>();
        w.eq("user_id", user.getId()).eq("movie_id", movieId);
        UserHistory existing = historyMapper.selectOne(w.last("limit 1"));

        if (existing != null) {
            // 如果以前标记过不喜欢，现在再点一下就是取消
            if (existing.getIsDislike() != null && existing.getIsDislike() == 1) {
                existing.setIsDislike(0);
                historyMapper.updateById(existing);
                res.put("status", false); // 按钮变暗
                res.put("message", "已移出黑名单");
            } else {
                // 如果以前只是看过/评论过，现在追加不喜欢标记
                existing.setIsDislike(1);
                historyMapper.updateById(existing);
                res.put("status", true); // 按钮变亮
                res.put("message", "已加入黑名单，AI将避开此类推荐");
            }
        } else {
            // 如果连看都没看过，直接新建一条不喜欢记录
            UserHistory h = new UserHistory();
            h.setUserId(user.getId()); h.setMovieId(movieId); h.setIsDislike(1); h.setWatchTime(LocalDateTime.now());
            historyMapper.insert(h);
            res.put("status", true); // 按钮变亮
            res.put("message", "已加入黑名单，AI将避开此类推荐");
        }
        res.put("success", true);
        return res;
    }

    @GetMapping("/blacklist")
    public List<Movie> getMyBlacklist(Authentication auth) {
        if (auth == null) return new ArrayList<>();
        User user = userService.getUserByUsername(auth.getName());

        List<UserHistory> dislikes = historyMapper.selectList(new QueryWrapper<UserHistory>()
                .eq("user_id", user.getId())
                .eq("is_dislike", 1));

        if (dislikes.isEmpty()) return new ArrayList<>();
        List<Long> ids = dislikes.stream().map(UserHistory::getMovieId).distinct().collect(Collectors.toList());
        return movieMapper.selectBatchIds(ids);
    }

    // 💡 申请认证影评人
    @PostMapping("/apply-critic")
    public Map<String, Object> applyCritic(@RequestBody Map<String, String> data, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false); res.put("message", "用户不存在"); return res;
        }
        if ("PROFESSIONAL".equals(user.getRole())) {
            res.put("success", false); res.put("message", "您已经是认证影评人了"); return res;
        }
        String reason = data.getOrDefault("reason", "");
        user.setCriticStatus(1); // 1: 待审核
        user.setCriticApplyReason(reason);
        userService.updateById(user);

        res.put("success", true);
        res.put("message", "申请已提交，等待管理员审核");
        return res;
    }

    // 💡 获取我的影评人认证状态
    @GetMapping("/critic-status")
    public Map<String, Object> getCriticStatus(Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User user = userService.getUserByUsername(auth.getName());
        if (user == null) {
            res.put("success", false); res.put("message", "用户不存在"); return res;
        }
        res.put("success", true);
        res.put("criticStatus", user.getCriticStatus() == null ? 0 : user.getCriticStatus());
        res.put("criticApplyReason", user.getCriticApplyReason());
        res.put("role", user.getRole());
        return res;
    }

    // 💡 管理员：列出所有待审核的影评人申请
    @GetMapping("/admin/critic-applications")
    public Map<String, Object> getCriticApplications(Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User admin = userService.getUserByUsername(auth.getName());
        if (admin == null || !"ADMIN".equals(admin.getRole())) {
            res.put("success", false); res.put("message", "无权访问，仅限管理员"); return res;
        }

        List<User> list = userService.list(new QueryWrapper<User>().eq("critic_status", 1));
        res.put("success", true);
        res.put("data", list);
        return res;
    }

    // 💡 管理员：审核用户的影评人认证申请
    @PostMapping("/admin/critic-applications/{userId}/review")
    public Map<String, Object> reviewCriticApplication(@PathVariable Long userId, @RequestBody Map<String, String> data, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User admin = userService.getUserByUsername(auth.getName());
        if (admin == null || !"ADMIN".equals(admin.getRole())) {
            res.put("success", false); res.put("message", "无权操作，仅限管理员"); return res;
        }

        User user = userService.getById(userId);
        if (user == null) {
            res.put("success", false); res.put("message", "申请用户不存在"); return res;
        }

        String action = data.get("action"); // "approve" or "reject"
        if ("approve".equalsIgnoreCase(action)) {
            user.setCriticStatus(2); // 2: 审核通过
            user.setRole("PROFESSIONAL"); // 变更为认证影评人
            userService.updateById(user);
            res.put("message", "审核已通过，用户已成功认证为影评人！");
        } else if ("reject".equalsIgnoreCase(action)) {
            user.setCriticStatus(3); // 3: 审核拒绝
            userService.updateById(user);
            res.put("message", "审核已拒绝");
        } else {
            res.put("success", false);
            res.put("message", "未知操作");
            return res;
        }

        res.put("success", true);
        return res;
    }

    // 💡 管理员：获取某个待审核用户的所有评论
    @GetMapping("/admin/users/{userId}/reviews")
    public Map<String, Object> getUserReviewsForAdmin(@PathVariable Long userId, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false); res.put("message", "请先登录"); return res;
        }
        User admin = userService.getUserByUsername(auth.getName());
        if (admin == null || !"ADMIN".equals(admin.getRole())) {
            res.put("success", false); res.put("message", "无权访问，仅限管理员"); return res;
        }

        List<UserHistory> histories = historyMapper.selectList(new QueryWrapper<UserHistory>()
                .eq("user_id", userId)
                .isNotNull("comment")
                .orderByDesc("watch_time"));

        List<Map<String, Object>> result = new ArrayList<>();
        for (UserHistory h : histories) {
            Movie m = movieMapper.selectById(h.getMovieId());
            Map<String, Object> map = new HashMap<>();
            map.put("movieTitle", m != null ? m.getTitle() : "未知电影");
            map.put("movieId", h.getMovieId());
            map.put("comment", h.getComment());
            map.put("rating", h.getRating());
            map.put("watchTime", h.getWatchTime());
            result.add(map);
        }
        res.put("success", true);
        res.put("data", result);
        return res;
    }

    private Map<String, Object> buildProfileData(User user) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("nickname", user.getNickname());
        data.put("role", user.getRole());
        data.put("email", user.getEmail());
        data.put("avatar", user.getAvatar());
        data.put("gender", user.getGender());
        data.put("birthday", user.getBirthday());
        data.put("phone", user.getPhone());
        data.put("location", user.getLocation());
        data.put("occupation", user.getOccupation());
        data.put("website", user.getWebsite());
        data.put("signature", user.getSignature());
        data.put("bio", user.getBio());
        data.put("preferenceTags", user.getPreferenceTags());
        data.put("criticStatus", user.getCriticStatus() == null ? 0 : user.getCriticStatus());
        data.put("criticApplyReason", user.getCriticApplyReason());
        data.put("createTime", user.getCreateTime());
        data.put("updateTime", user.getUpdateTime());
        data.put("lastLoginTime", user.getLastLoginTime());
        data.put("favoriteCount", favoriteMapper.selectCount(new QueryWrapper<UserFavorite>().eq("user_id", user.getId())));
        data.put("historyCount", historyMapper.selectCount(new QueryWrapper<UserHistory>().eq("user_id", user.getId())));
        data.put("reviewCount", historyMapper.selectCount(new QueryWrapper<UserHistory>()
                .eq("user_id", user.getId())
                .isNotNull("comment")
                .ne("comment", "")));
        data.put("blacklistCount", historyMapper.selectCount(new QueryWrapper<UserHistory>()
                .eq("user_id", user.getId())
                .eq("is_dislike", 1)));
        return data;
    }

    private String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
