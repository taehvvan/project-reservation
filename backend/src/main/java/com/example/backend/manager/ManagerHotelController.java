package com.example.backend.manager;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.login.security.PrincipalDetails;
import com.example.backend.register.UserEntity;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/manager/hotels")
@RequiredArgsConstructor
public class ManagerHotelController {

    private final ManagerHotelService managerHotelService;
    
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "gif");
    private static final List<String> ALLOWED_MIME_TYPES = List.of("image/jpeg", "image/png", "image/gif");

        // -----------------------------
    // 🔒 공통 파일 검증 메서드
    // -----------------------------
    private void validateFiles(List<MultipartFile> files) {
        if (files == null) return;

        for (MultipartFile file : files) {
            if (file.isEmpty()) continue;

            // (1) 파일 크기 검증
            if (file.getSize() > MAX_FILE_SIZE) {
                throw new IllegalArgumentException(
                    "파일 '" + file.getOriginalFilename() + "' 의 크기가 너무 큽니다 (10MB 이하만 허용)."
                );
            }

            // (2) 확장자 검증
            String originalName = file.getOriginalFilename();
            if (originalName == null || !originalName.contains(".")) {
                throw new IllegalArgumentException("파일 이름이 잘못되었습니다.");
            }

            String ext = originalName.substring(originalName.lastIndexOf(".") + 1).toLowerCase();
            if (!ALLOWED_EXTENSIONS.contains(ext)) {
                throw new IllegalArgumentException(
                    "허용되지 않은 파일 형식입니다: " + ext + " (jpg, jpeg, png, gif만 가능)"
                );
            }

            // (3) MIME 타입 검증
            String mimeType = file.getContentType();
            if (mimeType == null || !ALLOWED_MIME_TYPES.contains(mimeType)) {
                throw new IllegalArgumentException(
                    "잘못된 MIME 형식입니다: " + mimeType + " (image/jpeg, image/png, image/gif만 가능)"
                );
            }
        }
    }

    @GetMapping
    public ResponseEntity<List<ManagerHotelDTO>> getHotels(
            @AuthenticationPrincipal PrincipalDetails principalDetails) {
        Integer managerId = principalDetails.getUser().getId();
        return ResponseEntity.ok(managerHotelService.getHotelsByManager(managerId));
    }

    @GetMapping("/{hotelId}")
    public ResponseEntity<ManagerHotelDTO> getHotelById(
            @PathVariable Long hotelId,
            @AuthenticationPrincipal PrincipalDetails principalDetails) {

        UserEntity manager = principalDetails.getUser();
        ManagerHotelDTO hotelDetails = managerHotelService.getHotelDetails(hotelId, manager);
        return ResponseEntity.ok(hotelDetails);
    }

    // -----------------------------
    // 🏨 숙소 등록 (파일 검증 추가)
    // -----------------------------
    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<ManagerHotelDTO> createHotel(
            @RequestPart("hotelDto") HotelSaveRequestDto hotelDto,
            @RequestPart("images") List<MultipartFile> images,
            @AuthenticationPrincipal PrincipalDetails principalDetails) {

        // ✅ 파일 검증
        validateFiles(images);

        UserEntity manager = principalDetails.getUser();
        ManagerHotelDTO createdHotel = managerHotelService.createHotel(hotelDto, images, manager);
        return ResponseEntity.ok(createdHotel);
    }

    @PutMapping("/{hotelId}")
    public ResponseEntity<ManagerHotelDTO> updateHotel(
            @PathVariable Long hotelId,
            @RequestBody HotelUpdateRequestDto updateRequestDto,
            @AuthenticationPrincipal PrincipalDetails principalDetails) {
        UserEntity manager = principalDetails.getUser();
        ManagerHotelDTO updatedHotel = managerHotelService.updateHotel(hotelId, updateRequestDto, manager);
        return ResponseEntity.ok(updatedHotel);
    }

    // -----------------------------
    // 🖼 추가 이미지 업로드 (파일 검증 추가)
    // -----------------------------
    @PostMapping(value = "/{hotelId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> addImages(
            @PathVariable Long hotelId,
            @RequestPart("images") List<MultipartFile> images,
            @AuthenticationPrincipal PrincipalDetails principalDetails) {

        // ✅ 파일 검증
        validateFiles(images);

        UserEntity manager = principalDetails.getUser();
        managerHotelService.addImagesToHotel(hotelId, images, manager);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{hotelId}")
    public ResponseEntity<Void> deleteHotel(
            @PathVariable Long hotelId,
            @AuthenticationPrincipal PrincipalDetails principalDetails) {
        UserEntity manager = principalDetails.getUser();
        managerHotelService.deleteHotel(hotelId, manager);
        return ResponseEntity.ok().build();
    }
}