package zorro.dimyon.calleridentity.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;

import org.json.JSONException;

import zorro.dimyon.calleridentity.R;
import zorro.dimyon.calleridentity.databinding.ActivitySearchBinding;
import zorro.dimyon.calleridentity.helpers.CallsControlHelper;
import zorro.dimyon.calleridentity.helpers.CustomMethods;
import zorro.dimyon.calleridentity.helpers.RecentSearchHelper;
import zorro.dimyon.calleridentity.views.LiquidGlassCardView;

public class SearchActivity extends AppCompatActivity {

    private static final String TAG = "MADARA";
    private ActivitySearchBinding binding;
    private RecentSearchHelper recentSearchHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivitySearchBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.searchContentRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });

        recentSearchHelper = new RecentSearchHelper(this);
        binding.backBtn.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        binding.searchCcp.registerCarrierNumberEditText(binding.inputPhoneNumberET);

        binding.inputPhoneNumberET.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.clearBtn.setVisibility(s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.clearBtn.setOnClickListener(v -> {
            binding.inputPhoneNumberET.setText("");
            CustomMethods.showKeyBoard(this, binding.inputPhoneNumberET);
        });

        binding.searchActionBtn.setOnClickListener(v -> runSearch());
        binding.inputPhoneNumberET.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                runSearch();
                return true;
            }
            return false;
        });
    }

    private void runSearch() {
        String raw = binding.inputPhoneNumberET.getText().toString().trim();
        if (raw.isEmpty()) {
            Toast.makeText(this, "Enter a phone number", Toast.LENGTH_SHORT).show();
            return;
        }

        String phoneNumber;
        String countryISOCode;
        if (raw.startsWith("+")) {
            phoneNumber = raw.replaceAll("[^+\\d]", "");
            int dialingCountryCode = CustomMethods.getCountryCode(this, phoneNumber);
            if (dialingCountryCode == -1) {
                Toast.makeText(this, "Invalid phone number", Toast.LENGTH_SHORT).show();
                return;
            }
            countryISOCode = CustomMethods.getISOCodeByDialingCode(dialingCountryCode);
        } else {
            String digits = raw.replaceAll("\\D", "");
            if (digits.startsWith("0")) {
                digits = digits.substring(1);
            }
            countryISOCode = binding.searchCcp.getSelectedCountryNameCode();
            phoneNumber = "+" + binding.searchCcp.getSelectedCountryCode() + digits;
        }

        if (!CustomMethods.isValidPhoneNumber(phoneNumber)) {
            Toast.makeText(this, "Invalid phone number", Toast.LENGTH_SHORT).show();
            return;
        }

        CustomMethods.hideKeyboard(this, binding.inputPhoneNumberET);
        binding.numberInfoCard.setVisibility(View.GONE);
        binding.loaderProgressBar.setVisibility(View.VISIBLE);
        binding.searchActionBtn.setEnabled(false);

        final String queryNumber = phoneNumber;
        final String queryIso = countryISOCode;

        CallsControlHelper controlHelper = new CallsControlHelper(this, queryNumber, queryIso);
        controlHelper.getCallerInfo(callerInfo -> {
            if (isFinishing() || isDestroyed()) return;
            binding.loaderProgressBar.setVisibility(View.GONE);
            binding.searchActionBtn.setEnabled(true);
            binding.numberInfoCard.setVisibility(View.VISIBLE);

            try {
                String callerName = queryNumber;
                String address = CustomMethods.getCountryNameByCountryNameCode(queryIso);
                boolean isSpamCall = false;
                String profileLink = "";
                boolean hasKnownName = false;

                if (callerInfo != null) {
                    if (callerInfo.has("callerName") && !callerInfo.getString("callerName").trim().isEmpty()) {
                        callerName = callerInfo.getString("callerName").trim();
                        hasKnownName = !callerName.equals(queryNumber);
                    }
                    if (callerInfo.has("address") && !callerInfo.getString("address").trim().isEmpty()) {
                        address = callerInfo.getString("address").trim();
                    }
                    if (callerInfo.has("callerProfileImageLink")) {
                        profileLink = callerInfo.getString("callerProfileImageLink");
                    }
                    if (callerInfo.has("isSpamCall")) {
                        isSpamCall = callerInfo.getBoolean("isSpamCall");
                    }
                }

                binding.callerNameTV.setText(hasKnownName ? callerName : getString(R.string.lookup_not_found));
                binding.phoneNumberTV.setText(queryNumber);
                binding.callerLocationTV.setText(address);

                if (!profileLink.isEmpty()) {
                    Glide.with(this)
                            .load(profileLink)
                            .placeholder(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24)
                            .error(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24)
                            .into(binding.callerProfileIV);
                } else {
                    binding.callerProfileIV.setImageResource(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24);
                }

                if (isSpamCall) {
                    binding.numberInfoCard.setVariant(LiquidGlassCardView.VARIANT_SPAM);
                    String badge = getString(R.string.spam_badge_prefix);
                    if (callerInfo != null && callerInfo.has("spamType")) {
                        badge += " • " + callerInfo.getString("spamType");
                    }
                    binding.spamInfoTV.setText(badge);
                    binding.spamInfoTV.setBackgroundResource(R.drawable.background_glass_badge_spam);
                } else {
                    binding.numberInfoCard.setVariant(LiquidGlassCardView.VARIANT_CALLER);
                    binding.spamInfoTV.setText(hasKnownName ? R.string.verified_badge : R.string.unknown_badge);
                    binding.spamInfoTV.setBackgroundResource(R.drawable.background_glass_badge_light);
                }

                recentSearchHelper.addSearch(queryNumber, hasKnownName ? callerName : queryNumber, address, isSpamCall);
            } catch (JSONException e) {
                Log.e(TAG, "runSearch: ", e);
                Toast.makeText(this, "Could not parse caller response", Toast.LENGTH_SHORT).show();
            }
        });
    }
}