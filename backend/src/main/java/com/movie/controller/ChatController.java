package com.movie.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.movie.entity.ChatHistory;
import com.movie.entity.User;
import com.movie.mapper.ChatHistoryMapper;
import com.movie.service.DifyService;
import com.movie.service.RagService;
import com.movie.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired private DifyService difyService;
    @Autowired private RagService ragService;
    @Autowired private ChatHistoryMapper chatHistoryMapper;
    @Autowired private UserService userService;

    @GetMapping("/stream")
    public SseEmitter chatStream(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        return difyService.chatStream(message, sessionId);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "ok");
        result.put("message", "Chat service is running");
        return result;
    }

    @GetMapping("/rag/stream")
    public SseEmitter ragChatStream(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        return ragService.ragChatStream(message, sessionId);
    }

    @GetMapping("/rag")
    public SseEmitter ragChat(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        return ragService.ragChat(message, sessionId);
    }

    // ==========================================
    // 💡 修复 1：完美恢复记忆接口
    // ==========================================
    @GetMapping("/history")
    public Map<String, Object> getHistory(Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) return res;
        User user = userService.getUserByUsername(auth.getName());

        // 💡 核心修复：倒序查最新 50 条，确保拿到的是离现在最近的聊天记录！
        List<ChatHistory> list = chatHistoryMapper.selectList(new QueryWrapper<ChatHistory>()
                .eq("user_id", user.getId())
                .orderByDesc("create_time")
                .last("limit 50"));

        // 💡 因为是倒序查的，为了前端展示正常（旧在上新在下），需要在 Java 里反转一下列表
        Collections.reverse(list);

        res.put("messages", list);

        // 提取最后一条记录（也就是最新的一条）的 sessionId 还给前端
        String lastSessionId = list.isEmpty() ? "" : list.get(list.size() - 1).getConversationId();
        res.put("sessionId", lastSessionId != null ? lastSessionId : "");

        return res;
    }

    // ==========================================
    // 💡 修复 2：强力异常捕捉保存接口
    // ==========================================
    @PostMapping("/save")
    public Map<String, Object> saveMessage(@RequestBody Map<String, String> data, Authentication auth) {
        Map<String, Object> res = new HashMap<>();
        if (auth == null || auth.getName() == null) {
            res.put("success", false);
            return res;
        }

        try {
            User user = userService.getUserByUsername(auth.getName());

            ChatHistory history = new ChatHistory();
            history.setUserId(user.getId());
            history.setMessage(data.get("message"));
            history.setRole(data.get("role"));
            history.setConversationId(data.get("conversationId"));
            history.setCreateTime(LocalDateTime.now());

            chatHistoryMapper.insert(history);

            res.put("success", true);
        } catch (Exception e) {
            // 💡 核心修复：如果存不进去，这里会把原因直接拍在后端的控制台上！
            System.err.println("❌ 聊天保存失败，原因：" + e.getMessage());
            e.printStackTrace();
            res.put("success", false);
        }
        return res;
    }
}