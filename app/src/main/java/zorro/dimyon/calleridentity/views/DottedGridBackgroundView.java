package zorro.dimyon.calleridentity.views;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import zorro.dimyon.calleridentity.R;

/**
 * Full-bleed dotted grid canvas matching the liquid-glass CSS background
 * with subtle radial ambient color washes so frosted glass surfaces read with depth.
 */
public class DottedGridBackgroundView extends View {

    private final Paint dotPatternPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowTopPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowBottomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int bgColor;
    private int glowPrimaryColor;
    private int glowSecondaryColor;
    private Bitmap tileBitmap;

    public DottedGridBackgroundView(Context context) {
        super(context);
        init(context);
    }

    public DottedGridBackgroundView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public DottedGridBackgroundView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        bgColor = ContextCompat.getColor(context, R.color.canvas_bg);
        int dotColor = ContextCompat.getColor(context, R.color.canvas_dot);
        glowPrimaryColor = ContextCompat.getColor(context, R.color.canvas_glow_primary);
        glowSecondaryColor = ContextCompat.getColor(context, R.color.canvas_glow_secondary);

        float density = context.getResources().getDisplayMetrics().density;
        int spacing = Math.max(12, Math.round(28f * density));
        float dotRadius = Math.max(1.2f, 1.15f * density);

        tileBitmap = Bitmap.createBitmap(spacing, spacing, Bitmap.Config.ARGB_8888);
        Canvas tileCanvas = new Canvas(tileBitmap);
        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(dotColor);
        dotPaint.setStyle(Paint.Style.FILL);
        float center = 2f * density + dotRadius;
        tileCanvas.drawCircle(center, center, dotRadius, dotPaint);

        dotPatternPaint.setShader(new BitmapShader(tileBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        float maxDim = Math.max(w, h);
        glowTopPaint.setShader(new RadialGradient(
                w * 0.85f,
                h * 0.12f,
                maxDim * 0.55f,
                glowPrimaryColor,
                0x00000000,
                Shader.TileMode.CLAMP
        ));
        glowBottomPaint.setShader(new RadialGradient(
                w * 0.15f,
                h * 0.86f,
                maxDim * 0.55f,
                glowSecondaryColor,
                0x00000000,
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        canvas.drawColor(bgColor);
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), glowTopPaint);
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), glowBottomPaint);
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), dotPatternPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (tileBitmap != null && !tileBitmap.isRecycled()) {
            tileBitmap.recycle();
            tileBitmap = null;
        }
    }
}
