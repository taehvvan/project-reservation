package com.example.backend.reservation;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * ✅ [요청 DTO] 프론트 → 서버
 * 사용자가 예약을 시도할 때 필요한 정보만 담습니다.
 * 결제 금액은 서버에서 재계산하므로 포함하지 않습니다.
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = {"phone"}) // 민감정보는 로깅 제외
public class ReservationRequest {

    @NotNull(message = "객실 ID(rId)는 필수입니다.")
    @JsonProperty("rId") // ✅ 추가
    private Integer rId;

    @NotNull(message = "호텔 ID(hId)는 필수입니다.")
    @JsonProperty("hId") // ✅ 추가
    private Long hId;

    // 로그인 사용자면 서버에서 자동 주입
    private Integer uId;

    @NotNull(message = "체크인 날짜는 필수입니다.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkin;

    @NotNull(message = "체크아웃 날짜는 필수입니다.")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkout;

    @Min(value = 1, message = "투숙 인원은 1명 이상이어야 합니다.")
    @Max(value = 20, message = "투숙 인원은 20명 이하여야 합니다.")
    private int people;

    @Min(value = 1, message = "객실 수는 1개 이상이어야 합니다.")
    @Max(value = 5, message = "객실 수는 5개 이하여야 합니다.")
    private int roomCount;

    // ✅ price 필드 삭제됨 — 서버에서 금액 재계산

    // ✅ 비회원 예약 시 필수 입력
    @Pattern(regexp = "^010\\d{8}$", message = "휴대폰 번호는 010으로 시작하는 11자리여야 합니다.")
    private String phone;

    // ✅ 필수 약관 동의 확인
    private boolean termsAgreed;

    // ✅ 선택 쿠폰 (있을 경우)
    private Long userCouponId;
}