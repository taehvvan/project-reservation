package com.example.backend.login;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;  // 최대 허용 실패 횟수
    private static final long TTL_MILLIS = 15 * 60 * 1000; // 15분 TTL

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    private static class Attempt {
        int count;
        long lastAttemptTime;

        Attempt(int count, long lastAttemptTime) {
            this.count = count;
            this.lastAttemptTime = lastAttemptTime;
        }
    }

    // 실패 카운트 증가
    public void recordFailure(String email) {
        Attempt attempt = attempts.getOrDefault(email, new Attempt(0, Instant.now().toEpochMilli()));
        attempt.count++;
        attempt.lastAttemptTime = Instant.now().toEpochMilli();
        attempts.put(email, attempt);
    }

    // 실패 횟수 조회
    public int getFailCount(String email) {
        cleanUpExpired(email);
        return attempts.getOrDefault(email, new Attempt(0, 0)).count;
    }

    // 실패 카운트 초기화
    public void resetFailures(String email) {
        attempts.remove(email);
    }

    // reCAPTCHA 필요 여부
    public boolean isRecaptchaRequired(String email) {
        return getFailCount(email) >= 3;
    }

    // 계정 잠금 여부
    public boolean isLocked(String email) {
        return getFailCount(email) >= MAX_ATTEMPTS;
    }

    // TTL 만료된 시도 제거
    private void cleanUpExpired(String email) {
        Attempt attempt = attempts.get(email);
        if (attempt != null && (Instant.now().toEpochMilli() - attempt.lastAttemptTime) > TTL_MILLIS) {
            attempts.remove(email);
        }
    }
}
