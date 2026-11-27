package com.example.universitystudentregistration.network;

import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class MpesaApiClient {
    // Deployed Cloud Run URLs:
    // Dev (Live Sandbox): "https://mpesa-dev-488979326359.us-central1.run.app/"
    // Prod: "https://mpesa-prod-488979326359.us-central1.run.app/"
    private static final String BASE_URL = "https://mpesa-dev-488979326359.us-central1.run.app/";
    public static final String API_KEY = "a0aa905d7cb7cff58373ef4342ba485762ed10ed1bb25b97b6e182489a613e0f";

    private static MpesaGatewayService service;

    public static synchronized MpesaGatewayService getService() {
        if (service == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(logging)
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .build();

            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();

            service = retrofit.create(MpesaGatewayService.class);
        }
        return service;
    }
}
