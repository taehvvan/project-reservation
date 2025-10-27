package com.example.backend.reservation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.coupon.CouponService;
import com.example.backend.register.UserEntity;
import com.example.backend.register.UserRepository;
import com.example.backend.search.Hotel;
import com.example.backend.search.HotelImage;
import com.example.backend.search.HotelRepository;
import com.example.backend.search.Room;
import com.example.backend.search.RoomRepository;
import com.example.backend.search.RoomAvailabilityService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final HotelRepository hotelRepository;
    private final RoomAvailabilityService roomAvailabilityService;
    private final PaymentService paymentService;
    private final CouponService couponService; // ✅ 추가


    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${image.local-path}")
    private String imageLocalPath;

    public ReservationResponseDTO getGuestReservation(String orderId, String phone) {
        Reservation reservation = reservationRepository.findByOrderIdWithImages(orderId)
                .orElseThrow(() -> new IllegalArgumentException("해당 주문번호의 예약을 찾을 수 없습니다."));

        // ✅ [수정됨] 대표 이미지(main) 우선 선택, 없으면 첫 번째 이미지
        String hotelImage = null;
        if (reservation.getRoom() != null &&
            reservation.getRoom().getHotel() != null &&
            reservation.getRoom().getHotel().getImages() != null &&
            !reservation.getRoom().getHotel().getImages().isEmpty()) {

            var images = reservation.getRoom().getHotel().getImages();

            hotelImage = images.stream()
                    .filter(img -> "main".equalsIgnoreCase(img.getImageType()))
                    .findFirst()
                    .orElse(images.get(0))
                    .getImageUrl();

            if (hotelImage != null)
                hotelImage = hotelImage.replace("\\", "/");
        }

        // ✅ [수정됨] DTO 직접 생성 (hotelImage 포함)
        return new ReservationResponseDTO(
                reservation.getReId(),
                reservation.getOrderId(),
                reservation.getCheckin(),
                reservation.getCheckout(),
                reservation.getPeople(),
                reservation.getPrice(),
                reservation.getStatus(),
                reservation.getRoomCount(),
                reservation.getRoom() != null ? reservation.getRoom().getType() : "",
                reservation.getRoom() != null && reservation.getRoom().getHotel() != null
                        ? reservation.getRoom().getHotel().getHName() : "",
                reservation.getRoom() != null && reservation.getRoom().getHotel() != null
                        ? reservation.getRoom().getHotel().getAddress() : "",
                hotelImage
        );
    }

    @Transactional
    public ReservationPrepareResponse createReservation(ReservationRequest request) {

        // ✅ 1. 유효성 검증
        if (request.getCheckin() == null || request.getCheckout() == null) {
            throw new IllegalArgumentException("체크인 또는 체크아웃 날짜가 누락되었습니다.");
        }
        if (!request.isTermsAgreed()) {
            throw new IllegalArgumentException("약관 동의가 필요합니다.");
        }
        if (request.getCheckin().isAfter(request.getCheckout())) {
            throw new IllegalArgumentException("체크아웃 날짜는 체크인 이후여야 합니다.");
        }

        // ✅ 2. 객실 조회
        Room room = roomRepository.findById(request.getRId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 객실입니다. ID: " + request.getRId()));

        Hotel hotel = hotelRepository.findById(request.getHId())
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 호텔입니다. ID: " + request.getHId()));

        // ✅ 추가: 객실이 해당 호텔에 속하는지 검증
        if (!room.getHotel().getHId().equals(hotel.getHId())) {
            throw new SecurityException("해당 객실은 지정된 호텔에 속하지 않습니다.");
        }

        // ✅ 호텔 상태 검증 (비공개 / 비활성화된 호텔 차단)
        if (!"승인".equals(hotel.getStatus())) {
            throw new IllegalStateException("현재 예약할 수 없는 숙소입니다.");
        }

        // ✅ 객실 상태 검증 (비활성화 객실 차단)
        if (!hotel.isActive()) {
            throw new IllegalStateException("현재 예약할 수 없는 숙소입니다.");
        }

        // ✅ 3. 유저 조회 (비회원이면 null)
        UserEntity user = null;
        if (request.getUId() != null) {
            user = userRepository.findById(request.getUId())
                    .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 유저입니다. ID: " + request.getUId()));
        }

        // ✅ 4. 금액 계산 (서버에서만 수행)
        long days = java.time.temporal.ChronoUnit.DAYS.between(request.getCheckin(), request.getCheckout());
        if (days <= 0) days = 1; // 같은 날이면 1박 처리

        int basePrice = room.getPrice(); // 객실의 1박 가격
        int totalPrice = (int) (basePrice * days * request.getRoomCount());

        // ✅ 5. 쿠폰 적용 (있을 경우)
        if (request.getUserCouponId() != null) {
            // 쿠폰 유효성 검증 및 할인 계산 로직
            // 예시: 10% 할인 또는 10000원 고정 할인 등
            totalPrice = applyCouponDiscount(request.getUserCouponId(), totalPrice, user);
        }

        // ✅ 6. 임시 예약 생성
        Reservation reservation = Reservation.builder()
                .room(room)
                .hotel(hotel)
                .user(user)
                .checkin(request.getCheckin())
                .checkout(request.getCheckout())
                .people(request.getPeople())
                .roomCount(request.getRoomCount())
                .price(totalPrice+5000) // ✅ 서버 계산값 사용
                .status("예약 중")
                .createdAt(LocalDateTime.now())
                .build();

        // ✅ 7. orderId 생성
        reservation.generateOrderId(); // 예: "ORDER-20251018-00023"

        // ✅ 8. DB 저장
        Reservation savedReservation = reservationRepository.save(reservation);

        // ✅ 9. 반환 DTO 생성 (프론트로 전달)
        return new ReservationPrepareResponse(savedReservation);
    }

    public List<ReservationResponseDTO> findMyReservations(Integer userId) {
        // 1. 유저 ID로 Reservation 엔티티 목록을 조회합니다.
        List<Reservation> reservations = reservationRepository.findByUser_IdOrderByReIdDesc(userId);
        // 2. 스트림을 사용해 각 엔티티를 DTO로 변환합니다.
        return reservations.stream()
            // ✅ convertToDto 메서드에 필요한 두 인자를 전달하도록 변경
            .map(r -> this.convertToDto(r)) 
            .collect(Collectors.toList());
}

    // 👇 [추가] orderId로 예약 정보를 조회하는 메서드
    @Transactional(readOnly = true)
    public ReservationResponseDTO getReservationByOrderId(String orderId) {
        Reservation reservation = reservationRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("예약 정보를 찾을 수 없습니다. Order ID: " + orderId));
        return convertToDto(reservation);
    }

    // 👇 [수정] findGuestReservation 메서드 로직 변경
    public ReservationResponseDTO findGuestReservationByOrderId(String orderId, String phone) {
        Payment payment = paymentRepository.findByReservation_OrderIdAndPhone(orderId, phone)
            .orElse(null);
        
        if (payment == null || payment.getReservation() == null) {
            return null;
        }
        
        return convertToDto(payment.getReservation());
    }

    public Reservation findReservationById(Integer reservationId) {
        return reservationRepository.findById(reservationId).orElse(null);
    }

    @Transactional
    public Long cancelReservation(Integer reservationId) { // 반환 타입은 Long으로 유지
        Reservation reservation = reservationRepository.findById(reservationId)
            .orElseThrow(() -> new IllegalArgumentException("해당 예약이 존재하지 않습니다."));
        
        if ("예약 취소".equals(reservation.getStatus())) {
            System.out.println("이미 취소된 예약입니다. Reservation ID: " + reservationId);
            return Long.valueOf(reservation.getPrice());
        }
        
        // 1. 결제 취소 시도 및 CancellationResponse 객체 받기
        PaymentService.CancellationResponse response = paymentService.cancelPayment(reservationId);

        // 2. 결과에 따라 분기 처리
        if (response.getResult() == PaymentService.CancellationResult.FAILED) {
            throw new RuntimeException("결제 시스템에서 취소 처리를 실패했습니다. 잠시 후 다시 시도해주세요.");
        }
        
        // 3. 예약 상태 변경 및 재고 복원
        reservation.setStatus("예약 취소");
        reservationRepository.save(reservation);

        roomAvailabilityService.cancelRoomReservation(
            reservation.getRoom().getRId(),
            reservation.getCheckin(),
            reservation.getCheckout(),
            1
        );
        
        System.out.println("예약이 성공적으로 취소 처리되었습니다. Reservation ID: " + reservationId);
        
        // 4. 최종적으로 취소된 금액을 반환
        return response.getAmount();
    }

    

    @Transactional
    public void markAsDeleted(Integer reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new RuntimeException("예약이 존재하지 않습니다."));

        String status = reservation.getStatus();

        if (!"예약 취소".equals(status) && !"리뷰 작성 완료".equals(status)) {
            throw new RuntimeException("취소된 예약만 삭제할 수 있습니다.");
        }
        
        reservation.setStatus("삭제됨");
        reservationRepository.save(reservation);
    }

    private ReservationResponseDTO convertToDto(Reservation reservation) {
        if (reservation == null) {
            return null;
        }
        
        Hotel hotel = reservation.getHotel();
        Room room = reservation.getRoom();

        // ★★★★★ 1. 호텔 이미지 URL을 찾고, 완전한 경로로 보정합니다. ★★★★★
        String hotelImageUrl = Optional.ofNullable(hotel)
                .flatMap(h -> h.getImages().stream()
                        // 'main' 타입 이미지를 우선적으로 찾습니다.
                        .filter(img -> "main".equalsIgnoreCase(img.getImageType()))
                        .map(HotelImage::getImageUrl)
                        .findFirst()
                        // 'main' 이미지가 없으면 첫 번째 이미지를 사용합니다.
                        .or(() -> h.getImages().stream().map(HotelImage::getImageUrl).findFirst()))
                .map(originalUrl -> {
                String webUrl;
                // 1. 로컬 경로를 환경 변수 기반의 웹 경로로 치환합니다.
                //    예: "D:/hotel_images/1.jpg" -> "https://api.domain.com/images/1.jpg"
                if (originalUrl != null && originalUrl.startsWith(imageLocalPath)) {
                    // Windows 경로 구분자(\\)를 웹 경로(/)로 먼저 통일합니다.
                    webUrl = originalUrl.replaceAll("\\\\", "/")
                                        .replace(imageLocalPath, baseUrl + "/images");
                } 
                // 2. 이미 웹 상대 경로(/images/...)인 경우 baseUrl을 앞에 붙여줍니다.
                else if (originalUrl != null && !originalUrl.startsWith("http")) {
                    webUrl = baseUrl + originalUrl;
                } 
                // 3. 이미 완전한 URL인 경우 그대로 반환합니다.
                else {
                    webUrl = originalUrl;
                }
                
                return webUrl;
            })
            .orElse(null); // 이미지가 하나도 없으면 null

        // ★★★★★ 2. 빌더를 사용하여 DTO를 생성합니다. ★★★★★
        return ReservationResponseDTO.builder()
                .reservationId(reservation.getReId())
                .orderId(reservation.getOrderId())
                .hotelName(hotel != null ? hotel.getHName() : "N/A")
                .roomType(room != null ? room.getType() : "N/A")
                .address(hotel != null ? hotel.getAddress() : "N/A")
                .hotelImage(hotelImageUrl) // 보정된 이미지 URL 사용
                .checkIn(reservation.getCheckin())
                .checkOut(reservation.getCheckout())
                .status(reservation.getStatus())
                .price(reservation.getPrice())
                .people(Optional.ofNullable(reservation.getPeople()).orElse(0))
                .roomCount(Optional.ofNullable(reservation.getRoomCount()).orElse(0))
                .hotelImage(hotelImageUrl)
                .build();
    }

    private int applyCouponDiscount(Long userCouponId, int totalPrice, UserEntity user) {
        if (user == null) return totalPrice; // 비회원은 쿠폰 불가
        // (여기서 쿠폰 Repository를 통해 유효한 쿠폰인지 확인)
        // 예시: 10% 할인
        int discounted = (int) (totalPrice * 0.9);
        return Math.max(discounted, 0);
    }
    
    public ReservationPreviewResponse previewReservation(
            Integer hId, Integer rId, String checkin, String checkout,
            int roomCount, int people, Long userCouponId, Integer userId) {

        Room room = roomRepository.findById(rId)
                .orElseThrow(() -> new IllegalArgumentException("유효하지 않은 객실입니다."));

        // ✅ 숙박일 계산
        LocalDate inDate = LocalDate.parse(checkin);
        LocalDate outDate = LocalDate.parse(checkout);
        if (!outDate.isAfter(inDate)) {
            throw new IllegalArgumentException("체크아웃 날짜가 잘못되었습니다.");
        }
        if (inDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("과거 날짜로는 예약할 수 없습니다.");
        }
        // ✅ 인원 및 객실 수 제한
        if (people < 1 || people > 20) {
            throw new IllegalArgumentException("예약 인원은 1명 이상 20명 이하만 가능합니다.");
        }
        if (roomCount < 1 || roomCount > 5) {
            throw new IllegalArgumentException("객실 수는 1개 이상 5개 이하만 가능합니다.");
        }
        // ✅ 인원 수용 가능 여부
        int maxCapacity = room.getPeople() * roomCount;

        if (people > maxCapacity) {
            throw new IllegalArgumentException(
                String.format("선택한 객실로는 %d명을 수용할 수 없습니다. (최대 %d명 가능)", people, maxCapacity)
            );
        }

        // ✅ 예약 가능 여부 (서비스 함수 재사용)
        if (!roomAvailabilityService.isRoomAvailable(rId, inDate, outDate, roomCount)) {
            throw new IllegalArgumentException("선택한 날짜에는 예약 가능한 객실이 부족합니다.");
        }


        long nights = ChronoUnit.DAYS.between(inDate, outDate);

        // ✅ 기본 요금
        int basePrice = (int) (room.getPrice() * nights * roomCount);

        // ✅ 쿠폰 할인 계산
        long couponDiscount = 0;
        if (userCouponId != null && userId != null) {
            // 유효성 검증 + 할인 계산
            couponService.validateOwnershipAndUsable(userId, userCouponId);
            couponDiscount = couponService.calculateDiscount(userCouponId, basePrice);
        }

        long totalAmount = Math.max(0, basePrice - couponDiscount);


        // ✅ 세금 계산
        int taxes = 5000;

        // ✅ 총 결제 금액
        int total = (int)Math.max(0, totalAmount + taxes);

        return new ReservationPreviewResponse(basePrice, couponDiscount, taxes, total);
    }
}
