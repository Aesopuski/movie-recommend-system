package com.movie.controller;

import com.movie.service.DifyService;
import com.movie.service.RagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }
        return difyService.chatStream(message, sessionId);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "ok");
        result.put("message", "Chat service is running");
        return result;
    }

    /**
     * Dynamic RAG Architecture Endpoint
     * Uses real-time vector search from Milvus + LLM recommendation
     */
    @GetMapping("/rag/stream")
    public SseEmitter ragChatStream(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }
        return ragService.ragChatStream(message, sessionId);
    }

    @GetMapping("/rag")
    public SseEmitter ragChat(
            @RequestParam String message,
            @RequestParam(required = false) String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }
        return ragService.ragChat(message, sessionId);
    }
}