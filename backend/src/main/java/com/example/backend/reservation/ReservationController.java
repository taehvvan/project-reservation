package com.example.backend.reservation;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import com.example.backend.login.security.PrincipalDetails;

import java.util.List;
import java.util.Map;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping("/prepare")
    public ResponseEntity<?> prepareReservation(
            @Valid @RequestBody ReservationRequest request,
            @AuthenticationPrincipal PrincipalDetails principal) {

        log.info("[ReservationController] 예약 요청 수신: rId={}, hId={}, uId={}", 
            request.getRId(), request.getHId(), 
            principal != null ? principal.getUser().getId() : "guest");

        // ✅ 1. 로그인 사용자면 userId 자동 설정
        if (principal != null && principal.getUser() != null) {
            request.setUId(principal.getUser().getId());
        }

        if (request.getPeople() < 1 || request.getPeople() > 20) {
            throw new IllegalArgumentException("예약 인원은 1명 이상 20명 이하만 가능합니다.");
        }

        if (request.getRoomCount() < 1 || request.getRoomCount() > 5) {
            throw new IllegalArgumentException("객실 수는 1개 이상 5개 이하만 가능합니다.");
        }

        // ✅ 2. 필수 검증: 약관 동의
        if (!request.isTermsAgreed()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "약관에 동의해야 예약을 진행할 수 있습니다."));
        }

        /*  ✅ 3. 비회원일 경우 휴대폰 번호 필수
        if (principal == null && (request.getPhone() == null || request.getPhone().isBlank())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "비회원 예약은 휴대폰 번호가 필수입니다."));
        }*/

        // ✅ 4. 날짜 유효성 검증
        if (request.getCheckin() != null && request.getCheckout() != null
                && !request.getCheckout().isAfter(request.getCheckin())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "체크아웃 날짜는 체크인 이후여야 합니다."));
        }

        try {
            // ✅ 5. 실제 예약 처리
            ReservationPrepareResponse response = reservationService.createReservation(request);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message", "예약 처리 중 오류가 발생했습니다.", "error", e.getMessage()));
        }
    }

    // ... (다른 GET 메소드들은 기존과 동일) ...
    @GetMapping
    public ResponseEntity<List<ReservationResponseDTO>> getUserReservations(
            @AuthenticationPrincipal PrincipalDetails principalDetails) {
        
        if (principalDetails == null) {
            return ResponseEntity.status(401).build();
        }
        
        Integer userId = principalDetails.getUser().getId();
        List<ReservationResponseDTO> reservations = reservationService.findMyReservations(userId);
        
        return ResponseEntity.ok(reservations);
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ReservationResponseDTO> getReservationByOrderId(@PathVariable String orderId) {
        try {
            ReservationResponseDTO reservation = reservationService.getReservationByOrderId(orderId);
            return ResponseEntity.ok(reservation);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/guest")
    public ResponseEntity<?> getGuestReservationByOrderId(
            @RequestParam String orderId,
            @RequestParam String phone
    ) {
        try {
            ReservationResponseDTO dto = reservationService.getGuestReservation(orderId, phone);
            return ResponseEntity.ok(dto);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body("예약 정보를 찾을 수 없습니다.");
        }
    }

    // 예약 취소
    @PutMapping("/{reservationId}/cancel")
    public ResponseEntity<?> cancelReservation(@PathVariable Integer reservationId) {
        try {
            Long canceledAmount = reservationService.cancelReservation(reservationId);
            if (canceledAmount == -1L) {
                 return ResponseEntity.ok(Map.of("message", "이미 취소된 예약입니다."));
            }
            // 성공 응답에 취소된 금액을 포함하여 보냅니다.
            return ResponseEntity.ok(Map.of(
                "message", "예약이 성공적으로 취소되었습니다.",
                "canceledAmount", canceledAmount
            ));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", e.getMessage()));
        }
    }

    // 삭제 (일단 사용자 화면에서)
    @DeleteMapping("/{reservationId}/delete")
    public ResponseEntity<String> deleteCancelledReservation(@PathVariable Integer reservationId) {
        reservationService.markAsDeleted(reservationId);
        return ResponseEntity.ok("삭제 성공");
    }

    @GetMapping("/preview")
    public ResponseEntity<?> previewReservation(
            @RequestParam Integer hId,
            @RequestParam Integer rId,
            @RequestParam String checkin,
            @RequestParam String checkout,
            @RequestParam int roomCount,
            @RequestParam int people,
            @RequestParam(required = false) Long userCouponId,
            @RequestParam(required = false) Integer userId ) {

        try {
            ReservationPreviewResponse preview = reservationService.previewReservation(
                hId, rId, checkin, checkout, roomCount, people, userCouponId, userId
            );
            return ResponseEntity.ok(preview);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", e.getMessage()));
        }
    }
}
