package com.example.backend;

import com.example.backend.search.HotelExcelService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;

import java.io.IOException;

@Component
@Profile("local")
public class ExcelImportRunner implements CommandLineRunner {

    private final HotelExcelService hotelExcelService;
    
    @Autowired
    public ExcelImportRunner(@Lazy HotelExcelService hotelExcelService) {
        this.hotelExcelService = hotelExcelService;
    }

    @Override
    public void run(String... args) {
        // 파일 경로와 타입을 배열로 관리
        String[][] files = {
            {"Busan_Guesthouse.xlsx", "Guesthouse"},
            {"Busan_Hotel.xlsx", "Hotel"},
            {"Busan_Motel.xlsx", "Motel"},

            {"Gangneung_Guesthouse.xlsx", "Guesthouse"},
            {"Gangneung_Hanok.xlsx", "Hanok"},
            {"Gangneung_Hotel.xlsx", "Hotel"},

            {"Incheon_Hotel.xlsx", "Hotel"},
            {"Incheon_Motel.xlsx", "Motel"},

            {"Jeju_Hotel.xlsx", "Hotel"},
            {"Jeju_Motel.xlsx", "Motel"},
            {"Jeju_Pension.xlsx", "Pension"},

            {"Seoul_Guesthouse.xlsx", "Guesthouse"},
            {"Seoul_Hanok.xlsx", "Hanok"},
            {"Seoul_Hotel.xlsx", "Hotel"},
            {"Seoul_Motel.xlsx", "Motel"},

            {"Sokcho_Hotel.xlsx", "Hotel"},
            {"Sokcho_Motel.xlsx", "Motel"}
        };

        try {
            for (String[] file : files) {
                hotelExcelService.importHotelsFromExcel(file[0], file[1]);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
