package zorro.dimyon.calleridentity.views;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.graphics.drawable.DrawableCompat;

import zorro.dimyon.calleridentity.R;

/**
 * Tactile pill-shaped liquid glass button translated directly from the user's CSS spec:
 * diagonal translucent glass fill, specular sheen sweep, conic-gradient bevel outline,
 * inner top/bottom lighting, soft drop shadow, and subtle 3D press tilt animation.
 */
public class LiquidGlassButton extends View {

    public static final int TINT_NEUTRAL = 0;
    public static final int TINT_PRIMARY = 1;
    public static final int TINT_DANGER = 2;
    public static final int TINT_LIGHT_ON_DARK = 3;

    private String label = "";
    private Drawable iconDrawable;
    private int tintMode = TINT_NEUTRAL;
    private boolean compact = false;
    private boolean isDarkMode = false;

    private float pressProgress = 0f;
    private ValueAnimator pressAnimator;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint baseFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimConicPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF pillRect = new RectF();
    private final RectF shadowRect = new RectF();
    private final RectF strokeRect = new RectF();
    private final Path clipPath = new Path();
    private final Matrix conicMatrix = new Matrix();
    private final Matrix sheenMatrix = new Matrix();

    private SweepGradient conicShader;
    private LinearGradient sheenShader;

    private float density;
    private float insetH;
    private float insetTop;
    private float insetBottom;
    private float borderWidth;
    private float textSizePx;
    private int iconSizePx;
    private int iconGapPx;

    public LiquidGlassButton(Context context) {
        super(context);
        init(context, null);
    }

    public LiquidGlassButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    public LiquidGlassButton(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    private void init(Context context, @Nullable AttributeSet attrs) {
        density = context.getResources().getDisplayMetrics().density;
        int uiMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isDarkMode = (uiMode == Configuration.UI_MODE_NIGHT_YES);

        textSizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15.5f, context.getResources().getDisplayMetrics());

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.LiquidGlassButton);
            String s = a.getString(R.styleable.LiquidGlassButton_glassText);
            if (s != null) label = s;
            int iconRes = a.getResourceId(R.styleable.LiquidGlassButton_glassIcon, 0);
            if (iconRes != 0) {
                setIconRes(iconRes);
            }
            tintMode = a.getInt(R.styleable.LiquidGlassButton_glassTint, TINT_NEUTRAL);
            compact = a.getBoolean(R.styleable.LiquidGlassButton_glassCompact, false);
            textSizePx = a.getDimension(R.styleable.LiquidGlassButton_glassTextSize,
                    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, compact ? 13.5f : 15.5f, context.getResources().getDisplayMetrics()));
            a.recycle();
        }

        insetH = (compact ? 4f : 6f) * density;
        insetTop = (compact ? 3f : 4f) * density;
        insetBottom = (compact ? 6f : 9f) * density;
        borderWidth = Math.max(1.25f * density, 2f);
        iconSizePx = Math.round((compact ? 17f : 20f) * density);
        iconGapPx = Math.round((compact ? 6f : 8f) * density);

        setClickable(true);
        setFocusable(true);
        setCameraDistance(4500f * density);

        rimBasePaint.setStyle(Paint.Style.STROKE);
        rimBasePaint.setStrokeWidth(borderWidth);

        rimConicPaint.setStyle(Paint.Style.STROKE);
        rimConicPaint.setStrokeWidth(borderWidth);

        innerHighlightPaint.setStyle(Paint.Style.STROKE);
        innerHighlightPaint.setStrokeWidth(1.4f * density);

        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(textSizePx);
        textPaint.setLetterSpacing(-0.025f);
        textPaint.setTextAlign(Paint.Align.LEFT);

        updateColorsAndTextPaint();

        if (getContentDescription() == null && !label.isEmpty()) {
            setContentDescription(label);
        }
    }

    private void updateColorsAndTextPaint() {
        int labelColor;
        int textShadowColor;
        if (tintMode == TINT_PRIMARY || tintMode == TINT_DANGER || tintMode == TINT_LIGHT_ON_DARK) {
            labelColor = Color.WHITE;
            textShadowColor = Color.argb(60, 0, 0, 0);
        } else if (isDarkMode) {
            labelColor = Color.rgb(242, 245, 250);
            textShadowColor = Color.argb(70, 0, 0, 0);
        } else {
            labelColor = Color.rgb(44, 48, 56); // Matches CSS rgba(50, 50, 50, 1)
            textShadowColor = Color.argb(28, 0, 0, 0);
        }
        textPaint.setColor(labelColor);
        textPaint.setShadowLayer(2f * density, 0f, 1.5f * density, textShadowColor);

        if (iconDrawable != null) {
            DrawableCompat.setTint(iconDrawable, labelColor);
        }
    }

    public void setText(@NonNull String text) {
        this.label = text;
        setContentDescription(text);
        requestLayout();
        invalidate();
    }

    public String getText() {
        return label;
    }

    public void setIconRes(@DrawableRes int resId) {
        if (resId == 0) {
            iconDrawable = null;
        } else {
            Drawable d = AppCompatResources.getDrawable(getContext(), resId);
            iconDrawable = d != null ? DrawableCompat.wrap(d.mutate()) : null;
        }
        updateColorsAndTextPaint();
        requestLayout();
        invalidate();
    }

    public void setGlassTint(int mode) {
        this.tintMode = mode;
        updateColorsAndTextPaint();
        rebuildShaders(getWidth(), getHeight());
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float textWidth = label.isEmpty() ? 0f : textPaint.measureText(label);
        float iconPart = iconDrawable != null ? (iconSizePx + (label.isEmpty() ? 0 : iconGapPx)) : 0f;
        float horizPad = (compact ? 18f : 26f) * density;
        int desiredWidth = Math.round(textWidth + iconPart + horizPad * 2f + insetH * 2f);
        int desiredHeight = Math.round((compact ? 48f : 58f) * density);

        int width = resolveSize(Math.max(desiredWidth, Math.round(48f * density)), widthMeasureSpec);
        int height = resolveSize(desiredHeight, heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShaders(w, h);
    }

    private void rebuildShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;

        pillRect.set(insetH, insetTop, w - insetH, h - insetBottom);
        float halfStroke = borderWidth * 0.5f;
        strokeRect.set(
                pillRect.left + halfStroke,
                pillRect.top + halfStroke,
                pillRect.right - halfStroke,
                pillRect.bottom - halfStroke
        );

        // -75 deg diagonal translucent glass fill
        int[] fillColors;
        if (tintMode == TINT_PRIMARY) {
            fillColors = new int[]{
                    Color.argb(215, 11, 78, 134),
                    Color.argb(232, 20, 114, 180),
                    Color.argb(218, 13, 128, 146)
            };
        } else if (tintMode == TINT_DANGER) {
            fillColors = new int[]{
                    Color.argb(220, 154, 18, 33),
                    Color.argb(238, 206, 32, 50),
                    Color.argb(222, 178, 22, 38)
            };
        } else if (tintMode == TINT_LIGHT_ON_DARK) {
            fillColors = new int[]{
                    Color.argb(46, 255, 255, 255),
                    Color.argb(82, 255, 255, 255),
                    Color.argb(42, 255, 255, 255)
            };
        } else if (isDarkMode) {
            fillColors = new int[]{
                    Color.argb(30, 255, 255, 255),
                    Color.argb(58, 255, 255, 255),
                    Color.argb(28, 255, 255, 255)
            };
        } else {
            // Faithful to CSS rgba(255,255,255,0.05 -> 0.2 -> 0.05), lifted slightly for crisp clarity without CSS backdrop blur
            fillColors = new int[]{
                    Color.argb(68, 255, 255, 255),
                    Color.argb(145, 255, 255, 255),
                    Color.argb(72, 255, 255, 255)
            };
        }

        baseFillPaint.setShader(new LinearGradient(
                pillRect.left, pillRect.bottom,
                pillRect.right, pillRect.top,
                fillColors,
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        ));

        // Inner top shadow / bottom highlight rim
        innerHighlightPaint.setShader(new LinearGradient(
                0f, pillRect.top,
                0f, pillRect.bottom,
                new int[]{
                        Color.argb(isDarkMode ? 40 : 24, 0, 0, 0),
                        Color.TRANSPARENT,
                        Color.argb(tintMode == TINT_NEUTRAL ? (isDarkMode ? 90 : 175) : 130, 255, 255, 255)
                },
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        ));

        // Diagonal specular sheen sweep (-45 deg)
        int sheenPeak = (tintMode == TINT_NEUTRAL)
                ? (isDarkMode ? Color.argb(55, 255, 255, 255) : Color.argb(130, 255, 255, 255))
                : Color.argb(85, 255, 255, 255);
        sheenShader = new LinearGradient(
                pillRect.left - pillRect.width() * 0.4f, pillRect.top,
                pillRect.right + pillRect.width() * 0.4f, pillRect.bottom,
                new int[]{Color.TRANSPARENT, sheenPeak, sheenPeak, Color.TRANSPARENT},
                new float[]{0.32f, 0.46f, 0.52f, 0.64f},
                Shader.TileMode.CLAMP
        );
        sheenPaint.setShader(sheenShader);

        // Base translucent white rim (matches CSS linear-gradient white 0.5)
        int rimWhiteAlpha = (tintMode == TINT_NEUTRAL) ? (isDarkMode ? 90 : 170) : 145;
        rimBasePaint.setColor(Color.argb(rimWhiteAlpha, 255, 255, 255));

        // Conic specular bevel border matching CSS conic-gradient alternating dark/transparent
        int conicDark = (tintMode == TINT_NEUTRAL)
                ? (isDarkMode ? Color.argb(95, 0, 0, 0) : Color.argb(96, 0, 0, 0))
                : Color.argb(72, 0, 0, 0);
        int conicBright = Color.argb(tintMode == TINT_NEUTRAL ? (isDarkMode ? 120 : 215) : 185, 255, 255, 255);

        conicShader = new SweepGradient(
                pillRect.centerX(),
                pillRect.centerY(),
                new int[]{conicDark, conicBright, Color.TRANSPARENT, conicDark, conicBright, Color.TRANSPARENT, conicDark},
                new float[]{0f, 0.08f, 0.36f, 0.50f, 0.58f, 0.88f, 1f}
        );
        rimConicPaint.setShader(conicShader);

        // Shadow paint (uses soft multi-pass layer-free concentric drawing for fast hardware rendering)
        shadowPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (pillRect.width() <= 0 || pillRect.height() <= 0) return;

        float radius = pillRect.height() * 0.5f;
        float alphaScale = isEnabled() ? 1f : 0.5f;

        // 1. Soft layered drop shadow (hardware accelerated, zero software layer overhead)
        float shadowShiftY = (3.6f - 1.6f * pressProgress) * density;
        int baseShadowAlpha = Math.round((isDarkMode ? 75 : (tintMode == TINT_NEUTRAL ? 40 : 58)) * (1f - 0.25f * pressProgress) * alphaScale);
        for (int i = 3; i >= 1; i--) {
            float spread = i * 1.4f * density;
            shadowRect.set(
                    pillRect.left - spread * 0.35f,
                    pillRect.top + shadowShiftY + spread * 0.3f,
                    pillRect.right + spread * 0.35f,
                    pillRect.bottom + shadowShiftY + spread * 0.7f
            );
            int layerAlpha = baseShadowAlpha / (i + 1);
            if (tintMode == TINT_PRIMARY) {
                shadowPaint.setColor(Color.argb(layerAlpha, 10, 62, 115));
            } else if (tintMode == TINT_DANGER) {
                shadowPaint.setColor(Color.argb(layerAlpha, 150, 15, 30));
            } else {
                shadowPaint.setColor(Color.argb(layerAlpha, 0, 0, 0));
            }
            canvas.drawRoundRect(shadowRect, radius + spread, radius + spread, shadowPaint);
        }

        // 2. Clipped glass pill body + animated specular sheen sweep
        clipPath.reset();
        clipPath.addRoundRect(pillRect, radius, radius, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);

        baseFillPaint.setAlpha(Math.round(255 * alphaScale));
        canvas.drawRoundRect(pillRect, radius, radius, baseFillPaint);

        if (sheenShader != null) {
            sheenMatrix.reset();
            sheenMatrix.setTranslate(pillRect.width() * 0.24f * pressProgress, -pillRect.height() * 0.15f * pressProgress);
            sheenShader.setLocalMatrix(sheenMatrix);
            canvas.drawRect(pillRect, sheenPaint);
        }

        // Subtle inner inset highlight & top shadow
        canvas.drawRoundRect(
                pillRect.left + borderWidth,
                pillRect.top + borderWidth * 0.8f,
                pillRect.right - borderWidth,
                pillRect.bottom - borderWidth * 0.8f,
                radius,
                radius,
                innerHighlightPaint
        );

        canvas.restore();

        // 3. Outer conic bevel glass outline (rotates subtly on press, matching CSS --angle-1)
        canvas.drawRoundRect(strokeRect, radius, radius, rimBasePaint);
        if (conicShader != null) {
            conicMatrix.reset();
            float angle = -75f - 42f * pressProgress;
            conicMatrix.setRotate(angle, pillRect.centerX(), pillRect.centerY());
            conicShader.setLocalMatrix(conicMatrix);
            canvas.drawRoundRect(strokeRect, radius, radius, rimConicPaint);
        }

        // 4. Centered icon + crisp text label
        float textW = label.isEmpty() ? 0f : textPaint.measureText(label);
        float totalW = textW + (iconDrawable != null ? (iconSizePx + (label.isEmpty() ? 0 : iconGapPx)) : 0f);
        float startX = pillRect.centerX() - totalW * 0.5f;
        float centerY = pillRect.centerY();

        if (iconDrawable != null) {
            int iconLeft = Math.round(startX);
            int iconTop = Math.round(centerY - iconSizePx * 0.5f);
            iconDrawable.setBounds(iconLeft, iconTop, iconLeft + iconSizePx, iconTop + iconSizePx);
            iconDrawable.setAlpha(Math.round(255 * alphaScale));
            iconDrawable.draw(canvas);
            startX += iconSizePx + iconGapPx;
        }

        if (!label.isEmpty()) {
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = centerY - (fm.ascent + fm.descent) * 0.5f;
            textPaint.setAlpha(Math.round(255 * alphaScale));
            canvas.drawText(label, startX, baseline, textPaint);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animatePress(1f);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animatePress(0f);
                break;
        }
        return super.onTouchEvent(event);
    }

    private void animatePress(float target) {
        if (pressAnimator != null) {
            pressAnimator.cancel();
        }
        pressAnimator = ValueAnimator.ofFloat(pressProgress, target);
        pressAnimator.setDuration(target > 0.5f ? 140 : 280);
        pressAnimator.setInterpolator(new DecelerateInterpolator(1.8f));
        pressAnimator.addUpdateListener(anim -> {
            pressProgress = (float) anim.getAnimatedValue();
            float scale = 1f - 0.025f * pressProgress;
            setScaleX(scale);
            setScaleY(scale);
            setRotationX(9f * pressProgress);
            invalidate();
        });
        pressAnimator.start();
    }
}
