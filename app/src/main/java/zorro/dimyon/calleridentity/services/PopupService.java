package zorro.dimyon.calleridentity.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.core.app.NotificationCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;

import zorro.dimyon.calleridentity.BuildConfig;
import zorro.dimyon.calleridentity.R;
import zorro.dimyon.calleridentity.helpers.PopupStyleHelper;
import zorro.dimyon.calleridentity.helpers.SwipeDismissLayout;

public class PopupService extends Service {
    private static final int NOTIFICATION_ID = 1;
    private static final String CHANNEL_ID = BuildConfig.APPLICATION_ID + ".PopupServiceChannel";
    private static final String TAG = "MADARA";

    private WindowManager windowManager;
    private View popupView;

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        String callerName = intent.getStringExtra("callerName");
        String phoneNumber = intent.getStringExtra("phoneNumber");
        String callerProfileImageLink = intent.getStringExtra("callerProfileImageLink");
        String address = intent.getStringExtra("address");
        boolean isSpamCall = intent.getBooleanExtra("isSpamCall", false);
        String spamType = intent.getStringExtra("spamType");

        if (phoneNumber == null) phoneNumber = "";
        if (callerName == null || callerName.trim().isEmpty()) {
            callerName = phoneNumber.isEmpty() ? getString(R.string.unknown_badge) : phoneNumber;
        }
        if (callerProfileImageLink == null) callerProfileImageLink = "";
        if (address == null) address = "";
        if (spamType == null) spamType = "";

        startForeground(NOTIFICATION_ID, createNotification(callerName, phoneNumber));
        showPopup(callerName, phoneNumber, address, isSpamCall, spamType, callerProfileImageLink);
        return START_NOT_STICKY;
    }

    private void showPopup(String callerName, String phoneNumber, String address, boolean isSpamCall, String spamType, String profileImageLink) {
        removeExistingPopup();

        int horizontalMarginPx = Math.round(16f * getResources().getDisplayMetrics().density);
        int maxWidthPx = Math.round(420f * getResources().getDisplayMetrics().density);
        int screenWidthPx = getResources().getDisplayMetrics().widthPixels;
        int popupWidth = Math.min(maxWidthPx, Math.max(200, screenWidthPx - horizontalMarginPx * 2));

        int windowFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager != null && windowManager.isCrossWindowBlurEnabled()) {
            windowFlags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                popupWidth,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                windowFlags,
                PixelFormat.TRANSLUCENT
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowManager != null && windowManager.isCrossWindowBlurEnabled()) {
            params.setBlurBehindRadius(28);
        }

        params.gravity = Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL;

        FrameLayout tempRoot = new FrameLayout(this);
        LayoutInflater inflater = (LayoutInflater) getSystemService(LAYOUT_INFLATER_SERVICE);
        popupView = inflater.inflate(R.layout.floating_caller_info, tempRoot, false);

        SwipeDismissLayout floatingCallerInfoMainLayout = popupView.findViewById(R.id.floatingCallerInfoMainLayout);
        TextView callerNameTV = popupView.findViewById(R.id.callerNameTV);
        TextView callerNumberTV = popupView.findViewById(R.id.callerNumberTV);
        TextView callerAddressTV = popupView.findViewById(R.id.callerAddressTV);
        TextView popupBadgeTV = popupView.findViewById(R.id.popupBadgeTV);
        ShapeableImageView callerProfileIV = popupView.findViewById(R.id.callerProfileIV);
        ImageButton popupCloseBtn = popupView.findViewById(R.id.popupCloseBtn);

        callerNameTV.setText(callerName);

        if (!phoneNumber.isEmpty() && !phoneNumber.equals(callerName)) {
            callerNumberTV.setText(phoneNumber);
            callerNumberTV.setVisibility(View.VISIBLE);
        } else {
            callerNumberTV.setVisibility(View.GONE);
        }

        if (!address.trim().isEmpty()) {
            callerAddressTV.setText(address.trim());
            callerAddressTV.setVisibility(View.VISIBLE);
        } else {
            callerAddressTV.setVisibility(View.GONE);
        }

        if (!profileImageLink.isEmpty()) {
            Glide.with(this)
                    .load(profileImageLink)
                    .placeholder(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24)
                    .error(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24)
                    .into(callerProfileIV);
        } else {
            callerProfileIV.setImageResource(isSpamCall ? R.drawable.warning_24 : R.drawable.verified_user_24);
        }

        if (isSpamCall) {
            String badge = getString(R.string.spam_badge_prefix);
            if (!spamType.trim().isEmpty()) {
                badge += " • " + spamType.trim();
            }
            popupBadgeTV.setText(badge);
        } else {
            boolean hasRealName = !callerName.equals(phoneNumber) && !callerName.equals(getString(R.string.unknown_badge));
            popupBadgeTV.setText(hasRealName ? R.string.verified_badge : R.string.unknown_badge);
        }

        PopupStyleHelper.applyToPopupView(this, floatingCallerInfoMainLayout, isSpamCall);

        Runnable dismissAction = () -> {
            removeExistingPopup();
            stopSelf();
        };

        popupCloseBtn.setOnClickListener(v -> dismissAction.run());
        floatingCallerInfoMainLayout.setOnDismissListener(dismissAction::run);

        try {
            popupView.setAlpha(0f);
            popupView.setTranslationY(-24f);
            windowManager.addView(popupView, params);
            popupView.animate().alpha(1f).translationY(0f).setDuration(220).start();
        } catch (Exception e) {
            Log.e(TAG, "showPopup: ", e);
        }
    }

    private void removeExistingPopup() {
        if (popupView != null && popupView.isAttachedToWindow() && windowManager != null) {
            try {
                windowManager.removeView(popupView);
            } catch (Exception e) {
                Log.e(TAG, "removeExistingPopup: ", e);
            }
        }
        popupView = null;
    }

    private Notification createNotification(String callerName, String phoneNumber) {
        createNotificationChannel();

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(callerName)
                .setContentText(phoneNumber)
                .setSmallIcon(R.drawable.notifications_active_24)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void createNotificationChannel() {
        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID,
                "TrueName Caller Popup",
                NotificationManager.IMPORTANCE_LOW
        );

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(serviceChannel);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        removeExistingPopup();
    }
}