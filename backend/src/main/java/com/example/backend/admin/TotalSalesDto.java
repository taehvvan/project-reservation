package com.example.backend.admin;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class TotalSalesDto {
    private String period;  // YYYY-MM 형식
    private Long totalSales;
    private Long totalCount;
}
