package com.example.backend.search;

import com.example.backend.search.HotelImageSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/sync")
public class AdminSyncController {

    private final HotelImageSyncService syncService;

    @PostMapping("/images")
    public String syncImages() {
        syncService.syncImagesFromS3();
        return "✅ S3 이미지 → DB 동기화 완료 (호텔 + 객실)";
    }
}
