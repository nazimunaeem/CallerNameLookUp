package zorro.dimyon.calleridentity.activities;

import static zorro.dimyon.calleridentity.helpers.CustomMethods.isValidPhoneNumber;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONException;
import org.json.JSONObject;

import zorro.dimyon.calleridentity.databinding.ActivityLoginBinding;
import zorro.dimyon.calleridentity.helpers.CustomMethods;
import zorro.dimyon.calleridentity.helpers.LoginHelper;
import zorro.dimyon.calleridentity.helpers.LoginSaverPrefHelper;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "MADARA";
    private ActivityLoginBinding binding;
    private LoginSaverPrefHelper loginSaverPrefHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.loginContentRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });

        binding.backBtn.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        loginSaverPrefHelper = new LoginSaverPrefHelper(this);
        binding.ccp.registerCarrierNumberEditText(binding.phoneEditText);

        binding.changeNumberBtn.setOnClickListener(v -> {
            binding.verifyOtpContainer.setVisibility(View.GONE);
            binding.getOtpContainer.setVisibility(View.VISIBLE);
            binding.otpEditText.setText("");
            binding.otpStatusBannerTV.setVisibility(View.GONE);
        });

        binding.getOtpButton.setOnClickListener(v -> requestOtp());
        binding.verifyOtpButton.setOnClickListener(v -> verifyOtp());
    }

    private void setLoading(boolean loading, String message) {
        binding.loginLoadingRow.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (message != null) {
            binding.loginLoadingText.setText(message);
        }
        binding.getOtpButton.setEnabled(!loading);
        binding.verifyOtpButton.setEnabled(!loading);
        binding.phoneEditText.setEnabled(!loading);
        binding.otpEditText.setEnabled(!loading);
    }

    private void requestOtp() {
        int dialingCode = Integer.parseInt(binding.ccp.getSelectedCountryCode());
        String countryNameCode = binding.ccp.getSelectedCountryNameCode();
        String justNumber = binding.phoneEditText.getText().toString().replaceAll("\\D", "");
        if (justNumber.startsWith("0") && justNumber.length() > 7) {
            justNumber = justNumber.substring(1);
        }
        String fullPhoneNumber = "+" + dialingCode + justNumber;

        if (!isValidPhoneNumber(fullPhoneNumber)) {
            Toast.makeText(this, "Invalid phone number", Toast.LENGTH_SHORT).show();
            return;
        }

        CustomMethods.hideKeyboard(this, binding.phoneEditText);
        setLoading(true, "Sending OTP…");

        final String normalizedNumber = justNumber;
        LoginHelper loginHelper = new LoginHelper(this);
        loginHelper.requestOtp(normalizedNumber, dialingCode, countryNameCode, new LoginHelper.OnOTPSentListener() {
            @Override
            public void onSuccess(JSONObject data) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false, "");

                if (data.has("alreadyLoggedIn")) {
                    Toast.makeText(getApplicationContext(), "Logged in successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                binding.getOtpContainer.setVisibility(View.GONE);
                binding.verifyOtpContainer.setVisibility(View.VISIBLE);

                String method = data.optString("method", "");
                String serverMsg = data.optString("message", "");
                String parsedNum = data.optString("parsedPhoneNumber", "");
                StringBuilder info = new StringBuilder();
                if (!serverMsg.isEmpty()) {
                    info.append(serverMsg);
                } else {
                    info.append("OTP request accepted (status ").append(data.optInt("status")).append(")");
                }
                if (!method.isEmpty()) {
                    info.append(" via ").append(method);
                }
                if (!parsedNum.isEmpty()) {
                    info.append(" to ").append(parsedNum);
                }
                String summary = info.toString();
                binding.otpStatusBannerTV.setText(summary);
                binding.otpStatusBannerTV.setVisibility(View.VISIBLE);
                Toast.makeText(LoginActivity.this, summary, Toast.LENGTH_LONG).show();

                String requestId = data.optString("requestId");
                loginSaverPrefHelper.saveOTPRequestId(requestId);
                loginSaverPrefHelper.saveNumber(normalizedNumber);
                loginSaverPrefHelper.saveDialingCode(dialingCode);
                loginSaverPrefHelper.saveCountryNameCode(countryNameCode);
            }

            @Override
            public void onFailure(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false, "");
                Toast.makeText(LoginActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                CustomMethods.errorAlert(LoginActivity.this, "Error", errorMessage, "OK", false);
            }
        });
    }

    private void verifyOtp() {
        String otp = binding.otpEditText.getText().toString().trim();

        if (!CustomMethods.isValidOTP(otp)) {
            Toast.makeText(this, "Invalid OTP", Toast.LENGTH_SHORT).show();
            return;
        }

        CustomMethods.hideKeyboard(this, binding.otpEditText);
        setLoading(true, "Verifying OTP…");

        JSONObject data = new JSONObject();
        try {
            data.put("token", otp);
            data.put("requestId", loginSaverPrefHelper.getOTPRequestId());
            data.put("phoneNumber", loginSaverPrefHelper.getNumber());
            data.put("dialingCode", loginSaverPrefHelper.getDialingCode());
            data.put("countryCode", loginSaverPrefHelper.getCountryNameCode());

            LoginHelper loginHelper = new LoginHelper(this);
            loginHelper.verifyOtp(data, (isVerified, message) -> {
                if (isFinishing() || isDestroyed()) return;
                setLoading(false, "");

                if (isVerified) {
                    loginSaverPrefHelper.saveApiKey(message);
                    Toast.makeText(getApplicationContext(), "OTP verified successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    CustomMethods.errorAlert(this, "Error", message, "OK", false);
                }
            });
        } catch (JSONException e) {
            Log.e(TAG, "verifyOtp: ", e);
            setLoading(false, "");
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show();
            CustomMethods.errorAlert(this, "Error", e.getMessage(), "OK", false);
        }
    }
}