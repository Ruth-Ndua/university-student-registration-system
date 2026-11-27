
package com.example.universitystudentregistration;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.universitystudentregistration.model.Student;
import com.example.universitystudentregistration.util.FirebaseHelper;
import com.example.universitystudentregistration.util.NetworkUtil;
import com.example.universitystudentregistration.util.SharedPrefManager;

public class MainActivity extends AppCompatActivity {

    private boolean isLoginMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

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

        // Connect the department and course dropdowns
        Spinner spDepartment = findViewById(R.id.spDepartment);
        Spinner spCourse = findViewById(R.id.spCourse);

        // Populate the Department dropdown
        ArrayAdapter<CharSequence> departmentAdapter =
                ArrayAdapter.createFromResource(
                        this,
                        R.array.departments,
                        android.R.layout.simple_spinner_item
                );

        departmentAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spDepartment.setAdapter(departmentAdapter);

        // Update courses based on the selected department
        spDepartment.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        int courseArrayId;

                        switch (position) {

                            case 0:
                                courseArrayId = R.array.technology_courses;
                                break;

                            case 1:
                                courseArrayId = R.array.engineering_courses;
                                break;

                            case 2:
                                courseArrayId = R.array.commerce_courses;
                                break;

                            case 3:
                                courseArrayId = R.array.nursing_courses;
                                break;

                            case 4:
                                courseArrayId = R.array.food_science_courses;
                                break;

                            default:
                                courseArrayId = R.array.technology_courses;
                                break;
                        }

                        ArrayAdapter<CharSequence> courseAdapter =
                                ArrayAdapter.createFromResource(
                                        MainActivity.this,
                                        courseArrayId,
                                        android.R.layout.simple_spinner_item
                                );

                        courseAdapter.setDropDownViewResource(
                                android.R.layout.simple_spinner_dropdown_item
                        );

                        spCourse.setAdapter(courseAdapter);
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                        // No department selected
                    }
                });

        // Connect the Register/Login button
        Button btnRegister = findViewById(R.id.btnRegister);
        TextView tvToggleMode = findViewById(R.id.tvToggleMode);

        // Initialize utilities
        sharedPrefManager = new SharedPrefManager(this);
        firebaseHelper = new FirebaseHelper(this);

        // Check if we should show login screen (from logout)
        boolean showLogin = getIntent().getBooleanExtra("show_login", false);

        // Check if student already registered - auto-login (unless show_login flag is set)
        Student existingStudent = sharedPrefManager.getStudent();
        if (existingStudent != null && !showLogin) {
            // Student already registered, go to dashboard
            Intent intent = new Intent(this, DashboardActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        // If show_login is true and student exists, switch to login mode but DON'T pre-fill ID
        // This allows different users to log in
        if (showLogin && existingStudent != null) {
            isLoginMode = true;
            // Don't pre-fill ID - allow different users to log in
        }

        // Update UI for the current mode (registration or login)
        updateUIForMode();

        // Set initial button click listener based on mode
        updateButtonListener(btnRegister);

        // Toggle mode click listener
        tvToggleMode.setOnClickListener(v -> {
            isLoginMode = !isLoginMode;
            updateUIForMode();
            updateButtonListener(btnRegister);
        });

        // Pre-fill student ID from payment activity if provided
        String studentIdFromPayment = getIntent().getStringExtra("student_id_no");
        if (studentIdFromPayment != null && !studentIdFromPayment.isEmpty()) {
            EditText etIdNo = findViewById(R.id.etIdNo);
            etIdNo.setText(studentIdFromPayment);
            etIdNo.setEnabled(false);
        }
    }

    private SharedPrefManager sharedPrefManager;
    private FirebaseHelper firebaseHelper;

    private void updateUIForMode() {
        TextView tvHeading = findViewById(R.id.tvHeading);
        TextView tvSubtitle = findViewById(R.id.tvSubtitle);
        TextView tvToggleMode = findViewById(R.id.tvToggleMode);
        EditText etFullNames = findViewById(R.id.etFullNames);
        EditText etRegistrationNumber = findViewById(R.id.etRegistrationNumber);
        RadioGroup rgGender = findViewById(R.id.rgGender);
        Spinner spDepartment = findViewById(R.id.spDepartment);
        Spinner spCourse = findViewById(R.id.spCourse);
        Button btnAction = findViewById(R.id.btnRegister);

        if (isLoginMode) {
            tvHeading.setText("Student Login");
            tvSubtitle.setText("Enter your ID Number and Registration Number to login.");
            btnAction.setText("Login");
            tvToggleMode.setText("Don't have an account? Register");
            
            // Hide registration-only fields but KEEP registration number visible for login
            etFullNames.setVisibility(View.GONE);
            rgGender.setVisibility(View.GONE);
            spDepartment.setVisibility(View.GONE);
            spCourse.setVisibility(View.GONE);
            
            // Keep registration number visible for login validation
            etRegistrationNumber.setVisibility(View.VISIBLE);
            
            // Update hints
            findViewById(R.id.tvFullNamesLabel).setVisibility(View.GONE);
            findViewById(R.id.tvRegNumberLabel).setVisibility(View.VISIBLE);
            findViewById(R.id.tvGenderLabel).setVisibility(View.GONE);
            findViewById(R.id.tvDepartmentLabel).setVisibility(View.GONE);
            findViewById(R.id.tvCourseLabel).setVisibility(View.GONE);
        } else {
            tvHeading.setText("Student Registration");
            tvSubtitle.setText("Please enter your details to register.");
            tvToggleMode.setText("Already registered? Login");
            btnAction.setText("Register");
            
            // Show all fields
            etFullNames.setVisibility(View.VISIBLE);
            etRegistrationNumber.setVisibility(View.VISIBLE);
            rgGender.setVisibility(View.VISIBLE);
            spDepartment.setVisibility(View.VISIBLE);
            spCourse.setVisibility(View.VISIBLE);
            
            findViewById(R.id.tvFullNamesLabel).setVisibility(View.VISIBLE);
            findViewById(R.id.tvRegNumberLabel).setVisibility(View.VISIBLE);
            findViewById(R.id.tvGenderLabel).setVisibility(View.VISIBLE);
            findViewById(R.id.tvDepartmentLabel).setVisibility(View.VISIBLE);
            findViewById(R.id.tvCourseLabel).setVisibility(View.VISIBLE);
        }
    }

    private void updateButtonListener(Button btnAction) {
        btnAction.setOnClickListener(v -> {
            if (isLoginMode) {
                validateLogin();
            } else {
                validateRegistration();
            }
        });
    }

    // Validate student login details
    private void validateLogin() {
        EditText etIdNo = findViewById(R.id.etIdNo);
        EditText etRegNo = findViewById(R.id.etRegistrationNumber);

        String idNo = etIdNo.getText().toString().trim();
        String regNo = etRegNo.getText().toString().trim();

        // Validate ID Number: 8 or 9 digits
        if (!idNo.matches("\\d{8,9}")) {
            etIdNo.setError("ID Number must contain 8 or 9 digits");
            etIdNo.requestFocus();
            return;
        }

        // Validate Registration Number
        if (regNo.isEmpty()) {
            etRegNo.setError("Please enter your registration number");
            etRegNo.requestFocus();
            return;
        }

        if (!regNo.matches("[A-Za-z]\\d{3}-\\d{2}-\\d{4}/\\d{4}")) {
            etRegNo.setError("Use format: C026-01-0777/2024");
            etRegNo.requestFocus();
            return;
        }

        // Check if student exists locally first (match both ID and registration number)
        Student student = sharedPrefManager.getStudent();
        if (student != null && student.getIdNo().equals(idNo) && student.getRegistrationNumber().equals(regNo)) {
            // Login successful - local data found
            Toast.makeText(this, "Login successful! Welcome back, " + student.getFullNames().split("\\s+")[0], Toast.LENGTH_LONG).show();
            Intent intent = new Intent(this, DashboardActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        // Not found locally - try Firebase (handles reinstall case)
        if (NetworkUtil.isConnected(this)) {
            Toast.makeText(this, "Looking up your registration in database...", Toast.LENGTH_SHORT).show();
            firebaseHelper.findStudentByIdAndRegNo(idNo, regNo, new FirebaseHelper.OnStudentFoundListener() {
                @Override
                public void onFound(Student foundStudent) {
                    runOnUiThread(() -> {
                        // Save student to local preferences
                        sharedPrefManager.saveStudent(foundStudent);

                        // Restore all student activities from Firebase (book requests, hostel info, payments)
                        firebaseHelper.restoreStudentData(idNo, new FirebaseHelper.OnDataRestoredListener() {
                            @Override
                            public void onRestored(boolean success, String message) {
                                if (success) {
                                    Toast.makeText(MainActivity.this, "All your data restored from database", Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(MainActivity.this, "Partial data restored: " + message, Toast.LENGTH_SHORT).show();
                                }
                                // Navigate to Dashboard AFTER data is restored
                                Toast.makeText(MainActivity.this, "Login successful! Welcome back, " + foundStudent.getFullNames().split("\\s+")[0], Toast.LENGTH_LONG).show();
                                Intent intent = new Intent(MainActivity.this, DashboardActivity.class);
                                startActivity(intent);
                                finish();
                            }
                        });
                    });
                }

                @Override
                public void onNotFound(String message) {
                    runOnUiThread(() -> {
                        etIdNo.setError("No registration found with these details. Please register first.");
                        etIdNo.requestFocus();
                        Toast.makeText(MainActivity.this, "Student not found. Please register first.", Toast.LENGTH_LONG).show();
                    });
                }
            });
        } else {
            etIdNo.setError("No registration found locally. Connect to internet to sync.");
            etIdNo.requestFocus();
            Toast.makeText(this, "Offline mode - student data not found locally. Connect to internet to sync.", Toast.LENGTH_LONG).show();
        }
    }

    // Validate student registration details
    private void validateRegistration() {

        EditText etFullNames = findViewById(R.id.etFullNames);
        EditText etIdNo = findViewById(R.id.etIdNo);
        EditText etRegistrationNumber =
                findViewById(R.id.etRegistrationNumber);

        RadioGroup rgGender = findViewById(R.id.rgGender);
        Spinner spDepartment = findViewById(R.id.spDepartment);
        Spinner spCourse = findViewById(R.id.spCourse);

        // Retrieve entered values
        String fullNames = etFullNames.getText().toString().trim();
        String idNo = etIdNo.getText().toString().trim();
        String registrationNumber =
                etRegistrationNumber.getText().toString().trim();
        String department = spDepartment.getSelectedItem().toString();
        String course = spCourse.getSelectedItem().toString();

        // Validate Full Names: exactly three names
        String[] names = fullNames.split("\\s+");

        if (names.length != 3 ||
                fullNames.isEmpty()) {

            etFullNames.setError(
                    "Please enter exactly three names"
            );
            etFullNames.requestFocus();
            return;
        }

        // Ensure names contain valid letters
        for (String name : names) {

            if (!name.matches("[\\p{L}]+(?:[-'][\\p{L}]+)*")) {

                etFullNames.setError(
                        "Names should contain letters only"
                );
                etFullNames.requestFocus();
                return;
            }
        }

        // Validate ID Number: 8 or 9 digits
        if (!idNo.matches("\\d{8,9}")) {

            etIdNo.setError(
                    "ID Number must contain 8 or 9 digits"
            );
            etIdNo.requestFocus();
            return;
        }

        // Validate Registration Number
        // Expected format: C026-01-0777/2024
        if (!registrationNumber.matches(
                "[A-Za-z]\\d{3}-\\d{2}-\\d{4}/\\d{4}")) {

            etRegistrationNumber.setError(
                    "Use format: C026-01-0777/2024"
            );
            etRegistrationNumber.requestFocus();
            return;
        }

        // Validate Gender
        if (rgGender.getCheckedRadioButtonId() == -1) {

            Toast.makeText(
                    this,
                    "Please select your gender",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        String gender = rgGender.getCheckedRadioButtonId() == R.id.rbMale ? "Male" : "Female";

        // Check ID uniqueness - student ID must be unique
        if (NetworkUtil.isConnected(MainActivity.this)) {
            firebaseHelper.checkStudentIdExists(idNo, new FirebaseHelper.OnIdCheckListener() {
                @Override
                public void onExists(boolean exists) {
                    runOnUiThread(() -> {
                        if (exists) {
                            etIdNo.setError("This ID number is already registered. Each student can register only once.");
                            etIdNo.requestFocus();
                            return;
                        }
                        proceedWithRegistration(fullNames, idNo, registrationNumber, gender, department, course);
                    });
                }
            });
        } else {
            // Offline - check local SharedPreferences
            Student existingLocal = sharedPrefManager.getStudent();
            if (existingLocal != null && existingLocal.getIdNo().equals(idNo)) {
                etIdNo.setError("This ID number is already registered locally.");
                etIdNo.requestFocus();
                return;
            }
            proceedWithRegistration(fullNames, idNo, registrationNumber, gender, department, course);
        }
    }

    private void proceedWithRegistration(String fullNames, String idNo, String registrationNumber,
                                          String gender, String department, String course) {
        // All validation checks have passed - create student object
        Student student = new Student(fullNames, idNo, registrationNumber, gender, department, course);

        // Save locally first
        sharedPrefManager.saveStudent(student);

        // Save to Firebase (handles offline automatically)
        firebaseHelper.saveStudent(student, new FirebaseHelper.OnFirebaseOperationListener() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    String statusMsg = NetworkUtil.isConnected(MainActivity.this) ?
                            "Registration successful! Welcome to your dashboard." :
                            "Registration saved offline. Will sync when online. Welcome to your dashboard.";
                    Toast.makeText(MainActivity.this, statusMsg, Toast.LENGTH_LONG).show();

                    // Navigate to Dashboard
                    Intent intent = new Intent(MainActivity.this, DashboardActivity.class);
                    startActivity(intent);
                    finish();
                });
            }

            @Override
            public void onFailure(String errorMessage) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Registration saved locally. Will sync when connection is stable.", Toast.LENGTH_LONG).show();
                    // Navigate to Dashboard since student was saved locally and queued for offline sync
                    Intent intent = new Intent(MainActivity.this, DashboardActivity.class);
                    startActivity(intent);
                    finish();
                });
            }
        });
    }
}
