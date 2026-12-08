package com.fancyskippers.riderapp.service;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import com.fancyskippers.riderapp.MainActivity;
import com.fancyskippers.riderapp.R;
import com.fancyskippers.riderapp.data.RiderRepository;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.RideEntry;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * Foreground service displaying a draggable floating overlay bubble over other apps (e.g. Angkas).
 */
public class FloatingBubbleService extends Service {

    public static final String ACTION_REFRESH = "com.fancyskippers.riderapp.ACTION_BUBBLE_REFRESH";
    public static final String ACTION_STOP = "com.fancyskippers.riderapp.ACTION_BUBBLE_STOP";
    public static final String ACTION_DATA_UPDATED = "com.fancyskippers.riderapp.ACTION_DATA_UPDATED";

    private static final String CHANNEL_ID = "riders_helper_bubble_channel";
    private static final int NOTIFICATION_ID = 1001;

    private static volatile boolean running = false;

    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private View overlayView;
    private View collapsedView;
    private View expandedCard;
    private TextView compactNetText;
    private TextView statsText;
    private TextView subStatsText;
    private TextView payModeBtn;

    private RiderRepository repository;
    private boolean expanded = false;
    private String quickPaymentMethod = RideEntry.PAYMENT_CASH;

    public static boolean isRunning() {
        return running;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return;
        }

        running = true;
        repository = new RiderRepository(this);
        createNotificationChannel();
        startBubbleForeground();
        setupOverlayWindow();
        refreshOverlayStats();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (overlayView != null) {
            refreshOverlayStats();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (windowManager != null && overlayView != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (IllegalArgumentException ignored) {
            }
            overlayView = null;
        }
        sendDataUpdatedBroadcast();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startBubbleForeground() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Riders Helper Floating Bubble",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Keeps the Riders Helper floating bubble active over ride apps.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPending = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, FloatingBubbleService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPending = PendingIntent.getService(
                this,
                1,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Riders Helper Bubble Active")
                .setContentText("Tap to open app or use the floating bubble.")
                .setSmallIcon(android.R.drawable.ic_dialog_map)
                .setOngoing(true)
                .setContentIntent(openPending)
                .addAction(0, "Turn Off", stopPending)
                .build();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupOverlayWindow() {
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        int windowType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.START;
        layoutParams.x = 24;
        layoutParams.y = 220;

        ContextThemeWrapper themedContext = new ContextThemeWrapper(this, R.style.Theme_RiderApp);
        overlayView = LayoutInflater.from(themedContext).inflate(R.layout.overlay_bubble, null);

        collapsedView = overlayView.findViewById(R.id.bubbleCollapsedView);
        expandedCard = overlayView.findViewById(R.id.bubbleExpandedCard);
        compactNetText = overlayView.findViewById(R.id.bubbleCompactNetText);
        statsText = overlayView.findViewById(R.id.bubbleStatsText);
        subStatsText = overlayView.findViewById(R.id.bubbleSubStatsText);
        payModeBtn = overlayView.findViewById(R.id.bubblePayModeBtn);

        attachDragBehavior(collapsedView, true);
        attachDragBehavior(overlayView.findViewById(R.id.bubbleDragHeader), false);

        overlayView.findViewById(R.id.bubbleMinimizeBtn).setOnClickListener(v -> toggleExpanded(false));
        overlayView.findViewById(R.id.bubbleCloseBtn).setOnClickListener(v -> stopSelf());
        overlayView.findViewById(R.id.bubbleOpenAppBtn).setOnClickListener(v -> openMainApp());

        payModeBtn.setOnClickListener(v -> {
            quickPaymentMethod = RideEntry.PAYMENT_CASH.equals(quickPaymentMethod)
                    ? RideEntry.PAYMENT_CASHLESS
                    : RideEntry.PAYMENT_CASH;
            payModeBtn.setText("Mode: " + quickPaymentMethod);
        });

        bindQuickRideButton(R.id.bubbleRide60, 60.0);
        bindQuickRideButton(R.id.bubbleRide100, 100.0);
        bindQuickRideButton(R.id.bubbleRide150, 150.0);
        bindQuickRideButton(R.id.bubbleRide200, 200.0);

        overlayView.findViewById(R.id.bubbleFuel100).setOnClickListener(v -> logQuickFuel(100.0));

        windowManager.addView(overlayView, layoutParams);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachDragBehavior(View target, boolean toggleOnTap) {
        final float tapSlop = 10f * getResources().getDisplayMetrics().density;
        target.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = layoutParams.x;
                        initialY = layoutParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - initialTouchX;
                        float dy = event.getRawY() - initialTouchY;
                        if (Math.abs(dx) > tapSlop || Math.abs(dy) > tapSlop) {
                            moved = true;
                        }
                        layoutParams.x = initialX + (int) dx;
                        layoutParams.y = initialY + (int) dy;
                        if (windowManager != null && overlayView != null) {
                            windowManager.updateViewLayout(overlayView, layoutParams);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved && toggleOnTap) {
                            toggleExpanded(!expanded);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void toggleExpanded(boolean expand) {
        expanded = expand;
        collapsedView.setVisibility(expand ? View.GONE : View.VISIBLE);
        expandedCard.setVisibility(expand ? View.VISIBLE : View.GONE);
        refreshOverlayStats();
    }

    private void bindQuickRideButton(int buttonId, double fare) {
        overlayView.findViewById(buttonId).setOnClickListener(v -> logQuickRide(fare));
    }

    private void logQuickRide(double fare) {
        double rate = repository.getCommissionRate();
        RideEntry entry = new RideEntry(
                UUID.randomUUID().toString(),
                CurrencyFormatter.todayDateKey(),
                System.currentTimeMillis(),
                fare,
                0.0,
                rate,
                quickPaymentMethod,
                "Quick bubble log"
        );
        repository.addRide(entry);
        refreshOverlayStats();
        sendDataUpdatedBroadcast();
        Toast.makeText(
                this,
                "Logged " + CurrencyFormatter.formatPeso(fare) + " ride (" + quickPaymentMethod + ")",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void logQuickFuel(double amount) {
        ExpenseEntry entry = new ExpenseEntry(
                UUID.randomUUID().toString(),
                CurrencyFormatter.todayDateKey(),
                System.currentTimeMillis(),
                "Fuel",
                amount,
                "Quick bubble log"
        );
        repository.addExpense(entry);
        refreshOverlayStats();
        sendDataUpdatedBroadcast();
        Toast.makeText(
                this,
                "Logged -" + CurrencyFormatter.formatPeso(amount) + " Fuel",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void refreshOverlayStats() {
        if (repository == null || compactNetText == null) {
            return;
        }
        DailySummary summary = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        double goal = repository.getDailyGoal();
        double net = summary.getNetProfit();
        int pct = goal > 0 ? (int) Math.round((net / goal) * 100.0) : 0;

        compactNetText.setText(String.format(Locale.US, "₱%.0f", net));
        String tripsLabel = summary.getRideCount() == 1 ? "1 trip" : summary.getRideCount() + " trips";
        statsText.setText(
                "Net: " + CurrencyFormatter.formatPeso(net)
                        + " • " + tripsLabel
                        + " (" + Math.max(0, pct) + "%)"
        );
        subStatsText.setText(
                "Gross: " + CurrencyFormatter.formatPeso(summary.getTotalGross())
                        + " • Exp: " + CurrencyFormatter.formatPeso(summary.getTotalExpenses())
        );
    }

    private void openMainApp() {
        toggleExpanded(false);
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    private void sendDataUpdatedBroadcast() {
        Intent intent = new Intent(ACTION_DATA_UPDATED);
        intent.setPackage(getPackageName());
        sendBroadcast(intent);
    }
}
