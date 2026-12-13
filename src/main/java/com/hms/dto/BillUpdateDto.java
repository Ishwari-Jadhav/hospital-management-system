package com.hms.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public class BillUpdateDto {

    private Long billId;

    @NotNull(message = "Medicine charges are required")
    @DecimalMin(value = "0.00", message = "Charges cannot be negative")
    private BigDecimal medicineCharges = BigDecimal.ZERO;

    @NotNull(message = "Other charges are required")
    @DecimalMin(value = "0.00", message = "Charges cannot be negative")
    private BigDecimal otherCharges = BigDecimal.ZERO;

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public BigDecimal getMedicineCharges() {
        return medicineCharges;
    }

    public void setMedicineCharges(BigDecimal medicineCharges) {
        this.medicineCharges = medicineCharges;
    }

    public BigDecimal getOtherCharges() {
        return otherCharges;
    }

    public void setOtherCharges(BigDecimal otherCharges) {
        this.otherCharges = otherCharges;
    }
}
