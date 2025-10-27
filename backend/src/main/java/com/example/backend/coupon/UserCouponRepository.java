package com.example.backend.coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface UserCouponRepository extends JpaRepository<UserCoupon, Long> {
    List<UserCoupon> findByUser_IdAndIsUsedFalseOrderByCoupon_ExpiryDateAsc(Integer userId);
    Optional<UserCoupon> findById(Long id);
    void deleteByCouponId(Long couponId);
    List<UserCoupon> findAllByOrderByIssuedAtDesc();
 
        @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT uc FROM UserCoupon uc WHERE uc.id = :id")
    Optional<UserCoupon> findByIdForUpdate(@Param("id") Long id);
}