package com.example.backend.reservation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservationPreviewResponse {
    private int basePrice;
    private long couponDiscount;
    private int taxes;
    private int totalAmount;
}