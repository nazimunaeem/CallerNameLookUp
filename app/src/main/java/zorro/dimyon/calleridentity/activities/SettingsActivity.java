package zorro.dimyon.calleridentity.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorInt;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.PreferenceManager;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.materialswitch.MaterialSwitch;

import zorro.dimyon.calleridentity.R;
import zorro.dimyon.calleridentity.databinding.SettingsActivityBinding;
import zorro.dimyon.calleridentity.helpers.LoginSaverPrefHelper;
import zorro.dimyon.calleridentity.helpers.PopupStyleHelper;
import zorro.dimyon.calleridentity.helpers.SwipeDismissLayout;
import zorro.dimyon.calleridentity.views.LiquidGlassButton;

public class SettingsActivity extends AppCompatActivity {

    private static final String KEY_BLOCK_ALL = "block_all_spammers";
    private static final String KEY_BLOCK_TOP = "block_top_spammers";
    private static final String KEY_INCOMING_FLOAT = "is_incoming_floating_allowed_for_contacts_too";
    private static final String KEY_OUTGOING_FLOAT = "is_outgoing_floating_allowed_for_unknown_numbers";
    private static final String KEY_REJECT_ALL = "reject_all_incoming_calls";
    private static final String KEY_REJECT_UNKNOWN = "reject_unknown_incoming_calls";
    private static final int MIN_OPACITY = 55;

    private SettingsActivityBinding binding;
    private SharedPreferences prefs;
    private boolean editingSpam = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = SettingsActivityBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.settingsContentRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (binding.settingsPopupPreviewHost.getVisibility() == View.VISIBLE) {
                    dismissFloatingPreview();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        binding.backBtn.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        prefs = PreferenceManager.getDefaultSharedPreferences(this);

        setupPopupCustomizer();
        setupPreferenceSwitches();
        setupAccountSection();
    }

    private void setupPopupCustomizer() {
        binding.tabPreviewCaller.setOnClickListener(v -> {
            editingSpam = false;
            refreshPopupCustomizerUi();
        });

        binding.tabPreviewSpam.setOnClickListener(v -> {
            editingSpam = true;
            refreshPopupCustomizerUi();
        });

        binding.btnCustomBgColor.setOnClickListener(v -> showCustomColorDialog(true));
        binding.btnCustomTextColor.setOnClickListener(v -> showCustomColorDialog(false));

        binding.seekPopupOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int percent = MIN_OPACITY + progress;
                binding.opacityValueLabel.setText(percent + "%");
                if (fromUser) {
                    PopupStyleHelper.setOpacityPercent(SettingsActivity.this, percent);
                    refreshInlinePreviewCard();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.btnTestFloatingPopup.setOnClickListener(v -> showFloatingPreview(editingSpam));
        binding.settingsPopupPreviewHost.setOnClickListener(v -> dismissFloatingPreview());

        binding.btnResetPopupColors.setOnClickListener(v -> {
            PopupStyleHelper.resetDefaults(this, editingSpam);
            refreshPopupCustomizerUi();
            Toast.makeText(this, R.string.colors_reset_toast, Toast.LENGTH_SHORT).show();
        });

        // Disable swipe-dismiss inside the embedded inline preview so scrolling stays smooth
        binding.inlinePopupPreview.floatingCallerInfoMainLayout.setOnTouchListener((v, event) -> false);
        binding.inlinePopupPreview.popupCloseBtn.setOnClickListener(v -> showFloatingPreview(editingSpam));

        refreshPopupCustomizerUi();
    }

    private void refreshPopupCustomizerUi() {
        binding.tabPreviewCaller.setGlassTint(editingSpam ? LiquidGlassButton.TINT_NEUTRAL : LiquidGlassButton.TINT_PRIMARY);
        binding.tabPreviewSpam.setGlassTint(editingSpam ? LiquidGlassButton.TINT_DANGER : LiquidGlassButton.TINT_NEUTRAL);

        int currentBg = PopupStyleHelper.getBackgroundColor(this, editingSpam);
        int currentText = PopupStyleHelper.getTextColor(this, editingSpam);
        int opacity = PopupStyleHelper.getOpacityPercent(this);

        binding.bgHexLabel.setText(PopupStyleHelper.toHexString(currentBg));
        binding.textHexLabel.setText(PopupStyleHelper.toHexString(currentText));
        binding.opacityValueLabel.setText(opacity + "%");
        binding.seekPopupOpacity.setProgress(Math.max(0, opacity - MIN_OPACITY));

        populateSwatches(binding.bgSwatchContainer, PopupStyleHelper.BG_SWATCHES, currentBg, color -> {
            PopupStyleHelper.setBackgroundColor(this, editingSpam, color);
            refreshPopupCustomizerUi();
        });

        populateSwatches(binding.textSwatchContainer, PopupStyleHelper.TEXT_SWATCHES, currentText, color -> {
            PopupStyleHelper.setTextColor(this, editingSpam, color);
            refreshPopupCustomizerUi();
        });

        refreshInlinePreviewCard();
    }

    private interface OnSwatchSelected {
        void onSelect(@ColorInt int color);
    }

    private void populateSwatches(LinearLayout container, int[] colors, @ColorInt int selectedColor, OnSwatchSelected callback) {
        container.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int touchSize = Math.round(48f * density);
        int dotSize = Math.round(34f * density);
        int marginEnd = Math.round(4f * density);
        int activeRingColor = ContextCompat.getColor(this, R.color.brand_primary);

        for (int color : colors) {
            boolean isSelected = (color & 0xFFFFFF) == (selectedColor & 0xFFFFFF);

            FrameLayout wrapper = new FrameLayout(this);
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(touchSize, touchSize);
            wlp.setMarginEnd(marginEnd);
            wrapper.setLayoutParams(wlp);
            wrapper.setClickable(true);
            wrapper.setFocusable(true);
            wrapper.setContentDescription(getString(R.string.cd_color_swatch, PopupStyleHelper.toHexString(color)));

            if (isSelected) {
                GradientDrawable ring = new GradientDrawable();
                ring.setShape(GradientDrawable.OVAL);
                ring.setColor(Color.TRANSPARENT);
                ring.setStroke(Math.round(2.5f * density), activeRingColor);
                wrapper.setBackground(ring);
            }

            View dot = new View(this);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER);
            dot.setLayoutParams(dlp);

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color | 0xFF000000);
            boolean isVeryLight = ColorUtils.calculateLuminance(color | 0xFF000000) > 0.72;
            circle.setStroke(Math.round(1.2f * density), isVeryLight ? 0x55000000 : 0x88FFFFFF);
            dot.setBackground(circle);

            wrapper.addView(dot);
            wrapper.setOnClickListener(v -> callback.onSelect(color));
            container.addView(wrapper);
        }
    }

    private void refreshInlinePreviewCard() {
        View root = binding.inlinePopupPreview.floatingCallerInfoMainLayout;
        bindSamplePopupContent(root, editingSpam);
        PopupStyleHelper.applyToPopupView(this, root, editingSpam);
    }

    private void bindSamplePopupContent(View card, boolean isSpam) {
        TextView nameTV = card.findViewById(R.id.callerNameTV);
        TextView numberTV = card.findViewById(R.id.callerNumberTV);
        TextView addressTV = card.findViewById(R.id.callerAddressTV);
        TextView badgeTV = card.findViewById(R.id.popupBadgeTV);
        ShapeableImageView avatarIV = card.findViewById(R.id.callerProfileIV);

        if (isSpam) {
            nameTV.setText("Telemarketing Scam");
            numberTV.setText("+880 1711-000999");
            addressTV.setText("Dhaka, Bangladesh");
            badgeTV.setText(getString(R.string.spam_badge_prefix) + " • TOP SPAMMER");
            avatarIV.setImageResource(R.drawable.warning_24);
        } else {
            nameTV.setText("Ariful Islam");
            numberTV.setText("+880 1712-345678");
            addressTV.setText("Dhaka, Bangladesh");
            badgeTV.setText(R.string.verified_badge);
            avatarIV.setImageResource(R.drawable.verified_user_24);
        }
    }

    private void showFloatingPreview(boolean isSpam) {
        binding.settingsPopupPreviewHost.removeAllViews();
        View card = LayoutInflater.from(this).inflate(R.layout.floating_caller_info, binding.settingsPopupPreviewHost, false);

        SwipeDismissLayout swipeLayout = card.findViewById(R.id.floatingCallerInfoMainLayout);
        ImageButton closeBtn = card.findViewById(R.id.popupCloseBtn);

        bindSamplePopupContent(card, isSpam);
        PopupStyleHelper.applyToPopupView(this, swipeLayout, isSpam);

        closeBtn.setOnClickListener(v -> dismissFloatingPreview());
        swipeLayout.setOnDismissListener(this::dismissFloatingPreview);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        binding.settingsPopupPreviewHost.addView(card, lp);

        card.setAlpha(0f);
        card.setScaleX(0.94f);
        card.setScaleY(0.94f);
        binding.settingsPopupPreviewHost.setVisibility(View.VISIBLE);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200).start();
    }

    private void dismissFloatingPreview() {
        binding.settingsPopupPreviewHost.setVisibility(View.GONE);
        binding.settingsPopupPreviewHost.removeAllViews();
    }

    private void showCustomColorDialog(boolean isBackground) {
        int initialColor = isBackground
                ? PopupStyleHelper.getBackgroundColor(this, editingSpam)
                : PopupStyleHelper.getTextColor(this, editingSpam);

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_color_picker, null);
        View previewBox = dialogView.findViewById(R.id.colorPreviewBox);
        EditText hexInput = dialogView.findViewById(R.id.hexInputET);
        SeekBar seekR = dialogView.findViewById(R.id.seekRed);
        SeekBar seekG = dialogView.findViewById(R.id.seekGreen);
        SeekBar seekB = dialogView.findViewById(R.id.seekBlue);
        TextView valR = dialogView.findViewById(R.id.valRed);
        TextView valG = dialogView.findViewById(R.id.valGreen);
        TextView valB = dialogView.findViewById(R.id.valBlue);

        final int[] currentColor = {initialColor | 0xFF000000};
        final boolean[] syncing = {false};
        float density = getResources().getDisplayMetrics().density;

        Runnable updatePreviewBox = () -> {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(16f * density);
            bg.setColor(currentColor[0]);
            bg.setStroke(Math.round(1.2f * density), 0x44000000);
            previewBox.setBackground(bg);
            valR.setText(String.valueOf(Color.red(currentColor[0])));
            valG.setText(String.valueOf(Color.green(currentColor[0])));
            valB.setText(String.valueOf(Color.blue(currentColor[0])));
        };

        seekR.setProgress(Color.red(currentColor[0]));
        seekG.setProgress(Color.green(currentColor[0]));
        seekB.setProgress(Color.blue(currentColor[0]));
        hexInput.setText(PopupStyleHelper.toHexString(currentColor[0]));
        updatePreviewBox.run();

        SeekBar.OnSeekBarChangeListener sliderListener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncing[0]) return;
                syncing[0] = true;
                currentColor[0] = Color.rgb(seekR.getProgress(), seekG.getProgress(), seekB.getProgress());
                hexInput.setText(PopupStyleHelper.toHexString(currentColor[0]));
                hexInput.setSelection(hexInput.getText().length());
                updatePreviewBox.run();
                syncing[0] = false;
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        };
        seekR.setOnSeekBarChangeListener(sliderListener);
        seekG.setOnSeekBarChangeListener(sliderListener);
        seekB.setOnSeekBarChangeListener(sliderListener);

        hexInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (syncing[0] || s == null) return;
                String text = s.toString().trim();
                if (!text.startsWith("#")) text = "#" + text;
                if (text.length() == 7) {
                    try {
                        int parsed = Color.parseColor(text);
                        syncing[0] = true;
                        currentColor[0] = parsed | 0xFF000000;
                        seekR.setProgress(Color.red(parsed));
                        seekG.setProgress(Color.green(parsed));
                        seekB.setProgress(Color.blue(parsed));
                        updatePreviewBox.run();
                        syncing[0] = false;
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        new AlertDialog.Builder(this)
                .setTitle(isBackground ? R.string.popup_custom_dialog_title_bg : R.string.popup_custom_dialog_title_text)
                .setView(dialogView)
                .setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.apply_action, (d, which) -> {
                    String typed = hexInput.getText().toString().trim();
                    if (!typed.startsWith("#")) typed = "#" + typed;
                    try {
                        int parsed = Color.parseColor(typed) | 0xFF000000;
                        currentColor[0] = parsed;
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, R.string.invalid_hex_toast, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (isBackground) {
                        PopupStyleHelper.setBackgroundColor(this, editingSpam, currentColor[0]);
                    } else {
                        PopupStyleHelper.setTextColor(this, editingSpam, currentColor[0]);
                    }
                    refreshPopupCustomizerUi();
                })
                .show();
    }

    private void setupPreferenceSwitches() {
        bindMasterDependentSwitches(
                KEY_BLOCK_ALL,
                binding.switchBlockAllSpammers,
                binding.summaryBlockAllSpammers,
                R.string.block_all_spammers_summary_on,
                R.string.block_all_spammers_summary_off,
                KEY_BLOCK_TOP,
                binding.switchBlockTopSpammers,
                binding.summaryBlockTopSpammers,
                R.string.block_top_spammers_summary_on,
                R.string.block_top_spammers_summary_off
        );

        bindSwitch(
                KEY_INCOMING_FLOAT,
                binding.switchIncomingFloating,
                binding.summaryIncomingFloating,
                R.string.floating_window_incoming_summary_on,
                R.string.floating_window_incoming_summary_off
        );

        bindSwitch(
                KEY_OUTGOING_FLOAT,
                binding.switchOutgoingFloating,
                binding.summaryOutgoingFloating,
                R.string.floating_window_outgoing_summary_on,
                R.string.floating_window_outgoing_summary_off
        );

        bindMasterDependentSwitches(
                KEY_REJECT_ALL,
                binding.switchRejectAll,
                binding.summaryRejectAll,
                R.string.reject_all_incoming_calls_summary_on,
                R.string.reject_all_incoming_calls_summary_off,
                KEY_REJECT_UNKNOWN,
                binding.switchRejectUnknown,
                binding.summaryRejectUnknown,
                R.string.reject_unknown_incoming_calls_summary_on,
                R.string.reject_unknown_incoming_calls_summary_off
        );
    }

    private void setupAccountSection() {
        binding.rowManagePermissions.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        });

        LoginSaverPrefHelper loginHelper = new LoginSaverPrefHelper(this);
        boolean isLoggedIn = !loginHelper.getApiKey().isEmpty();
        binding.rowSignOut.setVisibility(isLoggedIn ? View.VISIBLE : View.GONE);
        binding.signOutDivider.setVisibility(isLoggedIn ? View.VISIBLE : View.GONE);

        binding.rowSignOut.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.sign_out_confirm_title)
                .setMessage(R.string.sign_out_confirm_message)
                .setNegativeButton(R.string.cancel, (d, which) -> d.dismiss())
                .setPositiveButton(R.string.sign_out_title, (d, which) -> {
                    loginHelper.clearSession();
                    Toast.makeText(this, R.string.signed_out_toast, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show());
    }

    private void bindSwitch(String key, MaterialSwitch toggle, TextView summary, @StringRes int onRes, @StringRes int offRes) {
        boolean checked = prefs.getBoolean(key, false);
        toggle.setChecked(checked);
        summary.setText(checked ? onRes : offRes);
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(key, isChecked).apply();
            summary.setText(isChecked ? onRes : offRes);
        });
    }

    private void bindMasterDependentSwitches(
            String masterKey,
            MaterialSwitch masterSwitch,
            TextView masterSummary,
            @StringRes int masterOn,
            @StringRes int masterOff,
            String dependentKey,
            MaterialSwitch dependentSwitch,
            TextView dependentSummary,
            @StringRes int depOn,
            @StringRes int depOff
    ) {
        boolean masterChecked = prefs.getBoolean(masterKey, false);
        boolean depChecked = masterChecked || prefs.getBoolean(dependentKey, false);

        masterSwitch.setChecked(masterChecked);
        masterSummary.setText(masterChecked ? masterOn : masterOff);

        dependentSwitch.setChecked(depChecked);
        dependentSwitch.setEnabled(!masterChecked);
        dependentSummary.setText(depChecked ? depOn : depOff);

        masterSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
            prefs.edit().putBoolean(masterKey, isChecked).apply();
            masterSummary.setText(isChecked ? masterOn : masterOff);

            boolean nextDep = isChecked || prefs.getBoolean(dependentKey, false);
            dependentSwitch.setChecked(nextDep);
            dependentSwitch.setEnabled(!isChecked);
            dependentSummary.setText(nextDep ? depOn : depOff);
            if (isChecked) {
                prefs.edit().putBoolean(dependentKey, true).apply();
            }
        });

        dependentSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
            if (!masterSwitch.isChecked()) {
                prefs.edit().putBoolean(dependentKey, isChecked).apply();
                dependentSummary.setText(isChecked ? depOn : depOff);
            }
        });
    }
}
