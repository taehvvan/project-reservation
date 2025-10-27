package com.example.backend.search;

import org.springframework.beans.factory.annotation.Value; // ✅ 추가
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;

@Service
public class HotelImageService {

    // ✅ 수정: 설정 파일에서 경로를 주입받음
    @Value("${file.upload-dir}")
    private String uploadDir;

    public void saveHotelImage(Long hotelId, MultipartFile image) throws IOException {
        // ✅ 확장자 추출
        String originalFilename = image.getOriginalFilename();
        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new IOException("잘못된 파일명입니다.");
        }

        // ✅ 확장자를 소문자로 변환 (JPG → jpg 등)
        String extension = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();

        // ✅ 저장 경로 생성
        File hotelDir = new File(uploadDir + "search/" + hotelId);
        if (!hotelDir.exists()) {
            hotelDir.mkdirs();
        }

        // ✅ hotelId + 원본 확장자로 저장
        File dest = new File(hotelDir, hotelId + extension);
        image.transferTo(dest);
    }
}
