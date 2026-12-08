package zorro.dimyon.calleridentity.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import com.bumptech.glide.Glide;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

import zorro.dimyon.calleridentity.R;
import zorro.dimyon.calleridentity.databinding.ActivityMainBinding;
import zorro.dimyon.calleridentity.helpers.CallsControlHelper;
import zorro.dimyon.calleridentity.helpers.CustomMethods;
import zorro.dimyon.calleridentity.helpers.LoginSaverPrefHelper;
import zorro.dimyon.calleridentity.helpers.RecentSearchHelper;
import zorro.dimyon.calleridentity.views.LiquidGlassCardView;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MADARA";
    private static final int CALL_SCREENING_REQUEST_ID = 153;
    private static final int PERMISSIONS_REQUEST_CODE = 4556;
    private static final int OVERLAY_PERMISSION_REQUEST_CODE = 9786;

    private static final String[] REQUIRED_PERMISSIONS = {
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.CALL_PHONE
    };

    private ActivityMainBinding binding;
    private RecentSearchHelper recentSearchHelper;
    private String lastSearchedNumber = "";
    private boolean hasPromptedPermissionsOnLaunch = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.contentRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });

        recentSearchHelper = new RecentSearchHelper(this);

        setupActions();
        setupInlineSearch();

        if (!hasPromptedPermissionsOnLaunch && !areAllPermissionsGranted()) {
            hasPromptedPermissionsOnLaunch = true;
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, PERMISSIONS_REQUEST_CODE);
        }
    }

    private void setupActions() {
        binding.loginWithOtpBtn.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
        binding.settingBtn.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        binding.spamStatusTile.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        binding.popupStatusTile.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        binding.grantPermissionsBtn.setOnClickListener(v -> checkAndRequestPermissions());

        binding.clearRecentBtn.setOnClickListener(v -> {
            recentSearchHelper.clear();
            renderRecentSearches();
        });

        binding.dismissResultBtn.setOnClickListener(v -> {
            binding.numberInfoCard.setVisibility(View.GONE);
            updateEmptyHintVisibility();
        });

        binding.resultCopyBtn.setOnClickListener(v -> {
            if (lastSearchedNumber.isEmpty()) return;
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Phone Number", lastSearchedNumber));
                Toast.makeText(this, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show();
            }
        });

        binding.resultCallBtn.setOnClickListener(v -> {
            if (lastSearchedNumber.isEmpty()) return;
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(lastSearchedNumber)));
            startActivity(dialIntent);
        });
    }

    private void setupInlineSearch() {
        binding.homeCcp.registerCarrierNumberEditText(binding.inputPhoneNumberET);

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

        binding.searchBtn.setOnClickListener(v -> performLookup());

        binding.inputPhoneNumberET.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                performLookup();
                return true;
            }
            return false;
        });
    }

    private void performLookup() {
        String rawInput = binding.inputPhoneNumberET.getText() != null
                ? binding.inputPhoneNumberET.getText().toString().trim()
                : "";
        if (rawInput.isEmpty()) {
            Toast.makeText(this, "Enter a phone number to search", Toast.LENGTH_SHORT).show();
            return;
        }

        String phoneNumber;
        String countryISOCode;

        if (rawInput.startsWith("+")) {
            phoneNumber = rawInput.replaceAll("[^+\\d]", "");
            int dialingCode = CustomMethods.getCountryCode(this, phoneNumber);
            if (dialingCode == -1) {
                Toast.makeText(this, "Invalid phone number", Toast.LENGTH_SHORT).show();
                return;
            }
            countryISOCode = CustomMethods.getISOCodeByDialingCode(dialingCode);
        } else {
            String digits = rawInput.replaceAll("\\D", "");
            if (digits.startsWith("0")) {
                digits = digits.substring(1);
            }
            countryISOCode = binding.homeCcp.getSelectedCountryNameCode();
            String dialCode = binding.homeCcp.getSelectedCountryCode();
            phoneNumber = "+" + dialCode + digits;
        }

        if (!CustomMethods.isValidPhoneNumber(phoneNumber)) {
            Toast.makeText(this, "Invalid phone number", Toast.LENGTH_SHORT).show();
            return;
        }

        CustomMethods.hideKeyboard(this, binding.inputPhoneNumberET);
        binding.lookupEmptyCard.setVisibility(View.GONE);
        binding.numberInfoCard.setVisibility(View.GONE);
        binding.lookupLoadingCard.setVisibility(View.VISIBLE);
        binding.searchBtn.setEnabled(false);

        final String queryNumber = phoneNumber;
        final String queryIso = countryISOCode;
        lastSearchedNumber = queryNumber;

        CallsControlHelper controlHelper = new CallsControlHelper(this, queryNumber, queryIso);
        controlHelper.getCallerInfo(callerInfo -> {
            if (isFinishing() || isDestroyed()) return;
            binding.lookupLoadingCard.setVisibility(View.GONE);
            binding.searchBtn.setEnabled(true);

            LoginSaverPrefHelper prefHelper = new LoginSaverPrefHelper(this);
            if (prefHelper.getApiKey().isEmpty()) {
                Toast.makeText(this, "Session expired. Please sign in with OTP again.", Toast.LENGTH_LONG).show();
                refreshAuthUi();
                return;
            }

            bindLookupResult(callerInfo, queryNumber, queryIso);
        });
    }

    private void bindLookupResult(JSONObject callerInfo, String phoneNumber, String countryISOCode) {
        String defaultLocation = CustomMethods.getCountryNameByCountryNameCode(countryISOCode);
        String callerName = phoneNumber;
        String address = defaultLocation;
        boolean isSpamCall = false;
        String spamType = "";
        int spamScore = 0;
        String profileImageLink = "";
        boolean hasKnownName = false;

        try {
            if (callerInfo != null) {
                if (callerInfo.has("callerName") && !callerInfo.getString("callerName").trim().isEmpty()) {
                    callerName = callerInfo.getString("callerName").trim();
                    hasKnownName = !callerName.equals(phoneNumber);
                }
                if (callerInfo.has("address") && !callerInfo.getString("address").trim().isEmpty()) {
                    address = callerInfo.getString("address").trim();
                }
                if (callerInfo.has("callerProfileImageLink")) {
                    profileImageLink = callerInfo.getString("callerProfileImageLink");
                }
                if (callerInfo.has("isSpamCall")) {
                    isSpamCall = callerInfo.getBoolean("isSpamCall");
                }
                if (callerInfo.has("spamType")) {
                    spamType = callerInfo.getString("spamType");
                }
                if (callerInfo.has("spamScore")) {
                    spamScore = callerInfo.getInt("spamScore");
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "bindLookupResult: ", e);
            Toast.makeText(this, "Could not parse caller response", Toast.LENGTH_SHORT).show();
        }

        binding.callerNameTV.setText(hasKnownName ? callerName : getString(R.string.lookup_not_found));
        binding.phoneNumberTV.setText(phoneNumber);
        binding.callerLocationTV.setText(address);

        if (!profileImageLink.isEmpty()) {
            Glide.with(this)
                    .load(profileImageLink)
                    .placeholder(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24)
                    .error(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24)
                    .into(binding.callerProfileIV);
        } else {
            binding.callerProfileIV.setImageResource(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24);
        }

        if (isSpamCall) {
            binding.numberInfoCard.setVariant(LiquidGlassCardView.VARIANT_SPAM);
            String badge = getString(R.string.spam_badge_prefix);
            if (!spamType.isEmpty()) {
                badge += " • " + spamType;
            }
            binding.resultBadgeTV.setText(badge);
            binding.resultBadgeTV.setBackgroundResource(R.drawable.background_glass_badge_spam);

            if (spamScore > 0) {
                binding.spamScoreTV.setText(getString(R.string.spam_score_label, spamScore));
                binding.spamScoreTV.setVisibility(View.VISIBLE);
            } else {
                binding.spamScoreTV.setVisibility(View.GONE);
            }
        } else {
            binding.numberInfoCard.setVariant(LiquidGlassCardView.VARIANT_CALLER);
            binding.resultBadgeTV.setText(hasKnownName ? R.string.verified_badge : R.string.unknown_badge);
            binding.resultBadgeTV.setBackgroundResource(R.drawable.background_glass_badge_light);
            binding.spamScoreTV.setVisibility(View.GONE);
        }

        binding.numberInfoCard.setAlpha(0f);
        binding.numberInfoCard.setTranslationY(14f);
        binding.numberInfoCard.setVisibility(View.VISIBLE);
        binding.numberInfoCard.animate().alpha(1f).translationY(0f).setDuration(220).start();

        recentSearchHelper.addSearch(phoneNumber, hasKnownName ? callerName : phoneNumber, address, isSpamCall);
        renderRecentSearches();
    }

    private void renderRecentSearches() {
        List<RecentSearchHelper.RecentItem> items = recentSearchHelper.getRecentSearches();
        binding.recentSearchesList.removeAllViews();

        if (items.isEmpty()) {
            binding.recentSearchesContainer.setVisibility(View.GONE);
        } else {
            binding.recentSearchesContainer.setVisibility(View.VISIBLE);
            LayoutInflater inflater = LayoutInflater.from(this);
            for (RecentSearchHelper.RecentItem item : items) {
                View row = inflater.inflate(R.layout.item_recent_search, binding.recentSearchesList, false);
                View dot = row.findViewById(R.id.recentStatusDot);
                TextView nameTV = row.findViewById(R.id.recentNameTV);
                TextView subTV = row.findViewById(R.id.recentSubtitleTV);

                dot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(
                        this, item.isSpam ? R.color.brand_danger : R.color.brand_emerald
                )));
                nameTV.setText(item.callerName);
                String subtitle = item.address.isEmpty() ? item.phoneNumber : (item.phoneNumber + " • " + item.address);
                subTV.setText(subtitle);

                row.setOnClickListener(v -> {
                    binding.inputPhoneNumberET.setText(item.phoneNumber);
                    binding.inputPhoneNumberET.setSelection(item.phoneNumber.length());
                    performLookup();
                });
                binding.recentSearchesList.addView(row);
            }
        }
        updateEmptyHintVisibility();
    }

    private void updateEmptyHintVisibility() {
        boolean hasResult = binding.numberInfoCard.getVisibility() == View.VISIBLE;
        boolean isLoading = binding.lookupLoadingCard.getVisibility() == View.VISIBLE;
        boolean hasRecent = binding.recentSearchesContainer.getVisibility() == View.VISIBLE;
        binding.lookupEmptyCard.setVisibility(!hasResult && !isLoading && !hasRecent ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAuthUi();
        refreshStatusIndicators();
        renderRecentSearches();
    }

    private void refreshAuthUi() {
        LoginSaverPrefHelper loginPrefHelper = new LoginSaverPrefHelper(this);
        boolean loggedIn = !loginPrefHelper.getApiKey().isEmpty();

        binding.loginPromptContainer.setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        binding.afterLoginDesignContainer.setVisibility(loggedIn ? View.VISIBLE : View.GONE);
    }

    private void refreshStatusIndicators() {
        boolean ready = isFullyConfigured();
        binding.headerStatusText.setText(ready ? R.string.protection_active : R.string.protection_needs_setup);
        binding.headerStatusDot.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(
                this, ready ? R.color.brand_emerald : R.color.brand_danger
        )));
        binding.permissionBannerCard.setVisibility(ready ? View.GONE : View.VISIBLE);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        boolean blockAll = prefs.getBoolean("block_all_spammers", false);
        boolean blockTop = prefs.getBoolean("block_top_spammers", false);
        binding.spamStatusValueTV.setText((blockAll || blockTop) ? R.string.status_on : R.string.status_off);
        binding.spamStatusValueTV.setTextColor(ContextCompat.getColor(
                this, (blockAll || blockTop) ? R.color.brand_emerald : R.color.text_secondary
        ));

        boolean overlayAllowed = Settings.canDrawOverlays(this);
        binding.popupStatusValueTV.setText(overlayAllowed ? R.string.status_on : R.string.status_off);
        binding.popupStatusValueTV.setTextColor(ContextCompat.getColor(
                this, overlayAllowed ? R.color.brand_primary : R.color.text_secondary
        ));
    }

    private boolean isFullyConfigured() {
        if (!areAllPermissionsGranted()) return false;
        RoleManager roleManager = (RoleManager) getSystemService(ROLE_SERVICE);
        boolean hasRole = roleManager != null && roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
        return hasRole && Settings.canDrawOverlays(this);
    }

    private void checkAndRequestPermissions() {
        if (areAllPermissionsGranted()) {
            requestRole();
        } else {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, PERMISSIONS_REQUEST_CODE);
        }
    }

    private boolean areAllPermissionsGranted() {
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void requestRole() {
        RoleManager roleManager = (RoleManager) getSystemService(ROLE_SERVICE);
        if (roleManager != null && !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            Intent intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING);
            startActivityForResult(intent, CALL_SCREENING_REQUEST_ID);
        } else {
            checkOverlayPermission();
        }
    }

    private void checkOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE);
        } else {
            requestBatteryOptimization();
        }
    }

    @SuppressLint("BatteryLife")
    private void requestBatteryOptimization() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        String packageName = getPackageName();
        if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + packageName));
            startActivity(intent);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CALL_SCREENING_REQUEST_ID) {
            if (resultCode == Activity.RESULT_OK) {
                Toast.makeText(this, "TrueName is now your call screening app.", Toast.LENGTH_SHORT).show();
                checkOverlayPermission();
            } else {
                Toast.makeText(this, "Call screening role skipped. You can enable it anytime.", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == OVERLAY_PERMISSION_REQUEST_CODE) {
            if (Settings.canDrawOverlays(this)) {
                requestBatteryOptimization();
            } else {
                Toast.makeText(this, "Overlay permission skipped. Live call popups require it.", Toast.LENGTH_SHORT).show();
            }
        }
        refreshStatusIndicators();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            if (areAllPermissionsGranted()) {
                requestRole();
            } else {
                Toast.makeText(this, "Some permissions were skipped. Grant them anytime from the home banner.", Toast.LENGTH_SHORT).show();
            }
            refreshStatusIndicators();
        }
    }
}