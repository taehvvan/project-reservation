package com.example.backend.reservation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * ✅ 결제 승인(위조 방지) 전용 요청 DTO
 * 클라이언트가 서버로 전달해야 하는 최소 필드만 유지.
 * 나머지(유저, 객실, 쿠폰 등)는 서버에서 orderId로 조회/검증한다.
 */
@Getter
@NoArgsConstructor
@ToString(exclude = {"paymentKey"}) // 민감정보 로그 노출 방지
@JsonIgnoreProperties(ignoreUnknown = true) // 불필요 필드 들어와도 무시
public class PaymentRequest {

    /** 토스 결제키 (필수) */
    @NotBlank(message = "paymentKey는 필수입니다.")
    private String paymentKey;

    /** 서버가 생성한 주문번호 (필수) */
    @NotBlank(message = "orderId는 필수입니다.")
    private String orderId;

    /** 결제 금액 (필수, 양수) — 서버 DB 금액과 일치해야 승인 */
    @Positive(message = "amount는 0보다 커야 합니다.")
    private int amount;

    private String phone;

    /**
     * (선택) 비회원 예약 확인용 전화번호
     * - 결제 승인 로직에는 사용하지 않고,
     *   결제 성공 후 비회원 본인조회 기능 등에만 활용.
     * - 필요 없으면 필드 자체를 제거해도 됨.
     */
    // @Pattern(regexp="^010\\d{8}$", message="휴대폰 번호 형식이 올바르지 않습니다.")
    // private String phone;
}
