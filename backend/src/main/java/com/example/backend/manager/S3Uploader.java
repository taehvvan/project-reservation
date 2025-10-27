package com.example.backend.manager;

import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.CannedAccessControlList;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * AWS S3 업로더
 * 버킷명: koreservation-images
 * 업로드 경로: hotel_images/{숙소유형}/{파일명}
 * 예: hotel_images/Hotel/20.jpg
 */
@Service
@RequiredArgsConstructor
public class S3Uploader {

    private final AmazonS3 amazonS3;

    @Value("${cloud.aws.s3.bucket}")
    private String bucketName; // koreservation-images

    /**
     * S3에 파일 업로드 (파일명 그대로 유지)
     *
     * @param file 업로드할 이미지 파일
     * @param type 숙소 유형 (Hotel, Motel, Pension 등)
     * @return 업로드된 파일의 S3 URL
     * @throws IOException 파일 스트림 접근 오류 시
     */
    public String upload(MultipartFile file, String type) throws IOException {
        // 파일 이름 그대로 사용 (예: 20.jpg)
        String fileName = file.getOriginalFilename();

        // 업로드 경로: hotel_images/Hotel/20.jpg
        String s3Path = "hotel_images/" + type + "/" + fileName;

        // 메타데이터 설정
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(file.getContentType());
        metadata.setContentLength(file.getSize());

        // S3 업로드 (Public Read 권한 부여)
        amazonS3.putObject(
                new PutObjectRequest(bucketName, s3Path, file.getInputStream(), metadata)
                        .withCannedAcl(CannedAccessControlList.PublicRead)
        );

        // 업로드된 S3 URL 반환
        return amazonS3.getUrl(bucketName, s3Path).toString();
    }
}
