package com.example.backend.login;

import com.example.backend.login.dto.LoginRequest;
import com.example.backend.login.dto.TokenResponse;
import com.example.backend.login.security.PrincipalDetails;
import com.example.backend.login.security.PrincipalDetailsService;
import com.example.backend.login.security.jwt.JwtTokenProvider;
import com.example.backend.login.security.jwt.LoginDTO;
import com.example.backend.register.UserEntity;
import com.example.backend.register.UserRepository;
import com.example.backend.register.UserService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;
    private final UserService userService;
    private final PrincipalDetailsService principalDetailsService;
    private final RecaptchaService recaptchaService;
    private final LoginAttemptService loginAttemptService; // ✅ Redis 기반 실패 관리

    @Autowired
    public LoginController(
            @Lazy AuthenticationManager authenticationManager,
            JwtTokenProvider jwtTokenProvider,
            UserRepository userRepository,
            UserService userService,
            PrincipalDetailsService principalDetailsService,
            PasswordEncoder passwordEncoder,
            RecaptchaService recaptchaService,
            LoginAttemptService loginAttemptService) {
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
        this.userRepository = userRepository;
        this.userService = userService;
        this.principalDetailsService = principalDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.recaptchaService = recaptchaService;
        this.loginAttemptService = loginAttemptService;
    }

    // ========================================
    // ✅ 로그인 API
    // ========================================
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        String email = loginRequest.getEmail();
        String token = loginRequest.getRecaptchaToken();

        // 0️⃣: Redis 기준으로 CAPTCHA 필요 여부 확인
        boolean recaptchaRequired = loginAttemptService.isRecaptchaRequired(email);
        if (recaptchaRequired) {
            if (token == null || token.isBlank()) {
                System.out.println("⚠️ reCAPTCHA 누락 (필수)");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }
            boolean verified = recaptchaService.verify(token);
            if (!verified) {
                System.out.println("⚠️ reCAPTCHA 인증 실패");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
            }
        }

        // 1️⃣: 이메일 기반 사용자 조회
        UserDetails userDetails;
        try {
            userDetails = principalDetailsService.loadUserByUsername(email);
        } catch (Exception e) {
            // 존재하지 않는 이메일도 실패 카운트 증가
            loginAttemptService.recordFailure(email);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // 2️⃣: 비밀번호 검증
        if (!passwordEncoder.matches(loginRequest.getPassword(), userDetails.getPassword())) {
            loginAttemptService.recordFailure(email);
            throw new BadCredentialsException("비밀번호가 일치하지 않습니다.");
        }

        // 3️⃣: 로그인 성공 → 실패 카운트 초기화
        loginAttemptService.resetFailures(email);

        // 4️⃣: SecurityContext 설정
        PrincipalDetails principalDetails = (PrincipalDetails) userDetails;
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principalDetails, null, principalDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);

        // 5️⃣: JWT 발급
        String accessToken = jwtTokenProvider.generateAccessToken(authentication);
        String refreshToken = jwtTokenProvider.generateRefreshToken(authentication);

        // 6️⃣: RefreshToken 저장
        UserEntity user = principalDetails.getUser();
        userService.saveRefreshToken(user, refreshToken);

        // 7️⃣: 토큰 응답
        return ResponseEntity.ok(new TokenResponse(
                "Bearer",
                accessToken,
                refreshToken,
                jwtTokenProvider.getAccessTokenExpirationInMilliSeconds()));
    }

    // ========================================
    // ✅ reCAPTCHA 필요 여부 조회 API (프론트에서 호출)
    // ========================================
    @GetMapping("/recaptcha-needed")
    public Map<String, Object> checkRecaptcha(@RequestParam String email) {
        boolean required = loginAttemptService.isRecaptchaRequired(email);
        Map<String, Object> result = new HashMap<>();
        result.put("recaptchaRequired", required);
        result.put("failCount", loginAttemptService.getFailCount(email));
        return result;
    }

    // ========================================
    // ✅ 로그인 사용자 정보 조회 (/api/auth/me)
    // ========================================
    @GetMapping("/me")
    public ResponseEntity<LoginDTO> getCurrentUser(@RequestHeader("Authorization") String tokenHeader) {
        String token = tokenHeader.replace("Bearer ", "");
        String email = jwtTokenProvider.getUsernameFromToken(token);

        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("사용자를 찾을 수 없습니다."));
        LoginDTO dto = new LoginDTO(user.getId(), user.getName(), user.getEmail(), user.getRole());

        return ResponseEntity.ok(dto);
    }

    // ========================================
    // ✅ 토큰 재발급 API
    // ========================================
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refreshToken(@RequestBody Map<String, String> request) {
        String refreshToken = request.get("refreshToken");

        if (!jwtTokenProvider.validateToken(refreshToken)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String email = jwtTokenProvider.getUsernameFromToken(refreshToken);
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("이메일을 찾을 수 없습니다."));

        UserDetails userDetails = principalDetailsService.loadUserByUsername(email);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities());

        String newAccessToken = jwtTokenProvider.generateAccessToken(authentication);

        TokenResponse tokenResponse = new TokenResponse(
                "Bearer",
                newAccessToken,
                refreshToken,
                jwtTokenProvider.getAccessTokenExpirationInMilliSeconds());

        return ResponseEntity.ok(tokenResponse);
    }
}
