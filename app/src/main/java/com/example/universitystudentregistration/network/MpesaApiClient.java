package com.example.universitystudentregistration.network;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class MpesaApiClient {
    // Deployed Cloud Run URLs:
    // Dev (Live Sandbox): "https://mpesa-dev-488979326359.us-central1.run.app/"
    // Prod: "https://mpesa-prod-488979326359.us-central1.run.app/"
    private static final String BASE_URL = "https://mpesa-dev-488979326359.us-central1.run.app/";
    public static final String API_KEY = "a0aa905d7cb7cff58373ef4342ba485762ed10ed1bb25b97b6e182489a613e0f";
    private static final int MAX_503_RETRIES = 2;

    private static MpesaGatewayService service;

    public static synchronized MpesaGatewayService getService() {
        if (service == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);

            Interceptor retryOn503 = chain -> {
                Request request = chain.request();
                Response response = chain.proceed(request);
                int attempt = 0;
                while (response.code() == 503 && attempt < MAX_503_RETRIES) {
                    attempt++;
                    response.close();
                    try {
                        Thread.sleep(2000L * attempt);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Retry interrupted", e);
                    }
                    response = chain.proceed(request);
                }
                return response;
            };

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(retryOn503)
                    .addInterceptor(logging)
                    .connectTimeout(60, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .writeTimeout(60, TimeUnit.SECONDS)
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
