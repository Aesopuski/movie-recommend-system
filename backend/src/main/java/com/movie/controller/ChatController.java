package com.movie.controller;

import com.movie.service.DifyService;
import com.movie.service.RagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Autowired
    private DifyService difyService;

    @Autowired
    private RagService ragService;

    @GetMapping("/stream")
    public SseEmitter chatStream(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        // ❌ 删除了以前瞎编 UUID 的逻辑，直接原样传递 (第一次聊天时它是 null 或空串)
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
        // ❌ 删除了 UUID 逻辑
        return ragService.ragChatStream(message, sessionId);
    }

    @GetMapping("/rag")
    public SseEmitter ragChat(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        // ❌ 删除了 UUID 逻辑
        return ragService.ragChat(message, sessionId);
    }
}