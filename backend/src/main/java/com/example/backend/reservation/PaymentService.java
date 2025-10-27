package com.example.backend.reservation;

import java.time.LocalDate;
import java.util.Base64;
import java.util.Collections;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.example.backend.coupon.CouponService;
import com.example.backend.login.security.PrincipalDetails;
import com.example.backend.search.RoomAvailabilityService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.backend.sms.SmsService;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final RoomAvailabilityService roomAvailabilityService;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final CouponService couponService;
    private final SmsService smsService;

    @Value("${toss.secret-key}")
    private String tossSecretKey;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${image.local-path}")
    private String imageLocalPath;

    @Getter
    @RequiredArgsConstructor
    public static class CancellationResponse {
        private final CancellationResult result;
        private final Long amount;
    }

    public enum CancellationResult {
        SUCCESS, ALREADY_CANCELED, FAILED
    }

    // ✅ 결제 완료 처리
    @Transactional
    public PaymentResponseDTO completePayment(PaymentRequest request, PrincipalDetails principalDetails) {

        // 1️⃣ 주문번호로 예약 조회
        Reservation reservation = reservationRepository.findByOrderId(request.getOrderId())
                .orElseThrow(() -> new RuntimeException("해당 주문번호의 예약 정보를 찾을 수 없습니다."));

        // 2️⃣ 상태 검증 — '예약 중' 상태만 결제 가능
        if (!"예약 중".equals(reservation.getStatus())) {
            throw new IllegalStateException("이미 처리되었거나 유효하지 않은 예약 상태입니다. 현재 상태: " + reservation.getStatus());
        }

        // 3️⃣ 사용자 일치 검증 (로그인 사용자일 경우)
        if (principalDetails != null && reservation.getUser() != null) {
            if (!reservation.getUser().getId().equals(principalDetails.getUser().getId())) {
                throw new IllegalStateException("예약자 정보가 현재 로그인된 사용자와 일치하지 않습니다.");
            }
        }

        // 4️⃣ 결제 금액 재계산 (DB 기반)
        long expectedAmount = reservation.getRoom().getPrice()
                * reservation.getRoomCount()
                * (reservation.getCheckout().toEpochDay() - reservation.getCheckin().toEpochDay());

        expectedAmount += 5000;

        // 5️⃣ 쿠폰 할인 검증 (서버 기준으로 재확인)
        if (reservation.getUserCouponId() != null) {
            try {
                long discount = couponService.calculateDiscount(reservation.getUserCouponId(), expectedAmount);
                expectedAmount -= discount;
            } catch (Exception e) {
                System.err.println("[COUPON VALIDATION FAILED] 쿠폰 검증 실패: " + e.getMessage());
                // 쿠폰 무효일 경우 결제 진행을 차단
                throw new IllegalStateException("쿠폰이 유효하지 않습니다. 결제를 진행할 수 없습니다.");
            }
        }

        // 6️⃣ 프론트 금액 조작 방지 — 요청 금액과 재계산 금액 불일치 시 차단
        if (request.getAmount() != expectedAmount) {
            throw new IllegalStateException("request.getAmount() : " + request.getAmount() + ", expectedAmount : " + expectedAmount + ", " + "결제 금액이 서버 계산 금액과 일치하지 않습니다.");
        }

        // 7️⃣ Toss 결제 승인 검증 (실제 Toss 서버 호출)
        verifyPaymentWithToss(request.getPaymentKey(), request.getOrderId(), (int) expectedAmount);

        // 8️⃣ 쿠폰 사용 확정
        if (reservation.getUserCouponId() != null) {
            try {
                couponService.useCoupon(reservation.getUserCouponId());
                System.out.println("[COUPON USED] userCouponId=" + reservation.getUserCouponId());
            } catch (Exception e) {
                System.err.println("쿠폰 사용 처리 중 오류 발생: " + e.getMessage());
            }
        }

        // 9️⃣ 객실 재고 차감
        roomAvailabilityService.reserveRoom(
                reservation.getRoom().getRId(),
                reservation.getCheckin(),
                reservation.getCheckout(),
                reservation.getRoomCount()
        );

        // 🔟 결제 정보 저장
        Payment payment = Payment.builder()
                .reservation(reservation)
                .room(reservation.getRoom())
                .amount(expectedAmount)
                .paymentKey(request.getPaymentKey())
		.phone(request.getPhone())
                .payMethod("CARD")
                .status("SUCCESS")
                .build();

        Payment savedPayment = paymentRepository.save(payment);

        // 11️⃣ 예약 상태 변경
        reservation.setStatus("예약 완료");
        reservationRepository.save(reservation);

        // 12️⃣ SMS 알림 발송
        if (reservation.getUser() != null && reservation.getUser().getPhone() != null) {
            smsService.sendReservationDetailsSms(reservation.getUser().getPhone(), reservation);
        }

        System.out.println("[PAYMENT COMPLETED] orderId=" + request.getOrderId() + ", amount=" + expectedAmount);
        return new PaymentResponseDTO(savedPayment);
    }

    // ✅ 결제 승인 검증 (Toss API 호출)
    public void verifyPaymentWithToss(String paymentKey, String orderId, int amount) {
        String url = "https://api.tosspayments.com/v1/payments/confirm";

        HttpHeaders headers = new HttpHeaders();
        String encodedSecretKey = Base64.getEncoder().encodeToString((tossSecretKey + ":").getBytes());
        headers.set("Authorization", "Basic " + encodedSecretKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));

        String requestBody = String.format(
                "{\"paymentKey\":\"%s\",\"orderId\":\"%s\",\"amount\":%d}",
                paymentKey, orderId, amount
        );

        try {
            ResponseEntity<String> responseEntity = restTemplate.postForEntity(url, new HttpEntity<>(requestBody, headers), String.class);
            JsonNode root = objectMapper.readTree(responseEntity.getBody());

            // 결제 승인 상태 확인
            String status = root.path("status").asText();
            if (!"DONE".equals(status)) {
                throw new RuntimeException("결제 승인 실패 (상태: " + status + ")");
            }

            long approvedAmount = root.path("totalAmount").asLong();
            if (approvedAmount != amount) {
                throw new RuntimeException("Toss 승인 금액과 요청 금액이 일치하지 않습니다.");
            }

            System.out.println("[TOSS VERIFIED] orderId=" + orderId + ", amount=" + amount);

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Toss 결제 승인 과정에서 오류가 발생했습니다: " + e.getMessage());
        }
    }

    // ✅ 결제 취소 요청
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CancellationResponse requestTossPaymentCancel(String paymentKey, String reason) {
        String url = "https://api.tosspayments.com/v1/payments/" + paymentKey + "/cancel";
        HttpHeaders headers = new HttpHeaders();

        String encodedSecretKey = Base64.getEncoder().encodeToString((tossSecretKey + ":").getBytes());
        headers.set("Authorization", "Basic " + encodedSecretKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        String requestBody = String.format("{\"cancelReason\":\"%s\"}", reason);
        HttpEntity<String> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<String> responseEntity = restTemplate.postForEntity(url, entity, String.class);
            JsonNode root = objectMapper.readTree(responseEntity.getBody());
            long cancelAmount = root.path("cancels").get(0).path("cancelAmount").asLong();

            return new CancellationResponse(CancellationResult.SUCCESS, cancelAmount);

        } catch (HttpClientErrorException e) {
            String responseBody = e.getResponseBodyAsString();
            if (responseBody.contains("NOT_CANCELABLE_PAYMENT")) {
                return new CancellationResponse(CancellationResult.ALREADY_CANCELED, 0L);
            }
            return new CancellationResponse(CancellationResult.FAILED, 0L);
        } catch (Exception e) {
            return new CancellationResponse(CancellationResult.FAILED, 0L);
        }
    }

    // ✅ ReservationService에서 호출할 결제 취소 메서드
    @Transactional
    public CancellationResponse cancelPayment(Integer reservationId) {
        // 1️⃣ 예약 ID로 결제 정보 조회
        Payment payment = paymentRepository.findByReservationReId(reservationId)
                .orElseThrow(() -> new IllegalStateException("해당 예약에 대한 결제 정보를 찾을 수 없습니다."));

        // 2️⃣ 이미 취소된 결제인지 확인
        if ("CANCELED".equalsIgnoreCase(payment.getStatus())) {
            System.out.println("[PAYMENT] 이미 취소된 결제입니다. reservationId=" + reservationId);
            return new CancellationResponse(CancellationResult.ALREADY_CANCELED, payment.getAmount());
        }

        // 3️⃣ Toss API에 결제 취소 요청
        CancellationResponse response = requestTossPaymentCancel(payment.getPaymentKey(), "고객 요청에 의한 취소");

        // 4️⃣ Toss 응답 결과에 따라 DB 상태 변경
        if (response.getResult() == CancellationResult.SUCCESS) {
            payment.setStatus("CANCELED");
            paymentRepository.save(payment);
            System.out.println("[PAYMENT] 결제 취소 완료 - PaymentKey=" + payment.getPaymentKey());
        } else {
            System.err.println("[PAYMENT ERROR] 결제 취소 실패 - PaymentKey=" + payment.getPaymentKey());
        }

        return response;
    }   

    // ✅ 비회원 예약 조회
    public ReservationResponseDTO findReservationForGuest(String orderId, String phone) {
        return paymentRepository.findByReservation_OrderIdAndPhone(orderId, phone)
                .map(payment -> new ReservationResponseDTO(payment.getReservation(), baseUrl, imageLocalPath))
                .orElse(null);
    }

    // ✅ 관리자 월간 매출 합계
    public Long getCurrentMonthTotalSales() {
        LocalDate now = LocalDate.now();
        Long total = paymentRepository.findTotalAmountByYearAndMonth(now.getYear(), now.getMonthValue());
        return total != null ? total : 0L;
    }
}
