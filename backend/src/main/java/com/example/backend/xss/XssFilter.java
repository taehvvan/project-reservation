package com.example.backend.xss;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(1)
@WebFilter(urlPatterns = "/*")
public class XssFilter implements Filter {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;

        // 1️⃣ 파라미터/헤더용 Wrapper
        XssRequestWrapper wrappedRequest = new XssRequestWrapper(request);

        // 2️⃣ JSON Body 캐싱
        CachedBodyHttpServletRequest cachedRequest = new CachedBodyHttpServletRequest(wrappedRequest);

        // 3️⃣ JSON Body일 때만 정화 시도
        String contentType = cachedRequest.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("application/json")) {
            String rawBody = cachedRequest.getCachedBodyString();

            if (rawBody != null && !rawBody.isBlank()) {
                try {
                    JsonNode root = objectMapper.readTree(rawBody);
                    sanitizeNode(root);
                    String cleanedBody = objectMapper.writeValueAsString(root);

                    // ✅ 바디 업데이트
                    cachedRequest.updateCachedBody(cleanedBody.getBytes(cachedRequest.getCharacterEncoding()));
                } catch (Exception e) {
                    // JSON 파싱 실패 시 원본 그대로 사용 (로그인 같은 경우 깨지지 않게)
                    cachedRequest.updateCachedBody(rawBody.getBytes(cachedRequest.getCharacterEncoding()));
                }
            }
        }

        chain.doFilter(cachedRequest, res);
    }

    private void sanitizeNode(JsonNode node) {
        if (node.isObject()) {
            node.fieldNames().forEachRemaining(field -> {
                JsonNode child = node.get(field);
                if (child.isTextual()) {
                    // ✨ 문자열 필드만 정화
                    String cleaned = Jsoup.clean(child.asText(), Safelist.none());
                    ((com.fasterxml.jackson.databind.node.ObjectNode) node).put(field, cleaned);
                } else {
                    sanitizeNode(child);
                }
            });
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                JsonNode child = node.get(i);
                if (child.isTextual()) {
                    String cleaned = Jsoup.clean(child.asText(), Safelist.none());
                    ((com.fasterxml.jackson.databind.node.ArrayNode) node)
                            .set(i, objectMapper.getNodeFactory().textNode(cleaned));
                } else {
                    sanitizeNode(child);
                }
            }
        }
    }
}