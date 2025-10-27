package com.example.backend.reservation;

import java.time.LocalDate;
import lombok.Getter;

/**
 * ✅ [응답 DTO]
 * 결제 직전, 프론트가 필요한 최소한의 예약 정보만 반환.
 * TossPayments 등 외부 결제 모듈에 넘길 정보를 포함.
 */
@Getter
public class ReservationPrepareResponse {

    private final String orderId;        // 주문 식별자 (서버 생성)
    private final Integer reservationId; // 예약 PK
    private final String hotelName;      // 호텔 이름
    private final String roomType;       // 객실 이름/타입
    private final int totalAmount;       // 총 결제 금액 (서버 계산값)
    private final LocalDate checkin;     // 체크인
    private final LocalDate checkout;    // 체크아웃
    private final int nights;            // 숙박일수

    public ReservationPrepareResponse(Reservation reservation) {
        if (reservation == null) {
            throw new IllegalArgumentException("Reservation 객체가 null입니다.");
        }

        this.orderId = reservation.getOrderId();
        this.reservationId = reservation.getReId();
        this.hotelName = reservation.getHotel() != null ? reservation.getHotel().getHName() : "N/A";
        this.roomType = reservation.getRoom() != null ? reservation.getRoom().getType() : "N/A";
        this.totalAmount = reservation.getPrice();

        this.checkin = reservation.getCheckin();
        this.checkout = reservation.getCheckout();

        long days = 1;
        if (checkin != null && checkout != null) {
            days = java.time.temporal.ChronoUnit.DAYS.between(checkin, checkout);
            if (days <= 0) days = 1;
        }
        this.nights = (int) days;
    }
}