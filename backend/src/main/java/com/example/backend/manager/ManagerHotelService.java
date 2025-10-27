package com.example.backend.manager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import com.example.backend.manager.S3Uploader;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.register.UserEntity;
import com.example.backend.search.Hotel;
import com.example.backend.search.HotelImage;
import com.example.backend.search.HotelImageRepository;
import com.example.backend.search.HotelRepository;
import com.example.backend.search.Room;
import com.example.backend.search.RoomRepository;
import com.example.backend.search.ServiceEntity;
import com.example.backend.search.ServiceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ManagerHotelService {

    private final HotelRepository hotelRepository;
    private final FileStorageService fileStorageService;
    private final HotelImageRepository hotelImageRepository;
    private final RoomRepository roomRepository;
    private final ServiceRepository serviceRepository;
    private final S3Uploader s3Uploader;


    @Value("${app.base-url}")
    private String baseUrl;     



    public List<ManagerHotelDTO> getHotelsByManager(Integer managerId) {
        List<Hotel> hotels = hotelRepository.findByUser_Id(managerId);
        return hotels.stream()
                // ✅ 람다식으로 변경하고 baseUrl을 명시적으로 전달합니다.
                .map(hotel -> ManagerHotelDTO.fromEntity(hotel, baseUrl)) 
                .collect(Collectors.toList());
    }

    @Transactional
public ManagerHotelDTO createHotel(HotelSaveRequestDto hotelDto, List<MultipartFile> images, UserEntity manager) {
    // 1. Hotel 엔티티 생성 및 기본 정보 설정
    Hotel hotel = new Hotel();
    hotel.setHName(hotelDto.getName());
    hotel.setAddress(hotelDto.getLocation());
    hotel.setType(hotelDto.getType());
    hotel.setStar(hotelDto.getStars());
    hotel.setUser(manager);
    hotel.setStatus("대기");

    // ✅ 좌표값 검증
    if (hotelDto.getLatitude() != null && hotelDto.getLongitude() != null) {
        double lat = hotelDto.getLatitude();
        double lon = hotelDto.getLongitude();
        if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            throw new IllegalArgumentException("잘못된 좌표값입니다. latitude=" + lat + ", longitude=" + lon);
        }
        hotel.setLatitude(lat);
        hotel.setLongitude(lon);
    } else {
        hotel.setLatitude(null);
        hotel.setLongitude(null);
    }

    // 지역 정보 설정 (예: 서울특별시 강남구 → 서울특별시)
    if (hotelDto.getLocation() != null && !hotelDto.getLocation().isEmpty()) {
        hotel.setRegion(hotelDto.getLocation().split(" ")[0]);
    }

    // 서비스(부대시설) 설정
    if (hotelDto.getServiceIds() != null && !hotelDto.getServiceIds().isEmpty()) {
        List<ServiceEntity> services = serviceRepository.findAllById(hotelDto.getServiceIds());
        hotel.setServices(services);
    }

    // 2. 호텔 저장 (ID 생성)
    Hotel savedHotel = hotelRepository.save(hotel);

    // 3. 객실(Room) 정보 저장 및 이미지(S3) 업로드
    if (hotelDto.getRooms() != null && !hotelDto.getRooms().isEmpty()) {
        for (RoomSaveRequestDTO roomDto : hotelDto.getRooms()) {
            Room room = new Room();
            room.setHotel(savedHotel);
            room.setType(roomDto.getType());
            room.setPrice(roomDto.getPrice());
            room.setCount(roomDto.getCount());
            room.setPeople(roomDto.getPeople());
            room.setCheckinTime(roomDto.getCheckinTime());
            room.setCheckoutTime(roomDto.getCheckoutTime());

            Room savedRoom = roomRepository.save(room);

            String imageStr = roomDto.getImage();
            if (imageStr != null && imageStr.startsWith("data:image")) {
                // ✅ 기존 Base64 저장 로직 유지 (로컬에 저장)
                String imageUrl = fileStorageService.saveBase64Image(
                        imageStr,
                        savedHotel.getType() + "/rooms",
                        String.valueOf(savedRoom.getRId())
                );

                if (imageUrl != null) {
                    HotelImage roomImage = new HotelImage();
                    roomImage.setHotel(savedHotel);
                    roomImage.setImageUrl(imageUrl);
                    roomImage.setImageType("room");
                    roomImage.setRoom(savedRoom);
                    roomImage.setFilename(savedHotel.getHId() + "_" + savedRoom.getRId() + ".jpg");
                    hotelImageRepository.save(roomImage);
                }
            }
        }
    }

    // 4. 호텔 대표/서브 이미지 (S3 업로드)
    if (images != null && !images.isEmpty()) {
        List<HotelImage> hotelImages = new ArrayList<>();

        for (int i = 0; i < images.size(); i++) {
            MultipartFile imageFile = images.get(i);
            if (imageFile.isEmpty()) continue;

            try {
                // ✅ S3Uploader 사용
                String imageUrl = s3Uploader.upload(imageFile, savedHotel.getType());

                HotelImage hotelImage = new HotelImage();
                hotelImage.setHotel(savedHotel);
                hotelImage.setFilename(imageFile.getOriginalFilename());
                hotelImage.setImageType(i == 0 ? "main" : "sub");
                hotelImage.setImageUrl(imageUrl);
                hotelImages.add(hotelImage);

            } catch (IOException e) {
                throw new RuntimeException("이미지 업로드 실패: " + imageFile.getOriginalFilename(), e);
            }
        }

        hotelImageRepository.saveAll(hotelImages);
    }

    // 5. 최종 결과 반환
    return ManagerHotelDTO.fromEntity(
            hotelRepository.findById(savedHotel.getHId()).orElseThrow(),
            baseUrl
    );
}


    @Transactional
    public ManagerHotelDTO updateHotel(Long hotelId, HotelUpdateRequestDto dto, UserEntity manager) {
        
        Hotel hotel = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new IllegalArgumentException("해당 호텔을 찾을 수 없습니다."));

        if (!hotel.getUser().getId().equals(manager.getId())) {
            throw new SecurityException("이 호텔을 수정할 권한이 없습니다.");
        }

        // ✅ 이미 승인된 상태면 유지, 그 외는 '대기'로 설정
        if (!"승인".equals(hotel.getStatus())) {
            hotel.setStatus("대기");
        }

        // ✅ 좌표값 검증
        if (dto.getLatitude() != null && dto.getLongitude() != null) {
            double lat = dto.getLatitude();
            double lon = dto.getLongitude();
            if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                throw new IllegalArgumentException("잘못된 좌표값입니다. latitude=" + lat + ", longitude=" + lon);
            }
            hotel.setLatitude(lat);
            hotel.setLongitude(lon);
        }
        // ✅ Room 무결성 검증
        if (dto.getRooms() != null) {
            for (RoomUpdateRequestDto roomDto : dto.getRooms()) {
                if (roomDto.getRId() != null) {
                    Room existing = roomRepository.findById(roomDto.getRId())
                            .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 객실입니다. ID=" + roomDto.getRId()));
                    if (!existing.getHotel().getHId().equals(hotelId)) {
                        throw new SecurityException("이 객실은 해당 호텔에 속하지 않습니다. ID=" + roomDto.getRId());
                    }
                }
            }
        }

        // 호텔 기본 정보 업데이트
        hotel.setHName(dto.getName());
        hotel.setAddress(dto.getLocation());
        hotel.setStar(dto.getStars());
        hotel.setLatitude(dto.getLatitude());
        hotel.setLongitude(dto.getLongitude());

        if (dto.getServiceIds() != null) {
            List<ServiceEntity> services = serviceRepository.findAllById(dto.getServiceIds());
            hotel.setServices(services);
        }

        // 객실 정보 업데이트
        if (dto.getRooms() != null) {
            // 기존 객실 이미지들을 먼저 삭제 (선택적)
            hotel.getRooms().forEach(room -> hotelImageRepository.deleteAll(room.getImages()));
            // 기존 객실 목록 비우기
            roomRepository.deleteAll(hotel.getRooms());
            hotel.getRooms().clear();
            
            for (RoomUpdateRequestDto roomDto : dto.getRooms()) {
                Room room = new Room(); 
                room.setType(roomDto.getType());
                room.setPrice(roomDto.getPrice());
                room.setCount(roomDto.getCount());
                room.setPeople(roomDto.getPeople());
                room.setCheckinTime(roomDto.getCheckinTime());
                room.setCheckoutTime(roomDto.getCheckoutTime());
                room.setHotel(hotel);
                
                // Room을 먼저 저장하여 ID 확보
                Room savedRoom = roomRepository.save(room);

                // 이미지 처리
                String imageStr = roomDto.getImage();
                if (imageStr != null && !imageStr.isBlank()) {
                    String imageUrl = imageStr;
                    //String baseUrl = "http://localhost:8888";
                    if (imageUrl.startsWith(baseUrl)) {
                        imageUrl = imageUrl.substring(baseUrl.length());
                    }

                    if (imageStr.startsWith("data:image")) {
                        // [핵심 수정] 파일명을 roomId로 지정
                        imageUrl = fileStorageService.saveBase64Image(imageStr, hotel.getType() + "/rooms", String.valueOf(savedRoom.getRId()));
                    }
                    
                    HotelImage hotelImage = new HotelImage();
                    hotelImage.setImageUrl(imageUrl);
                    hotelImage.setRoom(savedRoom);
                    hotelImageRepository.save(hotelImage);
                }
                hotel.getRooms().add(savedRoom);
            }
        }

        Hotel savedHotel = hotelRepository.save(hotel);
        return ManagerHotelDTO.fromEntity(savedHotel, baseUrl);
    }

    @Transactional(readOnly = true)
    public ManagerHotelDTO getHotelDetails(Long hotelId, UserEntity manager) {
        Hotel hotel = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new RuntimeException("해당 숙소를 찾을 수 없습니다. ID: " + hotelId));

        if (!hotel.getUser().getId().equals(manager.getId())) {
            throw new SecurityException("이 숙소 정보를 조회할 권한이 없습니다.");
        }
        
        return ManagerHotelDTO.fromEntity(hotel, baseUrl); 
    }

    @Transactional
public void addImagesToHotel(Long hotelId, List<MultipartFile> images, UserEntity manager) {
    Hotel hotel = hotelRepository.findById(hotelId)
            .orElseThrow(() -> new RuntimeException("해당 숙소를 찾을 수 없습니다. ID: " + hotelId));

    // 권한 검증
    if (!hotel.getUser().getId().equals(manager.getId())) {
        throw new SecurityException("이 호텔 이미지를 수정할 권한이 없습니다.");
    }

    // 기존 호텔 이미지(객실 이미지 제외) 삭제
    List<HotelImage> imagesToDelete = hotel.getImages().stream()
            .filter(img -> img.getRoom() == null)
            .collect(Collectors.toList());
    hotelImageRepository.deleteAll(imagesToDelete);

    // ✅ 이미지 업로드 (S3)
    if (images != null && !images.isEmpty()) {
        for (int i = 0; i < images.size(); i++) {
            MultipartFile imageFile = images.get(i);
            if (imageFile.isEmpty()) continue;

            try {
                // ✅ S3Uploader를 이용해 업로드
                String imageUrl = s3Uploader.upload(imageFile, hotel.getType());

                // ✅ DB에 저장할 엔티티 구성
                HotelImage hotelImage = new HotelImage();
                hotelImage.setHotel(hotel);
                hotelImage.setFilename(imageFile.getOriginalFilename());
                hotelImage.setImageType(i == 0 ? "main" : "sub");
                hotelImage.setImageUrl(imageUrl); // S3 업로드 URL 저장

                hotelImageRepository.save(hotelImage);

            } catch (IOException e) {
                throw new RuntimeException("이미지 업로드 실패: " + imageFile.getOriginalFilename(), e);
            }
        }
    }
}


    @Transactional
    public void deleteHotel(Long hotelId, UserEntity manager) {
        Hotel hotel = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new RuntimeException("해당 숙소를 찾을 수 없습니다. ID: " + hotelId));

        if (!hotel.getUser().getId().equals(manager.getId())) {
            throw new SecurityException("이 숙소를 삭제할 권한이 없습니다.");
        }
        
        hotelRepository.delete(hotel);
    }
}
