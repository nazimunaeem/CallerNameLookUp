package zorro.dimyon.calleridentity.views;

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
import android.util.AttributeSet;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import zorro.dimyon.calleridentity.R;

/**
 * Translucent liquid-glass container supporting Neutral frosted glass,
 * high-visibility Cobalt/Teal Caller glass, Crimson Spam glass, and Pill variants.
 */
public class LiquidGlassCardView extends FrameLayout {

    public static final int VARIANT_NEUTRAL = 0;
    public static final int VARIANT_CALLER = 1;
    public static final int VARIANT_SPAM = 2;
    public static final int VARIANT_PILL = 3;

    private int variant = VARIANT_NEUTRAL;
    private float cornerRadiusPx;
    private boolean isDarkMode;
    private float density;
    private float borderWidth;
    private float shadowPadH;
    private float shadowPadTop;
    private float shadowPadBottom;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimConicPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF cardRect = new RectF();
    private final RectF strokeRect = new RectF();
    private final RectF shadowRect = new RectF();
    private final Path clipPath = new Path();
    private final Matrix conicMatrix = new Matrix();

    public LiquidGlassCardView(@NonNull Context context) {
        super(context);
        init(context, null);
    }

    public LiquidGlassCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    public LiquidGlassCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    private void init(Context context, @Nullable AttributeSet attrs) {
        setWillNotDraw(false);
        density = context.getResources().getDisplayMetrics().density;
        int uiMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isDarkMode = (uiMode == Configuration.UI_MODE_NIGHT_YES);

        cornerRadiusPx = 24f * density;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.LiquidGlassCardView);
            variant = a.getInt(R.styleable.LiquidGlassCardView_glassCardVariant, VARIANT_NEUTRAL);
            cornerRadiusPx = a.getDimension(R.styleable.LiquidGlassCardView_glassCornerRadius, 24f * density);
            a.recycle();
        }

        borderWidth = Math.max(1.2f * density, 2f);
        shadowPadH = 3f * density;
        shadowPadTop = 2f * density;
        shadowPadBottom = 6f * density;

        rimBasePaint.setStyle(Paint.Style.STROKE);
        rimBasePaint.setStrokeWidth(borderWidth);
        rimConicPaint.setStyle(Paint.Style.STROKE);
        rimConicPaint.setStrokeWidth(borderWidth);
        shadowPaint.setStyle(Paint.Style.FILL);
    }

    public void setVariant(int variant) {
        if (this.variant != variant) {
            this.variant = variant;
            rebuildShaders(getWidth(), getHeight());
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildShaders(w, h);
    }

    private void rebuildShaders(int w, int h) {
        if (w <= 0 || h <= 0) return;

        cardRect.set(shadowPadH, shadowPadTop, w - shadowPadH, h - shadowPadBottom);
        float halfStroke = borderWidth * 0.5f;
        strokeRect.set(
                cardRect.left + halfStroke,
                cardRect.top + halfStroke,
                cardRect.right - halfStroke,
                cardRect.bottom - halfStroke
        );

        int[] fillColors;
        int rimWhiteAlpha;
        int conicDarkAlpha;
        int sheenAlpha;

        if (variant == VARIANT_CALLER) {
            fillColors = new int[]{
                    Color.argb(232, 11, 74, 126),
                    Color.argb(226, 17, 108, 168),
                    Color.argb(235, 13, 126, 145)
            };
            rimWhiteAlpha = 145;
            conicDarkAlpha = 68;
            sheenAlpha = 60;
        } else if (variant == VARIANT_SPAM) {
            fillColors = new int[]{
                    Color.argb(236, 148, 16, 30),
                    Color.argb(232, 198, 28, 46),
                    Color.argb(238, 220, 46, 62)
            };
            rimWhiteAlpha = 155;
            conicDarkAlpha = 72;
            sheenAlpha = 56;
        } else if (isDarkMode) {
            fillColors = new int[]{
                    Color.argb(46, 255, 255, 255),
                    Color.argb(26, 255, 255, 255),
                    Color.argb(38, 255, 255, 255)
            };
            rimWhiteAlpha = 86;
            conicDarkAlpha = 110;
            sheenAlpha = 32;
        } else {
            fillColors = new int[]{
                    Color.argb(148, 255, 255, 255),
                    Color.argb(104, 255, 255, 255),
                    Color.argb(138, 255, 255, 255)
            };
            rimWhiteAlpha = 188;
            conicDarkAlpha = 64;
            sheenAlpha = 82;
        }

        fillPaint.setShader(new LinearGradient(
                cardRect.left, cardRect.top,
                cardRect.right, cardRect.bottom,
                fillColors,
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
        ));

        sheenPaint.setShader(new LinearGradient(
                cardRect.left, cardRect.top,
                cardRect.right * 0.85f, cardRect.bottom * 0.72f,
                new int[]{
                        Color.argb(sheenAlpha, 255, 255, 255),
                        Color.argb(sheenAlpha / 3, 255, 255, 255),
                        Color.TRANSPARENT
                },
                new float[]{0f, 0.36f, 0.72f},
                Shader.TileMode.CLAMP
        ));

        rimBasePaint.setColor(Color.argb(rimWhiteAlpha, 255, 255, 255));

        SweepGradient conic = new SweepGradient(
                cardRect.centerX(),
                cardRect.centerY(),
                new int[]{
                        Color.argb(conicDarkAlpha, 0, 0, 0),
                        Color.argb(Math.min(240, rimWhiteAlpha + 35), 255, 255, 255),
                        Color.TRANSPARENT,
                        Color.argb(conicDarkAlpha, 0, 0, 0),
                        Color.argb(Math.min(240, rimWhiteAlpha + 35), 255, 255, 255),
                        Color.TRANSPARENT,
                        Color.argb(conicDarkAlpha, 0, 0, 0)
                },
                new float[]{0f, 0.1f, 0.38f, 0.5f, 0.6f, 0.88f, 1f}
        );
        conicMatrix.reset();
        conicMatrix.setRotate(-68f, cardRect.centerX(), cardRect.centerY());
        conic.setLocalMatrix(conicMatrix);
        rimConicPaint.setShader(conic);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (cardRect.width() <= 0 || cardRect.height() <= 0) return;

        float r = (variant == VARIANT_PILL) ? cardRect.height() * 0.5f : cornerRadiusPx;

        // Soft layered ambient shadow
        int shadowAlpha = isDarkMode ? 70 : (variant == VARIANT_NEUTRAL || variant == VARIANT_PILL ? 26 : 56);
        for (int i = 3; i >= 1; i--) {
            float spread = i * 1.1f * density;
            shadowRect.set(
                    cardRect.left - spread * 0.2f,
                    cardRect.top + 2.2f * density + spread * 0.4f,
                    cardRect.right + spread * 0.2f,
                    cardRect.bottom + 2.6f * density + spread * 0.8f
            );
            int a = shadowAlpha / (i + 1);
            if (variant == VARIANT_CALLER) {
                shadowPaint.setColor(Color.argb(a, 8, 56, 102));
            } else if (variant == VARIANT_SPAM) {
                shadowPaint.setColor(Color.argb(a, 145, 14, 28));
            } else {
                shadowPaint.setColor(Color.argb(a, 0, 0, 0));
            }
            canvas.drawRoundRect(shadowRect, r + spread * 0.4f, r + spread * 0.4f, shadowPaint);
        }

        // Clipped translucent glass fill + diagonal reflection sheen
        clipPath.reset();
        clipPath.addRoundRect(cardRect, r, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);
        canvas.drawRoundRect(cardRect, r, r, fillPaint);
        canvas.drawRoundRect(cardRect, r, r, sheenPaint);
        canvas.restore();

        // Conic bevel glass rim
        canvas.drawRoundRect(strokeRect, r, r, rimBasePaint);
        canvas.drawRoundRect(strokeRect, r, r, rimConicPaint);
    }
}
