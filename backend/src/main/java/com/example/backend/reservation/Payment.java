package com.example.backend.reservation;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.example.backend.register.UserEntity;
import com.example.backend.search.Room;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "p_id")
    private Integer pId;

    // 회원 (비회원일 경우 null)
    @ManyToOne(optional = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "u_id")
    private UserEntity user;

    // 객실
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "r_id")
    private Room room;

    // 예약 (orderId 기반)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", referencedColumnName = "order_id")
    private Reservation reservation;

    // 결제 수단 (CARD, TRANSFER, 등)
    @Column(name = "pay_method", length = 30)
    private String payMethod;

    @CreationTimestamp
    @Column(name = "pay_date", updatable = false)
    private LocalDateTime payDate;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "payment_key", nullable = false, unique = true)
    private String paymentKey;

    @Column(name = "amount", nullable = false)
    private Long amount;

    /** ✅ 결제 상태 필드 추가 */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING"; // SUCCESS / FAILED / CANCELED 등

    /** ✅ 결제 취소 금액 (부분 취소 고려) */
    @Column(name = "refund_amount")
    private Long refundAmount;

    /** ✅ 결제 영수증 URL (토스 응답에서 받아옴) */
    @Column(name = "receipt_url")
    private String receiptUrl;

    @PrePersist
    public void prePersist() {
        if (this.payDate == null) {
            this.payDate = LocalDateTime.now();
        }
    }
}
