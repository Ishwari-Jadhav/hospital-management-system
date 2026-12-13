package com.hms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class DoctorProfileDto {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100)
    private String fullName;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "Please enter a valid phone number")
    private String phone;

    @NotBlank(message = "Available days are required")
    private String availableDays;

    @NotBlank(message = "Available time slot is required")
    private String availableTimeSlot;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAvailableDays() {
        return availableDays;
    }

    public void setAvailableDays(String availableDays) {
        this.availableDays = availableDays;
    }

    public String getAvailableTimeSlot() {
        return availableTimeSlot;
    }

    public void setAvailableTimeSlot(String availableTimeSlot) {
        this.availableTimeSlot = availableTimeSlot;
    }
}
