package com.example.backend.manager;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoomUpdateRequestDto {
    private Integer rId;
    private String type;
    private Integer price;
    private Integer count;
    private Integer people;
    private String checkinTime;
    private String checkoutTime;
    private String image;
}
