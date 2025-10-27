package com.example.backend.search;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.ListObjectsV2Request;
import com.amazonaws.services.s3.model.ListObjectsV2Result;
import com.amazonaws.services.s3.model.S3ObjectSummary;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class HotelImageSyncService {

    private final AmazonS3 s3Client;
    private final HotelImageRepository hotelImageRepository;
    private final HotelRepository hotelRepository;
    private final RoomRepository roomRepository;

    @Value("${cloud.aws.s3.bucket}")
    private String bucketName;

    /**
     * S3에 업로드된 hotel_images/** 폴더 내의 모든 이미지를 DB에 자동 등록
     * - 호텔(h_id) 또는 객실(r_id) 자동 판별
     * - 확장자 대소문자 통일 (.JPG → .jpg)
     */
    public void syncImagesFromS3() {
        String prefix = "hotel_images/";
        ListObjectsV2Request req = new ListObjectsV2Request()
                .withBucketName(bucketName)
                .withPrefix(prefix);

        ListObjectsV2Result result;
        do {
            result = s3Client.listObjectsV2(req);
            List<S3ObjectSummary> summaries = result.getObjectSummaries();

            for (S3ObjectSummary obj : summaries) {
                String key = obj.getKey(); // 예: hotel_images/Guesthouse/15_2.JPG

                // 폴더 제외
                if (key.endsWith("/")) continue;

                // ✅ 확장자를 소문자로 변환 (ex: .JPG → .jpg)
                String normalizedKey = key;
                if (key.contains(".")) {
                    int dotIndex = key.lastIndexOf(".");
                    String namePart = key.substring(0, dotIndex);
                    String extPart = key.substring(dotIndex).toLowerCase();
                    normalizedKey = namePart + extPart;
                }

                // 경로 분리
                String[] parts = normalizedKey.split("/");
                if (parts.length < 3) continue;

                String lodgingType = parts[1]; // Guesthouse, Hotel, Motel 등
                String filename = parts[2];    // 15_2.jpg

                // 숫자 ID 추출
                String numericPart = filename.split("_")[0].replaceAll("[^0-9]", "");
                if (numericPart.isEmpty()) continue;

                // ✅ DB에 저장할 이미지 URL (항상 소문자 확장자)
                String imageUrl = "https://" + bucketName + ".s3.ap-northeast-2.amazonaws.com/" + normalizedKey;

                // 중복 방지
                if (hotelImageRepository.existsByImageUrl(imageUrl)) continue;

                Long hotelId = null;
                Integer roomId = null;

                try {
                    hotelId = Long.parseLong(numericPart);
                } catch (NumberFormatException e) {
                    // 무시
                }

                try {
                    roomId = Integer.parseInt(numericPart);
                } catch (NumberFormatException e) {
                    // 무시
                }

                // 호텔 / 객실 조회
                Optional<Hotel> hotelOpt = (hotelId != null) ? hotelRepository.findById(hotelId) : Optional.empty();
                Optional<Room> roomOpt = (roomId != null) ? roomRepository.findById(roomId) : Optional.empty();

                HotelImage hotelImage = new HotelImage();
                hotelImage.setFilename(filename);
                hotelImage.setImageUrl(imageUrl);
                hotelImage.setImageType(filename.contains("_") ? "sub" : "main");

                if (roomOpt.isPresent()) {
                    Room room = roomOpt.get();
                    hotelImage.setRoom(room);
                    hotelImage.setHotel(room.getHotel());
                    System.out.println("🏠 객실 이미지 등록: " + imageUrl);
                } else if (hotelOpt.isPresent()) {
                    Hotel hotel = hotelOpt.get();
                    hotel.addImage(hotelImage);
                    System.out.println("🏨 호텔 이미지 등록: " + imageUrl);
                } else {
                    System.out.println("⚠️ 해당 ID의 호텔/객실 없음: " + numericPart);
                    continue;
                }

                hotelImageRepository.save(hotelImage);
            }

            req.setContinuationToken(result.getNextContinuationToken());
        } while (result.isTruncated());

        System.out.println("✅ S3 → DB 이미지 동기화 완료 (대소문자 확장자 정규화)");
    }
}

