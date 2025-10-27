package com.example.backend.search;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import java.time.LocalDate;
import java.util.List;

/**
 * 호텔 검색 API 엔드포인트를 제공하는 컨트롤러 클래스.
 * 클라이언트의 HTTP 요청을 받아 HotelSearchService로 전달합니다.
 */
@RestController
@RequestMapping("/api/search")
public class HotelSearchController {

    private final HotelSearchService hotelSearchService;

    public HotelSearchController(HotelSearchService hotelSearchService) {
        this.hotelSearchService = hotelSearchService;
    }

    /**
     * 클라이언트로부터 검색 요청을 처리합니다.
     *
     * @param request 검색 요청 정보 (JSON 형식)
     * @return 검색 결과 호텔 목록 (DTO) 또는 결과가 없을 경우 (204 No Content)
     */
    @PostMapping
    public ResponseEntity<?> searchHotels(@Valid @RequestBody SearchRequest request) {
        // ✅ 1️⃣ 날짜 검증
        if (request.getStartDate().isAfter(request.getEndDate())) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("체크아웃 날짜는 체크인 날짜 이후여야 합니다.");
        }

        if (request.getStartDate().isBefore(LocalDate.now())) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("과거 날짜로는 검색할 수 없습니다.");
        }

        // ✅ 2️⃣ 문자열 정합성 검증
        if (request.getRegion().trim().length() == 0 || request.getRegion().length() > 50) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("유효하지 않은 지역명입니다.");
        }

        // ✅ 3️⃣ 서비스 호출
        try {
            List<HotelDTO> hotels = hotelSearchService.search(request);
            if (hotels == null || hotels.isEmpty()) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(hotels);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("검색 처리 중 오류가 발생했습니다.");
        }
    }
}