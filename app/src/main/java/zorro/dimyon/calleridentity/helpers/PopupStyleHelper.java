package zorro.dimyon.calleridentity.helpers;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.core.graphics.ColorUtils;
import androidx.preference.PreferenceManager;

import com.google.android.material.imageview.ShapeableImageView;

import zorro.dimyon.calleridentity.R;

/**
 * Persists and renders customizable liquid-glass background color, text color,
 * and glass opacity for both normal caller and spam call popups.
 */
public class PopupStyleHelper {

    public static final String KEY_NORMAL_BG = "popup_normal_bg_color";
    public static final String KEY_NORMAL_TEXT = "popup_normal_text_color";
    public static final String KEY_SPAM_BG = "popup_spam_bg_color";
    public static final String KEY_SPAM_TEXT = "popup_spam_text_color";
    public static final String KEY_GLASS_ALPHA = "popup_glass_opacity_percent";

    @ColorInt public static final int DEFAULT_NORMAL_BG = 0xFF0E62A0;
    @ColorInt public static final int DEFAULT_NORMAL_TEXT = 0xFFFFFFFF;
    @ColorInt public static final int DEFAULT_SPAM_BG = 0xFFC0192B;
    @ColorInt public static final int DEFAULT_SPAM_TEXT = 0xFFFFFFFF;
    public static final int DEFAULT_ALPHA_PERCENT = 90;

    public static final int[] BG_SWATCHES = new int[]{
            0xFF0E62A0, // Ocean Cobalt
            0xFF0B7A69, // Emerald Teal
            0xFF1C273A, // Midnight Slate
            0xFF3B369C, // Royal Indigo
            0xFF6B2A78, // Deep Plum
            0xFFB5620E, // Warm Amber
            0xFFC0192B, // Ruby Crimson
            0xFFEAEEF4  // Frosted Pearl (light glass)
    };

    public static final int[] TEXT_SWATCHES = new int[]{
            0xFFFFFFFF, // Pure White
            0xFFE0F2FE, // Ice Blue
            0xFFD1FAE5, // Mint Tint
            0xFFFEF3C7, // Warm Cream
            0xFFFDE047, // Bright Gold
            0xFFFFE4E6, // Soft Rose
            0xFF1E242E, // Deep Charcoal
            0xFF000000  // Pure Black
    };

    private static SharedPreferences prefs(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    @ColorInt
    public static int getBackgroundColor(Context context, boolean isSpam) {
        return prefs(context).getInt(
                isSpam ? KEY_SPAM_BG : KEY_NORMAL_BG,
                isSpam ? DEFAULT_SPAM_BG : DEFAULT_NORMAL_BG
        ) | 0xFF000000;
    }

    @ColorInt
    public static int getTextColor(Context context, boolean isSpam) {
        return prefs(context).getInt(
                isSpam ? KEY_SPAM_TEXT : KEY_NORMAL_TEXT,
                isSpam ? DEFAULT_SPAM_TEXT : DEFAULT_NORMAL_TEXT
        ) | 0xFF000000;
    }

    public static int getOpacityPercent(Context context) {
        int val = prefs(context).getInt(KEY_GLASS_ALPHA, DEFAULT_ALPHA_PERCENT);
        return Math.max(55, Math.min(98, val));
    }

    public static void setBackgroundColor(Context context, boolean isSpam, @ColorInt int color) {
        prefs(context).edit()
                .putInt(isSpam ? KEY_SPAM_BG : KEY_NORMAL_BG, color | 0xFF000000)
                .apply();
    }

    public static void setTextColor(Context context, boolean isSpam, @ColorInt int color) {
        prefs(context).edit()
                .putInt(isSpam ? KEY_SPAM_TEXT : KEY_NORMAL_TEXT, color | 0xFF000000)
                .apply();
    }

    public static void setOpacityPercent(Context context, int percent) {
        int clamped = Math.max(55, Math.min(98, percent));
        prefs(context).edit().putInt(KEY_GLASS_ALPHA, clamped).apply();
    }

    public static void resetDefaults(Context context, boolean isSpam) {
        prefs(context).edit()
                .remove(isSpam ? KEY_SPAM_BG : KEY_NORMAL_BG)
                .remove(isSpam ? KEY_SPAM_TEXT : KEY_NORMAL_TEXT)
                .putInt(KEY_GLASS_ALPHA, DEFAULT_ALPHA_PERCENT)
                .apply();
    }

    /**
     * Builds a rich translucent liquid-glass drawable derived from the chosen base color
     * with diagonal tonal gradient, specular top sheen, and luminous rim stroke.
     */
    public static Drawable createGlassPopupBackground(Context context, @ColorInt int baseColor, int opacityPercent) {
        float density = context.getResources().getDisplayMetrics().density;
        float cornerPx = 28f * density;
        int strokePx = Math.max(2, Math.round(1.5f * density));

        int clampedPercent = Math.max(55, Math.min(98, opacityPercent));
        int alphaMid = Math.round(255f * (clampedPercent / 100f));
        int alphaEdge = Math.min(252, Math.round(alphaMid * 1.03f));

        int opaque = baseColor | 0xFF000000;
        double luminance = ColorUtils.calculateLuminance(opaque);
        boolean isLightBg = luminance > 0.55;

        int darkerStart = ColorUtils.blendARGB(opaque, Color.BLACK, isLightBg ? 0.08f : 0.24f);
        int brighterEnd = ColorUtils.blendARGB(opaque, Color.WHITE, isLightBg ? 0.30f : 0.14f);

        int[] gradientColors = new int[]{
                ColorUtils.setAlphaComponent(darkerStart, alphaEdge),
                ColorUtils.setAlphaComponent(opaque, alphaMid),
                ColorUtils.setAlphaComponent(brighterEnd, alphaEdge)
        };

        GradientDrawable baseLayer = new GradientDrawable(GradientDrawable.Orientation.TL_BR, gradientColors);
        baseLayer.setCornerRadius(cornerPx);

        int rimColor = isLightBg
                ? Color.argb(215, 255, 255, 255)
                : ColorUtils.setAlphaComponent(ColorUtils.blendARGB(opaque, Color.WHITE, 0.72f), 175);
        baseLayer.setStroke(strokePx, rimColor);

        // Diagonal upper specular gloss band
        GradientDrawable sheenLayer = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{
                        Color.argb(isLightBg ? 110 : 76, 255, 255, 255),
                        Color.argb(isLightBg ? 36 : 22, 255, 255, 255),
                        Color.TRANSPARENT
                }
        );
        sheenLayer.setCornerRadius(Math.max(0f, cornerPx - strokePx));

        LayerDrawable layers = new LayerDrawable(new Drawable[]{baseLayer, sheenLayer});
        layers.setLayerInset(1, strokePx, strokePx, strokePx, strokePx);
        return layers;
    }

    /**
     * Applies customized background, text colors, badge surface, and close button contrast
     * onto an inflated floating_caller_info layout.
     */
    public static void applyToPopupView(Context context, View popupRoot, boolean isSpam) {
        @ColorInt int bgColor = getBackgroundColor(context, isSpam);
        @ColorInt int textColor = getTextColor(context, isSpam);
        int opacity = getOpacityPercent(context);

        applyColorsToPopupView(context, popupRoot, bgColor, textColor, opacity, isSpam);
    }

    public static void applyColorsToPopupView(
            Context context,
            View popupRoot,
            @ColorInt int bgColor,
            @ColorInt int textColor,
            int opacityPercent,
            boolean isSpam
    ) {
        float density = context.getResources().getDisplayMetrics().density;
        popupRoot.setBackground(createGlassPopupBackground(context, bgColor, opacityPercent));

        boolean isDarkText = ColorUtils.calculateLuminance(textColor | 0xFF000000) < 0.35;
        int shadowColor = isDarkText ? Color.argb(40, 255, 255, 255) : Color.argb(105, 0, 0, 0);

        TextView brandTV = popupRoot.findViewById(R.id.popupBrandLabelTV);
        TextView badgeTV = popupRoot.findViewById(R.id.popupBadgeTV);
        TextView nameTV = popupRoot.findViewById(R.id.callerNameTV);
        TextView numberTV = popupRoot.findViewById(R.id.callerNumberTV);
        TextView addressTV = popupRoot.findViewById(R.id.callerAddressTV);
        TextView hintTV = popupRoot.findViewById(R.id.popupDismissHintTV);
        ImageButton closeBtn = popupRoot.findViewById(R.id.popupCloseBtn);
        ShapeableImageView avatarIV = popupRoot.findViewById(R.id.callerProfileIV);

        if (nameTV != null) {
            nameTV.setTextColor(textColor);
            nameTV.setShadowLayer(4f, 0f, 2f, shadowColor);
        }
        if (numberTV != null) {
            numberTV.setTextColor(ColorUtils.setAlphaComponent(textColor, 232));
        }
        if (addressTV != null) {
            addressTV.setTextColor(ColorUtils.setAlphaComponent(textColor, 200));
        }
        if (brandTV != null) {
            brandTV.setTextColor(ColorUtils.setAlphaComponent(textColor, 212));
        }
        if (hintTV != null) {
            hintTV.setTextColor(ColorUtils.setAlphaComponent(textColor, 160));
        }

        if (badgeTV != null) {
            badgeTV.setTextColor(textColor);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setCornerRadius(999f * density);
            if (isSpam) {
                badgeBg.setColor(isDarkText ? Color.argb(36, 180, 20, 35) : Color.argb(85, 0, 0, 0));
                badgeBg.setStroke(Math.max(1, Math.round(density)), ColorUtils.setAlphaComponent(textColor, 120));
            } else {
                badgeBg.setColor(isDarkText ? Color.argb(28, 0, 0, 0) : Color.argb(58, 255, 255, 255));
                badgeBg.setStroke(Math.max(1, Math.round(0.9f * density)), ColorUtils.setAlphaComponent(textColor, 105));
            }
            badgeTV.setBackground(badgeBg);
        }

        if (closeBtn != null) {
            closeBtn.setColorFilter(textColor);
            GradientDrawable closeBg = new GradientDrawable();
            closeBg.setShape(GradientDrawable.OVAL);
            closeBg.setColor(isDarkText ? Color.argb(24, 0, 0, 0) : Color.argb(52, 255, 255, 255));
            closeBg.setStroke(Math.max(1, Math.round(density)), ColorUtils.setAlphaComponent(textColor, 95));
            closeBtn.setBackground(closeBg);
        }

        if (avatarIV != null) {
            avatarIV.setStrokeColor(android.content.res.ColorStateList.valueOf(
                    ColorUtils.setAlphaComponent(textColor, 175)
            ));
            avatarIV.setBackgroundColor(isDarkText ? Color.argb(22, 0, 0, 0) : Color.argb(52, 255, 255, 255));
        }
    }

    public static String toHexString(@ColorInt int color) {
        return String.format("#%06X", (0xFFFFFF & color));
    }
}
