package com.example.universitystudentregistration.network;

import com.google.gson.annotations.SerializedName;

public class MpesaStatusResponse {
    @SerializedName("id")
    private long id;

    @SerializedName("external_reference")
    private String externalReference;

    @SerializedName("status")
    private String status;

    @SerializedName("mpesa_receipt_number")
    private String mpesaReceiptNumber;

    @SerializedName("user_message")
    private String userMessage;

    @SerializedName("amount")
    private double amount;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public void setExternalReference(String externalReference) {
        this.externalReference = externalReference;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMpesaReceiptNumber() {
        return mpesaReceiptNumber;
    }

    public void setMpesaReceiptNumber(String mpesaReceiptNumber) {
        this.mpesaReceiptNumber = mpesaReceiptNumber;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public void setUserMessage(String userMessage) {
        this.userMessage = userMessage;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }
}
