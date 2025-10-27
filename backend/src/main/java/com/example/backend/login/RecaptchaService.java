package com.example.backend.login;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class RecaptchaService {

    @Value("${recaptcha.secret}")
    private String secretKey;

    private static final String VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";

    public boolean verify(String token) {
        if (token == null || token.isEmpty()) {
            System.out.println("⚠️ reCAPTCHA token이 비어 있음");
            return false;
        }

        try {
            RestTemplate restTemplate = new RestTemplate();

            // ✅ 올바른 Form 형식 전송
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            String body = "secret=" + secretKey + "&response=" + token;

            HttpEntity<String> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(
                    VERIFY_URL,
                    HttpMethod.POST,
                    request,
                    Map.class);

            Map<String, Object> result = response.getBody();

            System.out.println("🧩 reCAPTCHA verify response: " + result);

            boolean success = result != null && Boolean.TRUE.equals(result.get("success"));

            if (!success && result != null && result.containsKey("error-codes")) {
                System.out.println("⚠️ reCAPTCHA 인증 실패 - error-codes: " + result.get("error-codes"));
            }

            return success;

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}