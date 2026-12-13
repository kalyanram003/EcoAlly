package com.backend.ecoally.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PurchaseRequest {

    @NotBlank
    private String itemId;

    /** Ignored: the server price list decides the cost. Kept so old clients still work. */
    private Integer cost;
}
