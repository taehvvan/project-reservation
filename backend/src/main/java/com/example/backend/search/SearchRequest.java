package com.example.backend.search;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Getter
@Setter
public class SearchRequest {

    @NotBlank(message = "검색 지역(region)은 필수입니다.")
    @Size(max = 50, message = "검색 지역은 50자 이하로 입력해주세요.")
    private String region;

    @NotNull(message = "체크인 날짜는 필수입니다.")
    private LocalDate startDate;

    @NotNull(message = "체크아웃 날짜는 필수입니다.")
    private LocalDate endDate;

    @Min(value = 1, message = "객실 수는 최소 1개 이상이어야 합니다.")
    @Max(value = 10, message = "객실 수는 최대 10개까지만 검색 가능합니다.")
    private int numberOfRooms;

    @Min(value = 1, message = "인원 수는 최소 1명 이상이어야 합니다.")
    @Max(value = 20, message = "인원 수는 최대 20명까지만 검색 가능합니다.")
    private int numberOfPeople;
}