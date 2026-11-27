# M-Pesa Mobile App Integration Guide (Android Java)

> **Context for LLM / Developer**:  
> This specification documents how to integrate the deployed Go M-Pesa Payment Gateway into the native Android application **`university-student-registration-system`** (written in Java, using Retrofit and Firebase Realtime Database).

---

## Architecture Flow

```text
[FeesPaymentActivity.java]
       │
       │ 1. POST /api/v1/mpesa/stk-push (Sends Student ID, Phone, Amount)
       ▼
[Go M-Pesa Gateway (Cloud Run)]
       │
       │ 2. Initiates STK Push & writes pending record to /payments/{studentIdNo}
       ▼
[Safaricom M-Pesa] ────► [Student Phone enters PIN]
       │
       │ 3. Asynchronous Webhook Callback
       ▼
[Go M-Pesa Gateway]
       │
       │ 4. Updates /payments/{studentIdNo} -> status: "completed", transactionCode: "NL1234..."
       ▼
[Firebase Realtime Database]
       ▲
       │ 5. ValueEventListener triggers in real-time!
[FeesPaymentActivity.java] (Displays Receipt & confirms Registration)
```

---

## 1. Gateway API Specification

### Endpoint: Initiate STK Push
* **Dev URL**: `POST https://mpesa-dev-488979326359.us-central1.run.app/api/v1/mpesa/stk-push`
* **Prod URL**: `POST https://<YOUR_PROD_DEPLOYED_BACKEND_URL>/api/v1/mpesa/stk-push`
* **Headers**:
  * `Content-Type: application/json`
  * `X-API-Key: a0aa905d7cb7cff58373ef4342ba485762ed10ed1bb25b97b6e182489a613e0f`

> [!IMPORTANT]
> **Unique External Reference (`external_reference`):**
> * The `external_reference` field **must be unique** for each student / transaction.
> * Use the student's **Registration Number** (e.g., `"SC211-0045/2022"`) or **National ID Number** (e.g., `"12345678"`).
> * The Go gateway uses this exact reference as the key in Firebase Realtime Database at `/payments/{external_reference}` (matching the mobile app's `/payments/{studentIdNo}` structure).

* **Request Payload**:
  ```json
  {
    "external_reference": "12345678",
    "phone_number": "254701234567",
    "amount": 5000.00,
    "description": "University Registration Fees"
  }
  ```
* **Payload Field Definitions**:
  * `external_reference` (*String, Required*): **Unique** Student ID number or Registration number (e.g. `"12345678"`). Serves as the primary idempotency and database node key.
  * `phone_number` (*String, Required*): Safaricom phone number in `2547XXXXXXXX` or `2541XXXXXXXX` format.
  * `amount` (*Double, Required*): Amount in KES to be billed (e.g. `5000.00`).
  * `description` (*String, Optional*): Narrative displayed on the M-Pesa prompt.
* **Response (`202 Accepted`)**:
  ```json
  {
    "id": 1711234567890,
    "external_reference": "12345678",
    "checkout_request_id": "ws_CO_03062026074701134701343452",
    "status": "PENDING"
  }
  ```

---

## 2. Firebase Realtime Database Schema

When payment is confirmed by Safaricom, the Go gateway automatically updates the exact path your Android app observes:

```text
/payments/{studentIdNo}
  ├── studentIdNo: "12345678"
  ├── phoneNumber: "254701234567"
  ├── amount: 5000.0
  ├── transactionCode: "NL12345678"      <-- M-Pesa Receipt Number
  ├── status: "completed"                <-- Switches from "pending" to "completed"
  └── timestamp: "1711234567000"
```

---

## 3. Java Implementation in Android

### Step 3.1: Create Request and Response DTOs

Create `app/src/main/java/com/example/universitystudentregistration/network/MpesaPushRequest.java`:

```java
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
}
```

Create `app/src/main/java/com/example/universitystudentregistration/network/MpesaPushResponse.java`:

```java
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

    public long getId() { return id; }
    public String getExternalReference() { return externalReference; }
    public String getCheckoutRequestId() { return checkoutRequestId; }
    public String getStatus() { return status; }
}
```

---

### Step 3.2: Create Retrofit API Service & Client

Create `app/src/main/java/com/example/universitystudentregistration/network/MpesaGatewayService.java`:

```java
package com.example.universitystudentregistration.network;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;

public interface MpesaGatewayService {
    @POST("api/v1/mpesa/stk-push")
    Call<MpesaPushResponse> sendSTKPush(
        @Header("X-API-Key") String apiKey,
        @Body MpesaPushRequest request
    );
}
```

Create `app/src/main/java/com/example/universitystudentregistration/network/MpesaApiClient.java`:

```java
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

    public static MpesaGatewayService getService() {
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
```

---

### Step 3.3: Replace Simulation in `FeesPaymentActivity.java`

In `app/src/main/java/com/example/universitystudentregistration/FeesPaymentActivity.java`:

1. **Remove** the mock `simulateAuthorizedPayment()` method.
2. **Replace** with real STK Push initiation and Firebase Realtime Database listening:

```java
import com.example.universitystudentregistration.network.MpesaApiClient;
import com.example.universitystudentregistration.network.MpesaPushRequest;
import com.example.universitystudentregistration.network.MpesaPushResponse;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

// ... inside FeesPaymentActivity ...

private ValueEventListener paymentStatusListener;
private DatabaseReference paymentRef;

private void initiateRealMpesaPayment() {
    String phoneNumber = etPhoneNumber.getText().toString().trim();
    String amountStr = etFeesAmount.getText().toString().trim();
    String studentIdNo = etStudentIdNoFees.getText().toString().trim();

    // Validations (Keep existing phone, amount, student ID regex checks)
    if (phoneNumber.isEmpty() || amountStr.isEmpty() || studentIdNo.isEmpty()) {
        Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
        return;
    }

    double amount = Double.parseDouble(amountStr);

    // Format phone to 2547XXXXXXXX
    String formattedPhone = phoneNumber;
    if (formattedPhone.startsWith("07") || formattedPhone.startsWith("01")) {
        formattedPhone = "254" + formattedPhone.substring(1);
    } else if (formattedPhone.startsWith("+254")) {
        formattedPhone = formattedPhone.substring(1);
    }

    btnMpesaPrompt.setEnabled(false);
    btnMpesaPrompt.setText("Sending STK Push...");
    tvPaymentStatus.setText("Prompting phone for M-Pesa PIN...");
    tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));

    // 1. Prepare Request to Gateway
    // NOTE: external_reference MUST be unique (e.g. Student ID No or Registration No).
    // This value is used by the backend to write to /payments/{studentIdNo} in Realtime DB.
    MpesaPushRequest request = new MpesaPushRequest(
        studentIdNo, // external_reference: unique Student ID No or Reg No
        formattedPhone,
        amount,
        "Tuition Fees - " + studentIdNo
    );

    // 2. Call Go Gateway API
    MpesaApiClient.getService().sendSTKPush(MpesaApiClient.API_KEY, request)
        .enqueue(new Callback<MpesaPushResponse>() {
            @Override
            public void onResponse(Call<MpesaPushResponse> call, Response<MpesaPushResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    runOnUiThread(() -> {
                        tvPaymentStatus.setText("PIN prompt sent to phone! Waiting for confirmation...");
                        // 3. Attach Firebase Realtime Database Listener
                        listenForPaymentCompletion(studentIdNo, formattedPhone, amount);
                    });
                } else {
                    runOnUiThread(() -> {
                        btnMpesaPrompt.setEnabled(true);
                        btnMpesaPrompt.setText("Retry Payment");
                        tvPaymentStatus.setText("Failed to initiate payment. Please try again.");
                        tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    });
                }
            }

            @Override
            public void onFailure(Call<MpesaPushResponse> call, Throwable t) {
                runOnUiThread(() -> {
                    btnMpesaPrompt.setEnabled(true);
                    btnMpesaPrompt.setText("Retry Payment");
                    tvPaymentStatus.setText("Network error: " + t.getMessage());
                    tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                });
            }
        });
}

/**
 * Listens to /payments/{studentIdNo} in Firebase Realtime Database.
 * When Safaricom hits the Go backend webhook, the backend sets status="completed".
 */
private void listenForPaymentCompletion(String studentIdNo, String phoneNumber, double amount) {
    paymentRef = FirebaseDatabase.getInstance().getReference("payments").child(studentIdNo);

    paymentStatusListener = new ValueEventListener() {
        @Override
        public void onDataChange(DataSnapshot snapshot) {
            if (!snapshot.exists()) return;

            Payment payment = snapshot.getValue(Payment.class);
            if (payment == null) return;

            if ("completed".equalsIgnoreCase(payment.getStatus())) {
                // Remove listener once completed
                if (paymentRef != null && paymentStatusListener != null) {
                    paymentRef.removeEventListener(paymentStatusListener);
                }

                String receipt = payment.getTransactionCode();

                runOnUiThread(() -> {
                    tvPaymentStatus.setText("✓ Payment confirmed! Receipt: " + receipt);
                    tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    tvTransactionCode.setText("Transaction Code: " + receipt);
                    tvTransactionCode.setVisibility(View.VISIBLE);

                    btnMpesaPrompt.setText("Payment Completed");
                    btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_green_dark));
                    paymentCompleted = true;

                    // Update Student status locally
                    Student student = sharedPrefManager.getStudent();
                    if (student != null) {
                        student.setStatus("registered");
                        sharedPrefManager.saveStudent(student);
                    }

                    Toast.makeText(FeesPaymentActivity.this, "Payment successful! Registration confirmed.", Toast.LENGTH_LONG).show();
                });
            } else if ("failed".equalsIgnoreCase(payment.getStatus())) {
                runOnUiThread(() -> {
                    btnMpesaPrompt.setEnabled(true);
                    btnMpesaPrompt.setText("Retry Payment");
                    tvPaymentStatus.setText("Payment failed or cancelled on phone.");
                    tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                });
            }
        }

        @Override
        public void onCancelled(DatabaseError error) {
            Log.e("FeesPayment", "Firebase listener error: " + error.getMessage());
        }
    };

    paymentRef.addValueEventListener(paymentStatusListener);
}

@Override
protected void onDestroy() {
    super.onDestroy();
    if (paymentRef != null && paymentStatusListener != null) {
        paymentRef.removeEventListener(paymentStatusListener);
    }
}
```

---

## 4. Verification Checklist for the Mobile App

1. **Permissions**: Ensure `android.permission.INTERNET` is in `AndroidManifest.xml`.
2. **Cleartext Traffic**: If testing with non-HTTPS URLs (e.g. `http://`), set `android:usesCleartextTraffic="true"` in the `<application>` tag (not needed once deployed to Cloud Run with HTTPS).
3. **API Key**: `MpesaApiClient.API_KEY` is already populated with your live development API key (`a0aa905d7cb7cff58373ef4342ba485762ed10ed1bb25b97b6e182489a613e0f`). Ensure the mobile app sends it via the `X-API-Key` HTTP header.
