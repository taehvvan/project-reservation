package com.example.backend.manager;

import com.example.backend.login.security.PrincipalDetails;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.AccessDeniedException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/manager") // 관리자 전용 API 경로
@RequiredArgsConstructor
public class ManagerReservationController {

    private final ManagerReservationService managerReservationService;

    @GetMapping("/reservations")
    public ResponseEntity<List<ManagerReservationDTO>> getManagerReservations(
            @AuthenticationPrincipal PrincipalDetails principalDetails) {
        
        // 현재 로그인한 매니저(owner)의 ID를 가져옵니다.
        Integer ownerId = principalDetails.getUser().getId(); 
        
        List<ManagerReservationDTO> reservations = managerReservationService.getReservationsForManager(ownerId);
        return ResponseEntity.ok(reservations);
    }

    @DeleteMapping("/reservations/{reservationId}/cancel")
    public ResponseEntity<Map<String, String>> cancelReservation(
            @PathVariable Integer reservationId,
            @AuthenticationPrincipal PrincipalDetails principalDetails) throws AccessDeniedException {
        
        Integer ownerId = principalDetails.getUser().getId();
        managerReservationService.cancelReservationByManager(reservationId, ownerId);
        
        return ResponseEntity.ok(Map.of("message", "예약이 성공적으로 취소되었습니다."));
    }
}