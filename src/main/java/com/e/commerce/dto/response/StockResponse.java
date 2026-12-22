package com.e.commerce.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class StockResponse {

    private int totalQuantity;
    private int reservedQuantity;
    private int availableQuantity;
}
