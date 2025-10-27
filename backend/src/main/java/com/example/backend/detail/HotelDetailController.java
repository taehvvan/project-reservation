package com.example.backend.detail;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.backend.search.HotelDTO;

import jakarta.validation.Valid;

/**
 * 호텔 검색 API 엔드포인트를 제공하는 컨트롤러 클래스.
 * 클라이언트의 HTTP 요청을 받아 HotelSearchService로 전달합니다.
 */
@RestController
@RequestMapping("/api/detail")
public class HotelDetailController {

    private final HotelDetailService hotelDetailService;

    public HotelDetailController(HotelDetailService hotelDetailService) {
        this.hotelDetailService = hotelDetailService;
    }

    /**
     * 호텔 상세 조회 API
     * - 날짜, 객실 수, 인원 수 등의 요청값을 검증
     * - 유효하지 않은 요청은 400 Bad Request 반환
     */
    @PostMapping
    public ResponseEntity<?> detailHotels(@Valid @RequestBody DetailRequest request) {
        // ✅ 1️⃣ 날짜 검증
        if (request.getStartDate().isAfter(request.getEndDate())) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("체크아웃 날짜는 체크인 이후여야 합니다.");
        }

        // ✅ 2️⃣ 오늘 이전 날짜 금지
        if (request.getStartDate().isBefore(LocalDate.now())) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("과거 날짜로는 검색할 수 없습니다.");
        }

        // ✅ 3️⃣ 예약 기간 제한 (예: 최대 30일)
        if (request.getStartDate().until(request.getEndDate()).getDays() > 30) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("최대 30일까지의 예약만 가능합니다.");
        }

        // ✅ 4️⃣ 서비스 로직 실행
        try {
            HotelDTO hotelDTO = hotelDetailService.detail(request);
            if (hotelDTO == null) {
                return ResponseEntity
                        .status(HttpStatus.NOT_FOUND)
                        .body("해당 숙소를 찾을 수 없습니다.");
            }
            return ResponseEntity.ok(hotelDTO);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("숙소 정보를 불러오는 중 오류가 발생했습니다.");
        }
    }
}