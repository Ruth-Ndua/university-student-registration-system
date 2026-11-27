package com.example.universitystudentregistration.network;

import com.google.gson.annotations.SerializedName;

public class MpesaPushResponse {
    @SerializedName("id")
    private long id;

    @SerializedName("external_reference")
    private String externalReference;

    @SerializedName("checkout_request_id")
    private String checkoutRequestId;

    @SerializedName("status")
    private String status;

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

    public String getCheckoutRequestId() {
        return checkoutRequestId;
    }

    public void setCheckoutRequestId(String checkoutRequestId) {
        this.checkoutRequestId = checkoutRequestId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
