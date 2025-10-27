package com.example.backend.admin;

import lombok.Getter;

@Getter
public class RegionalSalesDto {
    private String region;
    private Long totalSales;

    public RegionalSalesDto(String region, Long totalSales) {
        this.region = region;
        this.totalSales = totalSales;
    }
}
