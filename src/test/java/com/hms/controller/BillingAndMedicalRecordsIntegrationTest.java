package com.hms.controller;

import com.hms.entity.*;
import com.hms.enums.PaymentMethod;
import com.hms.enums.PaymentStatus;
import com.hms.repository.BillRepository;
import com.hms.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class BillingAndMedicalRecordsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BillRepository billRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    @WithMockUser(username = "admin@hms.com", roles = "ADMIN")
    void itemizedBillingWorkflow_addRemoveItemsAndSettleDemoPayment() throws Exception {
        Bill pendingBill = billRepository.findAll().stream()
                .filter(b -> b.getPaymentStatus() == PaymentStatus.PENDING)
                .findFirst().orElseThrow();

        BigDecimal startingTotal = pendingBill.getTotalAmount(); // $80 + $15 + $10 item = $105.00

        // View bill details page
        mockMvc.perform(get("/admin/bills/" + pendingBill.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/bill-details"))
                .andExpect(content().string(containsString("12-Lead ECG Screening")));

        // Add new item: Chest X-Ray x2 @ $25.00 = $50.00
        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/items")
                        .with(csrf())
                        .param("description", "Chest X-Ray")
                        .param("quantity", "2")
                        .param("unitPrice", "25.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        Bill updated = billRepository.findByIdWithDetails(pendingBill.getId()).orElseThrow();
        assertEquals(startingTotal.add(new BigDecimal("50.00")), updated.getTotalAmount());

        // Printable invoice includes new item
        mockMvc.perform(get("/admin/bills/" + pendingBill.getId() + "/invoice"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chest X-Ray")));

        // Remove the newly added item and verify total reverts
        BillItem xrayItem = updated.getItems().stream()
                .filter(i -> "Chest X-Ray".equals(i.getDescription()))
                .findFirst().orElseThrow();

        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/items/" + xrayItem.getId() + "/delete")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(startingTotal, billRepository.findById(pendingBill.getId()).orElseThrow().getTotalAmount());

        // Record demo payment via UPI -> PAID
        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/pay")
                        .with(csrf())
                        .param("method", PaymentMethod.UPI.name()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        Bill settled = billRepository.findById(pendingBill.getId()).orElseThrow();
        assertEquals(PaymentStatus.PAID, settled.getPaymentStatus());
        assertEquals(1, paymentRepository.findByBillIdOrderByPaidAtDesc(settled.getId()).size());

        // Paid bill cannot have items added or be cancelled
        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/items")
                        .with(csrf())
                        .param("description", "Late Fee")
                        .param("quantity", "1")
                        .param("unitPrice", "10.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/cancel").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    @WithMockUser(username = "admin@hms.com", roles = "ADMIN")
    void cancelPendingBill_blocksSubsequentPayment() throws Exception {
        Bill pendingBill = billRepository.findAll().stream()
                .filter(b -> b.getPaymentStatus() == PaymentStatus.PENDING)
                .findFirst().orElseThrow();

        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/cancel").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertEquals(PaymentStatus.CANCELLED,
                billRepository.findById(pendingBill.getId()).orElseThrow().getPaymentStatus());

        mockMvc.perform(post("/admin/bills/" + pendingBill.getId() + "/pay").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
    }
}
