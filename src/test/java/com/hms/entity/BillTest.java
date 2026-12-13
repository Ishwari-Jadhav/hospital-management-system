package com.hms.entity;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BillTest {

    @Test
    void recalculateTotal_sumsConsultationMedicineAndOtherCharges() {
        Bill bill = new Bill();
        bill.setConsultationFee(new BigDecimal("80.00"));
        bill.setMedicineCharges(new BigDecimal("25.50"));
        bill.setOtherCharges(new BigDecimal("14.50"));

        assertEquals(new BigDecimal("120.00"), bill.getTotalAmount());
    }

    @Test
    void recalculateTotal_handlesNullChargesSafely() {
        Bill bill = new Bill();
        bill.setConsultationFee(new BigDecimal("50.00"));
        bill.setMedicineCharges(null);
        bill.setOtherCharges(null);
        bill.recalculateTotal();

        assertEquals(new BigDecimal("50.00"), bill.getTotalAmount());
    }

    @Test
    void recalculateTotal_includesBillItemLineTotals() {
        Bill bill = new Bill();
        bill.setConsultationFee(new BigDecimal("80.00"));
        bill.getItems().add(new BillItem(bill, "Blood Panel", 2, new BigDecimal("15.00")));
        bill.getItems().add(new BillItem(bill, "ECG Test", 1, new BigDecimal("25.00")));
        bill.recalculateTotal();

        assertEquals(new BigDecimal("135.00"), bill.getTotalAmount());
    }
}
