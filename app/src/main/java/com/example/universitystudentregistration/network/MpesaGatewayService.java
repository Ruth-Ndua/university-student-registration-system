package com.example.universitystudentregistration.network;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface MpesaGatewayService {
    @POST("api/v1/mpesa/stk-push")
    Call<MpesaPushResponse> sendSTKPush(
        @Header("X-API-Key") String apiKey,
        @Body MpesaPushRequest request
    );

    @GET("api/v1/mpesa/status/{external_reference}")
    Call<MpesaStatusResponse> getStatus(
        @Header("X-API-Key") String apiKey,
        @Path("external_reference") String externalReference
    );
}
