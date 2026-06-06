package com.example.backend.websocket;

import com.example.backend.security.JwtTokenService;
import com.example.backend.user.ExamUser;
import com.example.backend.user.Role;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ExamWebSocketHandler examWebSocketHandler;
    private final JwtTokenService jwtTokenService;

    @Value("${app.cors.allowed-origins:*}")
    private String corsOrigins;

    public WebSocketConfig(ExamWebSocketHandler examWebSocketHandler, JwtTokenService jwtTokenService) {
        this.examWebSocketHandler = examWebSocketHandler;
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(examWebSocketHandler, "/ws")
                .setAllowedOriginPatterns(corsOrigins)
                .addInterceptors(new ExamHandshakeInterceptor(jwtTokenService))
                .withSockJS();
    }

    public static class ExamHandshakeInterceptor implements HandshakeInterceptor {

        private final JwtTokenService jwtTokenService;

        public ExamHandshakeInterceptor(JwtTokenService jwtTokenService) {
            this.jwtTokenService = jwtTokenService;
        }

        @Override
        public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                       WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {
            if (request instanceof ServletServerHttpRequest servletRequest) {
                String token = servletRequest.getServletRequest().getParameter("token");
                if (token == null || token.isBlank()) {
                    return false;
                }
                try {
                    Claims claims = jwtTokenService.parseClaims(token);
                    Long userId = claims.get("uid", Long.class);
                    String username = claims.getSubject();
                    String roleStr = claims.get("role", String.class);
                    if (userId == null || username == null) {
                        return false;
                    }
                    attributes.put("userId", userId);
                    attributes.put("username", username);
                    attributes.put("role", roleStr);
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Exception exception) {
        }
    }
}
