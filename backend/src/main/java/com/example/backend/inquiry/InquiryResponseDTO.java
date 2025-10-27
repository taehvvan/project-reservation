package com.example.backend.inquiry;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class InquiryResponseDTO {
    private Integer id;
    private String title;
    private String content;
    private String authorName;
    private String phoneNumber;
    private String email;
    private InquiryStatus status;
    private String answer;
    private LocalDateTime createdAt;
    private LocalDateTime answeredAt;
    private boolean isMember;
    private boolean secret;
}
