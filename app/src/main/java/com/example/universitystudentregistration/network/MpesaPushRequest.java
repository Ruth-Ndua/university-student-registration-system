package com.example.universitystudentregistration.network;

import com.google.gson.annotations.SerializedName;

public class MpesaPushRequest {
    @SerializedName("external_reference")
    private String externalReference;

    @SerializedName("phone_number")
    private String phoneNumber;

    @SerializedName("amount")
    private double amount;

    @SerializedName("description")
    private String description;

    public MpesaPushRequest(String externalReference, String phoneNumber, double amount, String description) {
        this.externalReference = externalReference;
        this.phoneNumber = phoneNumber;
        this.amount = amount;
        this.description = description;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public void setExternalReference(String externalReference) {
        this.externalReference = externalReference;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
