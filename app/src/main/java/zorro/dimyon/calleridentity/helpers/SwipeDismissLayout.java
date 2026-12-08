package zorro.dimyon.calleridentity.helpers;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.RelativeLayout;

/**
 * Swipe-left/right dismissible layout for the floating glass caller popup.
 * Properly intercepts horizontal drags while allowing child buttons (like dismiss ×) to receive taps.
 */
public class SwipeDismissLayout extends RelativeLayout {
    private float startX = 0f;
    private float startY = 0f;
    private float dX = 0f;
    private boolean isDragging = false;
    private final int touchSlop;
    private OnDismissListener dismissListener;

    public interface OnDismissListener {
        void onDismiss();
    }

    public SwipeDismissLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public void setOnDismissListener(OnDismissListener listener) {
        this.dismissListener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (dismissListener == null) {
            return false;
        }
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = ev.getRawX();
                startY = ev.getRawY();
                dX = 0f;
                isDragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float diffX = Math.abs(ev.getRawX() - startX);
                float diffY = Math.abs(ev.getRawY() - startY);
                if (diffX > touchSlop && diffX > diffY) {
                    isDragging = true;
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                break;
        }
        return super.onInterceptTouchEvent(ev);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (dismissListener == null) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getRawX();
                startY = event.getRawY();
                dX = 0f;
                return true;
            case MotionEvent.ACTION_MOVE:
                dX = event.getRawX() - startX;
                setTranslationX(dX);
                float width = Math.max(1f, getWidth());
                float fade = 1f - Math.min(0.8f, Math.abs(dX) / (width * 0.85f));
                setAlpha(fade);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                float dismissThreshold = getWidth() * 0.28f;
                if (Math.abs(dX) > dismissThreshold && dismissListener != null) {
                    float targetX = dX > 0 ? getWidth() * 1.15f : -getWidth() * 1.15f;
                    animate()
                            .translationX(targetX)
                            .alpha(0f)
                            .setDuration(160)
                            .withEndAction(() -> {
                                if (dismissListener != null) {
                                    dismissListener.onDismiss();
                                }
                            })
                            .start();
                } else {
                    animate().translationX(0f).alpha(1f).setDuration(180).start();
                }
                return true;
        }
        return super.onTouchEvent(event);
    }
}
