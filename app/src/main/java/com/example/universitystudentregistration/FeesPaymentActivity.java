package com.example.universitystudentregistration;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.universitystudentregistration.model.Payment;
import com.example.universitystudentregistration.model.Student;
import com.example.universitystudentregistration.network.MpesaApiClient;
import com.example.universitystudentregistration.network.MpesaPushRequest;
import com.example.universitystudentregistration.network.MpesaPushResponse;
import com.example.universitystudentregistration.network.MpesaStatusResponse;
import com.example.universitystudentregistration.util.FirebaseHelper;
import com.example.universitystudentregistration.util.NetworkUtil;
import com.example.universitystudentregistration.util.SharedPrefManager;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FeesPaymentActivity extends AppCompatActivity {

    private static final String TAG = "FeesPaymentActivity";
    private static final String DATABASE_URL = "https://universitystudentregistr-6fc81-default-rtdb.firebaseio.com/";

    private EditText etPhoneNumber, etFeesAmount, etStudentIdNoFees;
    private Button btnMpesaPrompt, btnViewSummary;
    private TextView tvPaymentStatus, tvTransactionCode;
    private LinearLayout layoutPaidSummary;
    private TextView tvTotalFeesPaid, tvLastPaymentDetails;

    private SharedPrefManager sharedPrefManager;
    private FirebaseHelper firebaseHelper;
    private boolean paymentCompleted = false;
    private String lastKnownTransactionCode = "";

    private ValueEventListener paymentStatusListener;
    private DatabaseReference paymentRef;
    private Handler pollingHandler;
    private Runnable pollingRunnable;
    private boolean isPaymentFinalized = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_fees_payment);

        // Handle system window spacing
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );
                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );
                    return insets;
                });

        pollingHandler = new Handler(Looper.getMainLooper());

        // Initialize utilities
        sharedPrefManager = new SharedPrefManager(this);
        firebaseHelper = new FirebaseHelper(this);

        // Connect UI elements
        etPhoneNumber = findViewById(R.id.etPhoneNumber);
        etFeesAmount = findViewById(R.id.etFeesAmount);
        etStudentIdNoFees = findViewById(R.id.etStudentIdNoFees);

        btnMpesaPrompt = findViewById(R.id.btnMpesaPrompt);
        btnViewSummary = findViewById(R.id.btnViewSummary);

        tvPaymentStatus = findViewById(R.id.tvPaymentStatus);
        tvTransactionCode = findViewById(R.id.tvTransactionCode);

        layoutPaidSummary = findViewById(R.id.layoutPaidSummary);
        tvTotalFeesPaid = findViewById(R.id.tvTotalFeesPaid);
        tvLastPaymentDetails = findViewById(R.id.tvLastPaymentDetails);

        // Pre-fill student ID if available
        Student student = sharedPrefManager.getStudent();
        if (student != null) {
            etStudentIdNoFees.setText(student.getIdNo());
            etStudentIdNoFees.setEnabled(false);

            // Pre-fill phone number from last payment if available
            List<Payment> existingPayments = sharedPrefManager.getPayments();
            for (int i = existingPayments.size() - 1; i >= 0; i--) {
                Payment p = existingPayments.get(i);
                if (student.getIdNo().equals(p.getStudentIdNo())
                        && p.getPhoneNumber() != null && !p.getPhoneNumber().isEmpty()) {
                    etPhoneNumber.setText(p.getPhoneNumber());
                    break;
                }
            }
        }

        // Display current fees summary and configure button for new/additional payment
        updatePaymentSummary(student);

        // Initiate or add M-PESA payment on click
        btnMpesaPrompt.setOnClickListener(v -> initiateRealMpesaPayment());

        btnViewSummary.setOnClickListener(v -> {
            if (paymentCompleted) {
                finish(); // Go back to dashboard
            } else {
                Toast.makeText(this, "Please complete payment first", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Calculates the total fees paid and configures the UI.
     * Allows paying again as "Pay Additional Fees" if already paid.
     */
    private void updatePaymentSummary(Student student) {
        if (student == null) {
            if (layoutPaidSummary != null) layoutPaidSummary.setVisibility(View.GONE);
            btnMpesaPrompt.setText("Initiate MPESA Payment");
            btnMpesaPrompt.setEnabled(true);
            tvPaymentStatus.setText("Enter phone number and amount, then tap to initiate payment.");
            tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.darker_gray));
            return;
        }

        List<Payment> payments = sharedPrefManager.getPayments();
        double totalPaid = 0.0;
        int completedCount = 0;
        String latestReceipt = "";

        for (Payment p : payments) {
            if (student.getIdNo().equals(p.getStudentIdNo()) && "completed".equalsIgnoreCase(p.getStatus())) {
                totalPaid += p.getAmount();
                completedCount++;
                if (p.getTransactionCode() != null && !p.getTransactionCode().isEmpty()) {
                    latestReceipt = p.getTransactionCode();
                }
            }
        }

        if (completedCount > 0) {
            paymentCompleted = true;
            lastKnownTransactionCode = latestReceipt;

            if (layoutPaidSummary != null) {
                layoutPaidSummary.setVisibility(View.VISIBLE);
                tvTotalFeesPaid.setText(String.format(Locale.getDefault(), "Total Fees Paid: Kshs %,.2f", totalPaid));
                tvLastPaymentDetails.setText(String.format(Locale.getDefault(),
                        "Completed %d payment(s). Latest receipt: %s", completedCount,
                        latestReceipt.isEmpty() ? "N/A" : latestReceipt));
            }

            btnMpesaPrompt.setText("Pay Additional Fees");
            btnMpesaPrompt.setEnabled(true);
            btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_green_dark));

            tvPaymentStatus.setText("✓ Tuition fees active. Enter an amount below to make an additional payment.");
            tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));

            if (!latestReceipt.isEmpty()) {
                tvTransactionCode.setText("Latest Transaction Code: " + latestReceipt);
                tvTransactionCode.setVisibility(View.VISIBLE);
            }
        } else {
            paymentCompleted = false;
            if (layoutPaidSummary != null) layoutPaidSummary.setVisibility(View.GONE);

            btnMpesaPrompt.setText("Initiate MPESA Payment");
            btnMpesaPrompt.setEnabled(true);
            btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_green_dark));

            tvPaymentStatus.setText("Enter your phone number and amount, then tap to initiate payment.");
            tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.darker_gray));
            tvTransactionCode.setVisibility(View.GONE);
        }
    }

    private void initiateRealMpesaPayment() {
        String phoneNumber = etPhoneNumber.getText().toString().trim();
        String amountStr = etFeesAmount.getText().toString().trim();
        String studentIdNo = etStudentIdNoFees.getText().toString().trim();

        // Validate Phone Number
        if (phoneNumber.isEmpty()) {
            etPhoneNumber.setError("Please enter phone number");
            etPhoneNumber.requestFocus();
            return;
        }

        // Validate Kenyan phone number format
        if (!phoneNumber.matches("^(?:\\+?254|0)?[17]\\d{8}$")) {
            etPhoneNumber.setError("Enter valid Kenyan phone number (e.g., 0712345678 or 254712345678)");
            etPhoneNumber.requestFocus();
            return;
        }

        // Validate Amount
        if (amountStr.isEmpty()) {
            etFeesAmount.setError("Please enter amount");
            etFeesAmount.requestFocus();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
            if (amount <= 0) {
                etFeesAmount.setError("Amount must be greater than 0");
                etFeesAmount.requestFocus();
                return;
            }
            if (amount < 1) {
                etFeesAmount.setError("Minimum amount is Kshs 1");
                etFeesAmount.requestFocus();
                return;
            }
        } catch (NumberFormatException e) {
            etFeesAmount.setError("Invalid amount");
            etFeesAmount.requestFocus();
            return;
        }

        // Validate Student ID
        if (studentIdNo.isEmpty()) {
            etStudentIdNoFees.setError("Please enter student ID number");
            etStudentIdNoFees.requestFocus();
            return;
        }

        if (!studentIdNo.matches("\\d{7,9}")) {
            etStudentIdNoFees.setError("ID Number must contain 7 to 9 digits");
            etStudentIdNoFees.requestFocus();
            return;
        }

        // Check Network Connectivity
        if (!NetworkUtil.isConnected(this)) {
            Toast.makeText(this, "Internet connection required to initiate M-PESA payment", Toast.LENGTH_SHORT).show();
            return;
        }

        // Format phone to 2547XXXXXXXX or 2541XXXXXXXX
        String normalizedPhone = phoneNumber.replaceAll("[^0-9]", "");
        if (normalizedPhone.startsWith("0")) {
            normalizedPhone = "254" + normalizedPhone.substring(1);
        } else if (!normalizedPhone.startsWith("254")) {
            normalizedPhone = "254" + normalizedPhone;
        }

        if (normalizedPhone.length() != 12) {
            etPhoneNumber.setError("Enter a valid Kenyan phone number (12 digits, e.g., 254712345678)");
            etPhoneNumber.requestFocus();
            return;
        }
        final String formattedPhone = normalizedPhone;

        // CRITICAL: Generate a unique external reference for each payment attempt to avoid
        // "already exists and is PENDING / SUCCESS" gateway conflicts.
        final String externalReference = studentIdNo + "-" + System.currentTimeMillis();

        stopOngoingListeners();
        isPaymentFinalized = false;

        btnMpesaPrompt.setEnabled(false);
        btnMpesaPrompt.setText("Sending STK Push...");
        btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_blue_dark));
        tvPaymentStatus.setText("Prompting phone for M-Pesa PIN...");
        tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));

        // 1. Prepare Request to Gateway
        MpesaPushRequest request = new MpesaPushRequest(
                externalReference,
                formattedPhone,
                amount,
                "Tuition Fees - " + studentIdNo
        );

        Log.d(TAG, "Sending STK push: ref=" + externalReference + ", phone=" + formattedPhone + ", amount=" + amount);

        // 2. Call Go Gateway API via Retrofit
        MpesaApiClient.getService().sendSTKPush(MpesaApiClient.API_KEY, request)
                .enqueue(new Callback<MpesaPushResponse>() {
                    @Override
                    public void onResponse(Call<MpesaPushResponse> call, Response<MpesaPushResponse> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            runOnUiThread(() -> {
                                tvPaymentStatus.setText("PIN prompt sent to phone! Enter your M-PESA PIN to complete...");
                                tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));
                                // 3. Attach Firebase Realtime Database Listener & Status Polling
                                startListeningForCompletion(externalReference, studentIdNo, formattedPhone, amount);
                            });
                        } else {
                            String serverErrorMsg = "Failed to initiate payment. Please try again.";
                            try {
                                if (response.errorBody() != null) {
                                    String err = response.errorBody().string();
                                    Log.e(TAG, "STK push error body: " + err);
                                    JSONObject obj = new JSONObject(err);
                                    if (obj.has("error")) {
                                        serverErrorMsg = obj.getString("error");
                                    } else if (obj.has("message")) {
                                        serverErrorMsg = obj.getString("message");
                                    }
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing server error", e);
                            }
                            final String finalErrorMsg = serverErrorMsg;

                            runOnUiThread(() -> {
                                btnMpesaPrompt.setEnabled(true);
                                btnMpesaPrompt.setText(paymentCompleted ? "Pay Additional Fees" : "Retry Payment");
                                btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_red_dark));
                                tvPaymentStatus.setText("Payment Error: " + finalErrorMsg);
                                tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                            });
                        }
                    }

                    @Override
                    public void onFailure(Call<MpesaPushResponse> call, Throwable t) {
                        runOnUiThread(() -> {
                            btnMpesaPrompt.setEnabled(true);
                            btnMpesaPrompt.setText(paymentCompleted ? "Pay Additional Fees" : "Retry Payment");
                            btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_red_dark));
                            tvPaymentStatus.setText("Network error: " + t.getMessage());
                            tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                        });
                    }
                });
    }

    /**
     * Listens to the transaction's unique node in Firebase Realtime Database,
     * and simultaneously polls the Go Gateway REST status endpoint as a fallback.
     */
    private void startListeningForCompletion(String externalReference, String studentIdNo,
                                            String phoneNumber, double amount) {
        stopOngoingListeners();

        // 1. Firebase Listener on /payments/{externalReference}
        paymentRef = FirebaseDatabase.getInstance(DATABASE_URL).getReference("payments").child(externalReference);

        paymentStatusListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (!snapshot.exists() || isPaymentFinalized) return;

                Payment payment = snapshot.getValue(Payment.class);
                if (payment == null) return;

                String status = payment.getStatus();
                if ("completed".equalsIgnoreCase(status)) {
                    String receipt = payment.getTransactionCode();
                    if (receipt == null || receipt.isEmpty()) {
                        receipt = snapshot.child("transactionCode").getValue(String.class);
                    }
                    finalizeSuccessfulPayment(studentIdNo, phoneNumber, amount, receipt);
                } else if ("failed".equalsIgnoreCase(status)) {
                    finalizeFailedPayment("Payment failed or cancelled on phone.");
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Log.e(TAG, "Firebase listener error: " + error.getMessage());
            }
        };

        paymentRef.addValueEventListener(paymentStatusListener);

        // 2. Fallback REST Status Poller (every 3 seconds for up to 60 seconds)
        startStatusPolling(externalReference, studentIdNo, phoneNumber, amount, 0);
    }

    private void startStatusPolling(String externalReference, String studentIdNo,
                                   String phoneNumber, double amount, int attempt) {
        if (isPaymentFinalized || attempt > 20) return;

        pollingRunnable = () -> {
            if (isPaymentFinalized) return;

            MpesaApiClient.getService().getStatus(MpesaApiClient.API_KEY, externalReference)
                    .enqueue(new Callback<MpesaStatusResponse>() {
                        @Override
                        public void onResponse(Call<MpesaStatusResponse> call, Response<MpesaStatusResponse> response) {
                            if (isPaymentFinalized) return;

                            if (response.isSuccessful() && response.body() != null) {
                                MpesaStatusResponse body = response.body();
                                String status = body.getStatus();

                                if ("SUCCESS".equalsIgnoreCase(status)) {
                                    finalizeSuccessfulPayment(studentIdNo, phoneNumber, amount, body.getMpesaReceiptNumber());
                                    return;
                                } else if ("FAILED".equalsIgnoreCase(status)) {
                                    String msg = body.getUserMessage() != null ? body.getUserMessage() : "Payment failed or cancelled.";
                                    finalizeFailedPayment(msg);
                                    return;
                                }
                            }

                            // Keep polling while PENDING
                            startStatusPolling(externalReference, studentIdNo, phoneNumber, amount, attempt + 1);
                        }

                        @Override
                        public void onFailure(Call<MpesaStatusResponse> call, Throwable t) {
                            // Retry poll on network hiccup
                            startStatusPolling(externalReference, studentIdNo, phoneNumber, amount, attempt + 1);
                        }
                    });
        };

        pollingHandler.postDelayed(pollingRunnable, 3000);
    }

    private synchronized void finalizeSuccessfulPayment(String studentIdNo, String phoneNumber,
                                                       double amount, String receipt) {
        if (isPaymentFinalized) return;
        isPaymentFinalized = true;
        stopOngoingListeners();

        final String finalReceipt = (receipt != null && !receipt.isEmpty()) ? receipt : "Confirmed";

        runOnUiThread(() -> {
            paymentCompleted = true;
            lastKnownTransactionCode = finalReceipt;

            // Save payment locally
            Payment localPayment = new Payment(studentIdNo, phoneNumber, amount);
            localPayment.setTransactionCode(finalReceipt);
            localPayment.setStatus("completed");
            localPayment.setTimestamp(String.valueOf(System.currentTimeMillis()));
            sharedPrefManager.savePayment(localPayment);

            // Update /payments/{studentIdNo} in Firebase so student node stays synced
            try {
                FirebaseDatabase.getInstance(DATABASE_URL)
                        .getReference("payments")
                        .child(studentIdNo)
                        .setValue(localPayment);
            } catch (Exception e) {
                Log.e(TAG, "Error updating student payment node in Firebase", e);
            }

            // Update Student status locally
            Student student = sharedPrefManager.getStudent();
            if (student != null) {
                student.setStatus("registered");
                sharedPrefManager.saveStudent(student);
            }

            // Reset amount field so user can enter another amount anytime
            etFeesAmount.setText("");

            // Refresh summary card and button
            updatePaymentSummary(student);

            tvPaymentStatus.setText(String.format(Locale.getDefault(),
                    "✓ Payment of Kshs %,.2f confirmed! Receipt: %s", amount, finalReceipt));
            tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));

            tvTransactionCode.setText("Transaction Code: " + finalReceipt);
            tvTransactionCode.setVisibility(View.VISIBLE);

            btnMpesaPrompt.setEnabled(true);
            btnMpesaPrompt.setText("Pay Additional Fees");
            btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_green_dark));

            Toast.makeText(FeesPaymentActivity.this,
                    String.format(Locale.getDefault(), "Payment of Kshs %,.2f successful!", amount),
                    Toast.LENGTH_LONG).show();
        });
    }

    private synchronized void finalizeFailedPayment(String failureReason) {
        if (isPaymentFinalized) return;
        isPaymentFinalized = true;
        stopOngoingListeners();

        runOnUiThread(() -> {
            btnMpesaPrompt.setEnabled(true);
            btnMpesaPrompt.setText(paymentCompleted ? "Pay Additional Fees" : "Retry Payment");
            btnMpesaPrompt.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_red_dark));
            tvPaymentStatus.setText(failureReason);
            tvPaymentStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        });
    }

    private void stopOngoingListeners() {
        if (pollingHandler != null && pollingRunnable != null) {
            pollingHandler.removeCallbacks(pollingRunnable);
            pollingRunnable = null;
        }

        if (paymentRef != null && paymentStatusListener != null) {
            paymentRef.removeEventListener(paymentStatusListener);
            paymentStatusListener = null;
            paymentRef = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopOngoingListeners();
    }
}
