package com.example.backend.detail;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.ToString;

@Getter
@ToString(exclude = {})  // 🔒 민감정보가 없으니 유지, 있다면 exclude로 숨김
public class DetailRequest {

    private final Long hId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private final LocalDate startDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private final LocalDate endDate;

    private final int numberOfRooms;
    private final int numberOfPeople;

    @JsonCreator
    public DetailRequest(
            @JsonProperty("hId") Long hId,
            @JsonProperty("startDate") @JsonFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @JsonProperty("endDate") @JsonFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @JsonProperty("numberOfRooms") int numberOfRooms,
            @JsonProperty("numberOfPeople") int numberOfPeople) {

        this.hId = hId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.numberOfRooms = numberOfRooms;
        this.numberOfPeople = numberOfPeople;
    }
}