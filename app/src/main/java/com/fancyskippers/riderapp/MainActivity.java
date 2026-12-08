package com.fancyskippers.riderapp;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.cachemanager.CacheManager;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import com.fancyskippers.riderapp.bot.RiderBotEngine;
import com.fancyskippers.riderapp.data.ChangelogProvider;
import com.fancyskippers.riderapp.data.ChangelogProvider.ChangeType;
import com.fancyskippers.riderapp.data.HotspotDataProvider;
import com.fancyskippers.riderapp.data.HotspotDataProvider.TimeWindow;
import com.fancyskippers.riderapp.data.RiderRepository;
import com.fancyskippers.riderapp.model.ChatMessage;
import com.fancyskippers.riderapp.model.CustomFeature;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.HotspotZone;
import com.fancyskippers.riderapp.model.RideEntry;
import com.fancyskippers.riderapp.net.RouteFetcher;
import com.fancyskippers.riderapp.ocr.AngkasScreenshotParser;
import com.fancyskippers.riderapp.service.FloatingBubbleService;
import com.fancyskippers.riderapp.ui.ActivityAdapter;
import com.fancyskippers.riderapp.ui.ChangelogAdapter;
import com.fancyskippers.riderapp.ui.ChatAdapter;
import com.fancyskippers.riderapp.ui.HeatmapOverlay;
import com.fancyskippers.riderapp.ui.HistoryAdapter;
import com.fancyskippers.riderapp.ui.HotspotCardAdapter;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import com.fancyskippers.riderapp.util.ScreenshotStorage;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.SubMenu;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Main Riders Helper dashboard: earnings, wallet, shift timer, floating bubble,
 * and demand heatmap.
 */
public class MainActivity extends AppCompatActivity implements ActivityAdapter.EntryActionListener {

    private static final GeoPoint METRO_MANILA_CENTER = new GeoPoint(14.5764, 121.0450);
    private static final GeoPoint CAVITE_CENTER = new GeoPoint(14.4235, 120.9553);
    private static final GeoPoint CEBU_CENTER = new GeoPoint(10.3157, 123.8854);
    private static final GeoPoint DAVAO_CENTER = new GeoPoint(7.0731, 125.6128);
    private static final int CUSTOM_SIDEBAR_GROUP_ID = 9001;
    private static final int CUSTOM_SIDEBAR_BASE_ID = 90000;
    private static final long VOICE_ALERT_COOLDOWN_MS = 10L * 60L * 1000L;
    private static final double CLUSTER_ZOOM_THRESHOLD = 12.6;

    @SuppressWarnings("deprecation")
    private static long getLegacyVersionCode(PackageInfo info) {
        return info.versionCode;
    }

    private RiderRepository repository;
    private ActivityAdapter activityAdapter;
    private HistoryAdapter historyAdapter;
    private HotspotCardAdapter hotspotCardAdapter;
    private ChatAdapter chatAdapter;

    private final ExecutorService backgroundExecutor = Executors.newCachedThreadPool();
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private View dashboardContainer;
    private View heatmapContainer;
    private View botContainer;
    private View historyContainer;

    private View btnQuickCalc;
    private TextView headerDateText;
    private TextView btnSettings;
    private TextView btnShiftToggle;
    private TextView btnWalletStatus;
    private TextView tripsBadgeText;
    private TextView netProfitText;
    private LinearProgressIndicator goalProgressBar;
    private TextView goalProgressText;
    private TextView grossText;
    private TextView commissionLabelText;
    private TextView commissionText;
    private TextView tipsText;
    private TextView expensesText;
    private TextView paymentBreakdownText;
    private TextView emptyTodayText;
    private TextView emptyHistoryText;
    private TextView historyTotalNetText;
    private TextView historyTotalsMetaText;
    private TextView heatmapWindowBanner;
    private TextView gpsStatusText;
    private TextView gpsBadgeText;
    private TextView speedText;
    private View selectedZoneCard;
    private TextView selectedZoneBadge;
    private TextView selectedZoneEta;
    private TextView selectedZoneTitle;
    private TextView selectedZoneSubtitle;
    private MaterialButton btnZoneRemove;
    private MaterialButton btnZoneGo;
    private ExtendedFloatingActionButton btnFollowLocation;
    private EditText inputMapSearch;
    private TextView btnClearMapSearch;
    private MaterialButton btnClearToday;
    private MaterialButton btnToggleBubble;
    private MaterialButton btnResetNorth;
    private RecyclerView todayRecyclerView;
    private RecyclerView historyRecyclerView;
    private RecyclerView hotspotRecyclerView;
    private RecyclerView botRecyclerView;
    private TextView botModeSubtitle;
    private EditText inputBotMessage;
    private Chip btnMapThemeChip;
    private Chip btnHeadingUpChip;
    private Chip btnVoiceAlertsChip;
    private BottomNavigationView bottomNavigation;
    private ChipGroup chipGroupMapFilter;
    private ChipGroup chipGroupTimeWindow;
    private MapView mapView;
    private HeatmapOverlay heatmapOverlay;
    private MyLocationNewOverlay myLocationOverlay;
    private MapEventsOverlay mapEventsOverlay;
    private RotationGestureOverlay rotationGestureOverlay;
    @Nullable
    private Polyline routePolyline;
    @Nullable
    private TextToSpeech textToSpeech;
    private boolean ttsReady = false;
    private final Map<String, Long> voiceAlertCooldowns = new HashMap<>();
    private final Map<Integer, CustomFeature> sidebarCustomFeatureMap = new HashMap<>();
    private double lastClusterZoom = 12.3;
    private int activeNavId = R.id.nav_dashboard;
    private TimeWindow selectedTimeWindow = TimeWindow.NOW;
    private String searchQuery = "";
    private boolean mapInitialized = false;
    private boolean autoCenteredOnGps = false;
    private boolean pendingStartBubbleAfterPermission = false;
    private boolean locationUpdatesActive = false;
    @Nullable
    private Location latestLocation;

    @Nullable
    private HotspotZone selectedZone;

    private final BroadcastReceiver dataUpdateReceiver=new BroadcastReceiver(){@Override public void onReceive(Context context,Intent intent){refreshUi();}};

    private final LocationListener gpsListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            latestLocation = location;
            updateGpsBanner();
            if (activeNavId == R.id.nav_heatmap) {
                if (!autoCenteredOnGps && mapView != null) {
                    autoCenteredOnGps = true;
                    mapView.getController().animateTo(
                            new GeoPoint(location.getLatitude(), location.getLongitude()));
                    mapView.getController().setZoom(14.8);
                }
                if (repository.isHeadingUpEnabled() && location.hasBearing() && location.getSpeed() > 1.4f && mapView != null) {
                    mapView.setMapOrientation(-location.getBearing(), true);
                    updateResetNorthLabel();
                }
                refreshHotspotCardsOnly();
            }
            checkProximityVoiceAlerts(location);
        }

        @Override
        public void onProviderDisabled(@NonNull String provider) {
            updateGpsBanner();
        }

        @Override
        public void onProviderEnabled(@NonNull String provider) {
            startLiveLocationIfPermitted();
            updateGpsBanner();
        }
    };

    private final ActivityResultLauncher<Intent> overlayPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (Settings.canDrawOverlays(this) && pendingStartBubbleAfterPermission) {
                    pendingStartBubbleAfterPermission = false;
                    startBubbleService();
                } else {
                    pendingStartBubbleAfterPermission = false;
                    updateBubbleButtonState();
                }
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> launchFloatingBubbleService());

    private final ActivityResultLauncher<String[]> locationPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fine = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarse = result.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    enableAndCenterMyLocation();
                } else {
                    updateGpsBanner();
                    Toast.makeText(
                            this,
                            "Allow Location permission to show your live position on the heatmap.",
                            Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String> exportCsvLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
                if (uri != null) {
                    writeTextToUri(uri, repository.exportCsv(), "CSV exported successfully");
                }
            });

    private final ActivityResultLauncher<String> exportBackupLauncher=registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"),uri->{if(uri!=null){try{writeTextToUri(uri,repository.exportBackupJson(),"Backup JSON saved");}catch(
    Exception e)
    {
        Toast.makeText(this, "Failed to build backup", Toast.LENGTH_SHORT).show();
    }}});

    private final ActivityResultLauncher<String[]> importBackupLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    restoreBackupFromUri(uri);
                }
            });

    private boolean screenshotRequestedFromBot = false;
    private String pendingScreenshotDateKey = "";
    private Runnable activeHistoryDayReload = null;
    private final ActivityResultLauncher<String> screenshotPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    processUploadedScreenshot(uri);
                } else {
                    screenshotRequestedFromBot = false;
                }
            });

    @Override
    public void onDeleteExpense(ExpenseEntry entry) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Expense?")
                .setMessage(
                        "Remove " + entry.getCategory() + " (" + CurrencyFormatter.formatPeso(entry.getAmount()) + ")?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    repository.deleteExpense(entry.getId());
                    refreshUi();
                })
                .show();
    }

    @Override
    public void onDeleteRide(RideEntry entry) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Ride?")
                .setMessage("Remove ride (" + CurrencyFormatter.formatPeso(entry.getGrossFare()) + " gross)?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    repository.deleteRide(entry.getId());
                    ScreenshotStorage.deleteIfOwned(this, entry.getScreenshotPath());
                    refreshUi();
                })
                .show();
    }

    @Override
    public void onViewScreenshot(RideEntry entry) {
        showScreenshotViewerDialog(entry);
    }

    @Override
    public void onEditExpense(ExpenseEntry entry) {
        showExpenseDialog(entry);
    }

    @Override
    public void onEditRide(RideEntry entry) {
        showRideDialog(entry);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().setUserAgentValue(getPackageName());
        setContentView(R.layout.activity_main);

        repository = new RiderRepository(this);
        bindViews();
        setupRecyclerViews();
        setupActions();
        setupMap();
        initTextToSpeech();
        refreshUi();
    }

    @Override
    protected void onDestroy() {
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }
        backgroundExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        stopLiveLocationUpdates();
        if (myLocationOverlay != null) {
            myLocationOverlay.disableMyLocation();
        }
        if (mapView != null) {
            mapView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
        if (activeNavId == R.id.nav_heatmap) {
            startLiveLocationIfPermitted();
        }
        refreshUi();
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(FloatingBubbleService.ACTION_DATA_UPDATED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dataUpdateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(dataUpdateReceiver, filter);
        }
    }

    @Override
    protected void onStop() {
        try {
            unregisterReceiver(dataUpdateReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onStop();
    }

    private void addAfterChangeListener(Runnable onChange, EditText... fields) {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                onChange.run();
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        };
        for (EditText field : fields) {
            field.addTextChangedListener(watcher);
        }
    }

    private void applyChangelogFilter(
            ChangeType type,
            ChangelogAdapter adapter,
            MaterialButton btnAll,
            MaterialButton btnAdded,
            MaterialButton btnUpdated,
            MaterialButton btnFixed,
            MaterialButton btnRemoved) {
        adapter.submitData(ChangelogProvider.getEntries(type));
        btnAll.setAlpha(type == ChangeType.ALL ? 1.0f : 0.55f);
        btnAdded.setAlpha(type == ChangeType.ADDED ? 1.0f : 0.55f);
        btnUpdated.setAlpha(type == ChangeType.UPDATED ? 1.0f : 0.55f);
        btnFixed.setAlpha(type == ChangeType.FIXED ? 1.0f : 0.55f);
        btnRemoved.setAlpha(type == ChangeType.REMOVED ? 1.0f : 0.55f);
    }

    private void applyFeatureSettings() {
        boolean bubbleEnabled = repository.isBubbleFeatureEnabled();
        boolean heatmapEnabled = repository.isHeatmapFeatureEnabled();
        boolean shiftEnabled = repository.isShiftTimerFeatureEnabled();
        boolean quickCalcEnabled = repository.isQuickCalcFeatureEnabled();
        boolean rotationEnabled = repository.isMapRotationEnabled();
        boolean botEnabled = repository.isBotFeatureEnabled();

        btnToggleBubble.setVisibility(bubbleEnabled ? View.VISIBLE : View.GONE);
        if (!bubbleEnabled && FloatingBubbleService.isRunning()) {
            Intent stopIntent = new Intent(this, FloatingBubbleService.class);
            stopIntent.setAction(FloatingBubbleService.ACTION_STOP);
            startService(stopIntent);
        }

        bottomNavigation.getMenu().findItem(R.id.nav_heatmap).setVisible(heatmapEnabled);
        if (!heatmapEnabled && activeNavId == R.id.nav_heatmap) {
            bottomNavigation.setSelectedItemId(R.id.nav_dashboard);
        }
        bottomNavigation.getMenu().findItem(R.id.nav_bot).setVisible(botEnabled);
        if (!botEnabled && activeNavId == R.id.nav_bot) {
            bottomNavigation.setSelectedItemId(R.id.nav_dashboard);
        }

        btnShiftToggle.setVisibility(shiftEnabled ? View.VISIBLE : View.GONE);
        btnQuickCalc.setVisibility(quickCalcEnabled ? View.VISIBLE : View.GONE);
        if (btnResetNorth != null) {
            btnResetNorth.setVisibility(rotationEnabled ? View.VISIBLE : View.GONE);
        }
        if (rotationGestureOverlay != null) {
            rotationGestureOverlay.setEnabled(rotationEnabled);
        }

        if (navigationView != null) {
            navigationView.getMenu().findItem(R.id.drawer_bubble).setVisible(bubbleEnabled);
            navigationView.getMenu().findItem(R.id.drawer_heatmap).setVisible(heatmapEnabled);
            navigationView.getMenu().findItem(R.id.drawer_bot).setVisible(botEnabled);
            navigationView.getMenu().findItem(R.id.drawer_shift).setVisible(shiftEnabled);
            navigationView.getMenu().findItem(R.id.drawer_quick_calc).setVisible(quickCalcEnabled);
            refreshSidebarCustomFeatures();
        }
        updateProMapChips();
        if (botModeSubtitle != null) {
            boolean hasApi = !repository.getAiApiKey().isEmpty();
            botModeSubtitle.setText(hasApi
                    ? "Gemini + Offline Rider Bot • Earnings, Hotspots & Logs"
                    : "Offline Smart Assistant • Earnings, Hotspots & Quick Logs");
        }
    }

    private void bindAmountPreset(Chip chip, EditText target, String value) {
        chip.setOnClickListener(v -> {
            target.setText(value);
            target.setSelection(value.length());
        });
    }

    private void bindTopUpChip(Chip chip, EditText target, SwitchMaterial enableSwitch, double addAmount) {
        chip.setOnClickListener(v -> {
            enableSwitch.setChecked(true);
            double updated = parseDoubleOrZero(target) + addAmount;
            String text = String.format(Locale.US, "%.2f", updated);
            target.setText(text);
            target.setSelection(text.length());
        });
    }

    private void bindViews() {
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
        dashboardContainer = findViewById(R.id.dashboardContainer);
        heatmapContainer = findViewById(R.id.heatmapContainer);
        botContainer = findViewById(R.id.botContainer);
        historyContainer = findViewById(R.id.historyContainer);
        btnQuickCalc = findViewById(R.id.btnQuickCalc);

        headerDateText = findViewById(R.id.headerDateText);
        btnSettings = findViewById(R.id.btnSettings);
        btnShiftToggle = findViewById(R.id.btnShiftToggle);
        btnWalletStatus = findViewById(R.id.btnWalletStatus);
        tripsBadgeText = findViewById(R.id.tripsBadgeText);
        netProfitText = findViewById(R.id.netProfitText);
        goalProgressBar = findViewById(R.id.goalProgressBar);
        goalProgressText = findViewById(R.id.goalProgressText);
        grossText = findViewById(R.id.grossText);
        commissionLabelText = findViewById(R.id.commissionLabelText);
        commissionText = findViewById(R.id.commissionText);
        tipsText = findViewById(R.id.tipsText);
        expensesText = findViewById(R.id.expensesText);
        paymentBreakdownText = findViewById(R.id.paymentBreakdownText);
        emptyTodayText = findViewById(R.id.emptyTodayText);
        emptyHistoryText = findViewById(R.id.emptyHistoryText);
        historyTotalNetText = findViewById(R.id.historyTotalNetText);
        historyTotalsMetaText = findViewById(R.id.historyTotalsMetaText);
        heatmapWindowBanner = findViewById(R.id.heatmapWindowBanner);
        gpsStatusText = findViewById(R.id.gpsStatusText);
        gpsBadgeText = findViewById(R.id.gpsBadgeText);
        speedText = findViewById(R.id.speedText);
        selectedZoneCard = findViewById(R.id.selectedZoneCard);
        selectedZoneBadge = findViewById(R.id.selectedZoneBadge);
        selectedZoneEta = findViewById(R.id.selectedZoneEta);
        selectedZoneTitle = findViewById(R.id.selectedZoneTitle);
        selectedZoneSubtitle = findViewById(R.id.selectedZoneSubtitle);
        btnZoneRemove = findViewById(R.id.btnZoneRemove);
        btnZoneGo = findViewById(R.id.btnZoneGo);
        btnFollowLocation = findViewById(R.id.btnMyLocation);
        inputMapSearch = findViewById(R.id.inputMapSearch);
        btnClearMapSearch = findViewById(R.id.btnClearMapSearch);
        btnClearToday = findViewById(R.id.btnClearToday);
        btnToggleBubble = findViewById(R.id.btnToggleBubble);
        btnResetNorth = findViewById(R.id.btnResetNorth);
        todayRecyclerView = findViewById(R.id.todayRecyclerView);
        historyRecyclerView = findViewById(R.id.historyRecyclerView);
        hotspotRecyclerView = findViewById(R.id.hotspotRecyclerView);
        botRecyclerView = findViewById(R.id.botRecyclerView);
        botModeSubtitle = findViewById(R.id.botModeSubtitle);
        inputBotMessage = findViewById(R.id.inputBotMessage);
        btnMapThemeChip = findViewById(R.id.btnMapTheme);
        btnHeadingUpChip = findViewById(R.id.btnHeadingUp);
        btnVoiceAlertsChip = findViewById(R.id.btnVoiceAlerts);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        chipGroupMapFilter = findViewById(R.id.chipGroupMapFilter);
        chipGroupTimeWindow = findViewById(R.id.chipGroupTimeWindow);
        mapView = findViewById(R.id.mapView);
    }

    private void confirmClearToday() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Clear Today's Entries?")
                .setMessage("This removes all rides and expenses logged for today.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (dialog, which) -> {
                    repository.clearDate(CurrencyFormatter.todayDateKey());
                    refreshUi();
                })
                .show();
    }

    private void enableAndCenterMyLocation() {
        startLiveLocationIfPermitted();
        if (myLocationOverlay != null) {
            myLocationOverlay.enableFollowLocation();
        }
        Location loc = getBestCurrentLocation();
        if (loc != null) {
            autoCenteredOnGps = true;
            GeoPoint point = new GeoPoint(loc.getLatitude(), loc.getLongitude());
            mapView.getController().animateTo(point);
            mapView.getController().setZoom(15.2);
            refreshHotspotCardsOnly();
        } else {
            Toast.makeText(this, "Finding your GPS signal...", Toast.LENGTH_SHORT).show();
        }
        updateGpsBanner();
    }

    private void executeMapSearch() {
        hideKeyboard(inputMapSearch);
        String query = inputMapSearch.getText() == null ? "" : inputMapSearch.getText().toString().trim();
        if (query.isEmpty()) {
            renderHeatmap();
            return;
        }

        List<HotspotZone> matches = getFilteredZones();
        if (!matches.isEmpty()) {
            focusMapOnZone(matches.get(0));
            return;
        }

        if (!Geocoder.isPresent()) {
            Toast.makeText(this, "No matching hotspot for \"" + query + "\"", Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(this, "Searching map for \"" + query + "\"...", Toast.LENGTH_SHORT).show();
        Geocoder geocoder = new Geocoder(this, new Locale("en", "PH"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocationName(query + ", Philippines", 1, new Geocoder.GeocodeListener() {
                @Override
                public void onError(@Nullable String errorMessage) {
                    runOnUiThread(() -> Toast.makeText(
                            MainActivity.this,
                            "Search needs internet connection for street lookup.",
                            Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onGeocode(@NonNull List<Address> addresses) {
                    runOnUiThread(() -> handleGeocodeResult(query, addresses));
                }
            });
        } else {
            runLegacyGeocodeSearch(geocoder, query);
        }
    }

    private void focusMapOnZone(HotspotZone zone) {
        if (mapView == null) {
            return;
        }
        GeoPoint point = new GeoPoint(zone.getLatitude(), zone.getLongitude());
        mapView.getController().animateTo(point);
        mapView.getController().setZoom(15.2);
        showSelectedZoneCard(zone);
    }

    @Nullable
    private Location getBestCurrentLocation() {
        if (latestLocation != null) {
            return latestLocation;
        }
        if (myLocationOverlay != null && myLocationOverlay.getMyLocation() != null) {
            GeoPoint p = myLocationOverlay.getMyLocation();
            Location loc = new Location("osmdroid");
            loc.setLatitude(p.getLatitude());
            loc.setLongitude(p.getLongitude());
            return loc;
        }
        return getLastKnownLocationSafe();
    }

    private List<HotspotZone> getFilteredZones() {
        int filterId = chipGroupMapFilter.getCheckedChipId();
        boolean includeHotspots = filterId != R.id.chipFilterPins;
        boolean includeUserPins = filterId != R.id.chipFilterHotspots;

        List<HotspotZone> combined = new ArrayList<>();
        if (includeHotspots) {
            combined.addAll(HotspotDataProvider.getEstimatedHotspots(selectedTimeWindow));
        }
        if (includeUserPins) {
            combined.addAll(repository.getBookerPins());
        }

        if (searchQuery.isEmpty()) {
            return combined;
        }
        String needle = searchQuery.toLowerCase(Locale.US);
        List<HotspotZone> filtered = new ArrayList<>();
        for (HotspotZone zone : combined) {
            if (zone.getName().toLowerCase(Locale.US).contains(needle)
                    || zone.getAreaTag().toLowerCase(Locale.US).contains(needle)
                    || zone.getPeakInfo().toLowerCase(Locale.US).contains(needle)) {
                filtered.add(zone);
            }
        }
        return filtered;
    }

    @SuppressLint("MissingPermission")
    @Nullable
    private Location getLastKnownLocationSafe() {
        if (!hasLocationPermission()) {
            return null;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) {
            return null;
        }
        Location best = null;
        for (String provider : lm.getProviders(true)) {
            Location loc = lm.getLastKnownLocation(provider);
            if (loc != null && (best == null || loc.getAccuracy() < best.getAccuracy())) {
                best = loc;
            }
        }
        return best;
    }

    private void handleGeocodeResult(String query, @Nullable List<Address> addresses) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (addresses == null || addresses.isEmpty()) {
            Toast.makeText(this, "Place not found: " + query, Toast.LENGTH_SHORT).show();
            return;
        }
        Address addr = addresses.get(0);
        GeoPoint pt = new GeoPoint(addr.getLatitude(), addr.getLongitude());
        mapView.getController().animateTo(pt);
        mapView.getController().setZoom(15.2);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Found: " + query)
                .setMessage("Pin this location as a booker/pickup spot on your heatmap?")
                .setNegativeButton("Just View", null)
                .setPositiveButton("Pin Spot", (d, w) -> showPinBookerDialog(pt, query))
                .show();
    }

    private void handleMyLocationClick() {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(new String[] {
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }
        if (!isDeviceGpsEnabled()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Turn On Device Location?")
                    .setMessage(
                            "Your phone's GPS/Location is currently off. Turn it on to show your blue location dot on the heatmap.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Open Location Settings",
                            (d, w) -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                    .show();
            return;
        }
        enableAndCenterMyLocation();
    }

    private boolean hasLocationPermission() {
        boolean fine = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        return fine || coarse;
    }

    private void hideKeyboard(View view) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private void hideSelectedZoneCard() {
        selectedZone = null;
        if (selectedZoneCard != null) {
            selectedZoneCard.setVisibility(View.GONE);
        }
        if (routePolyline != null && mapView != null) {
            mapView.getOverlays().remove(routePolyline);
            routePolyline = null;
            mapView.invalidate();
        }
    }

    private boolean isDeviceGpsEnabled() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) {
            return false;
        }
        boolean gps = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean network = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        return gps || network;
    }

    private void launchFloatingBubbleService() {
        Intent serviceIntent = new Intent(this, FloatingBubbleService.class);
        ContextCompat.startForegroundService(this, serviceIntent);
        btnToggleBubble.postDelayed(this::updateBubbleButtonState, 250);
        Toast.makeText(this, "Floating bubble active — you can now open Angkas!", Toast.LENGTH_SHORT).show();
    }

    private void onEnterHeatmapTab() {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(new String[] {
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        } else {
            startLiveLocationIfPermitted();
        }
        renderHeatmap();
        updateGpsBanner();
    }

    private void openExternalNavigation(HotspotZone zone) {
        String uriString = String.format(
                Locale.US,
                "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                zone.getLatitude(),
                zone.getLongitude(),
                zone.getLatitude(),
                zone.getLongitude(),
                Uri.encode(zone.getName()));
        Intent navIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uriString));
        try {
            startActivity(navIntent);
        } catch (Exception e) {
            Toast.makeText(this, "No map navigation app found.", Toast.LENGTH_SHORT).show();
        }
    }

    private double parseDoubleOrZero(EditText field) {
        if (field.getText() == null) {
            return 0.0;
        }
        String raw = field.getText().toString().trim();
        if (raw.isEmpty()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private void refreshDashboard() {
        String today = CurrencyFormatter.todayDateKey();
        DailySummary summary = repository.calculateSummary(today);
        double dailyGoal = repository.getDailyGoal();
        double commissionRate = repository.getCommissionRate();

        headerDateText.setText(CurrencyFormatter.formatDisplayDate(today));
        btnSettings.setText(String.format(Locale.US, "%.0f%% • Goal ₱%.0f ✎", commissionRate, dailyGoal));

        String tripsLabel = summary.getRideCount() == 1 ? "1 trip" : summary.getRideCount() + " trips";
        tripsBadgeText.setText(tripsLabel);

        double netProfit = summary.getNetProfit();
        netProfitText.setText(CurrencyFormatter.formatPeso(netProfit));
        int netColor = netProfit < 0 ? R.color.expense_red_soft : android.R.color.white;
        netProfitText.setTextColor(ContextCompat.getColor(this, netColor));

        int rawPct = dailyGoal > 0 ? (int) Math.round((netProfit / dailyGoal) * 100.0) : 0;
        int clampedProgress = Math.max(0, Math.min(100, rawPct));
        goalProgressBar.setProgress(clampedProgress);
        goalProgressText.setText(
                CurrencyFormatter.formatPeso(netProfit)
                        + " / " + CurrencyFormatter.formatPeso(dailyGoal)
                        + " goal (" + Math.max(0, rawPct) + "%)");

        grossText.setText(CurrencyFormatter.formatPeso(summary.getTotalGross()));
        commissionLabelText.setText(String.format(Locale.US, "Commission (%.0f%%)", commissionRate));
        commissionText.setText("-" + CurrencyFormatter.formatPeso(summary.getTotalCommission()));
        tipsText.setText("+" + CurrencyFormatter.formatPeso(summary.getTotalTips()));
        expensesText.setText("-" + CurrencyFormatter.formatPeso(summary.getTotalExpenses()));
        paymentBreakdownText.setText(
                "Cash pocket: " + CurrencyFormatter.formatPeso(summary.getCashInPocket())
                        + "  •  Cashless: " + CurrencyFormatter.formatPeso(summary.getCashlessEarnings())
                        + "  •  Avg/ride: " + CurrencyFormatter.formatPeso(summary.getAveragePerRide()));

        if (repository.isShiftActive()) {
            long elapsedMs = repository.getShiftElapsedMs();
            double hours = Math.max(elapsedMs / 3_600_000.0, 1.0 / 60.0);
            double hourlyRate = netProfit / hours;
            btnShiftToggle.setText(
                    "Shift: " + CurrencyFormatter.formatDuration(elapsedMs)
                            + " (" + CurrencyFormatter.formatPeso(hourlyRate) + "/hr)");
            btnShiftToggle.setTextColor(ContextCompat.getColor(this, R.color.warning_amber));
        } else {
            btnShiftToggle.setText("Start Shift Timer");
            btnShiftToggle.setTextColor(ContextCompat.getColor(this, R.color.profit_green_soft));
        }

        if (repository.isWalletEnabled()) {
            double balance = repository.getWalletBalance();
            boolean low = balance < repository.getLowWalletThreshold();
            btnWalletStatus.setText(
                    (low ? "LOW Wallet: " : "Wallet: ") + CurrencyFormatter.formatPeso(balance));
            btnWalletStatus.setTextColor(ContextCompat.getColor(
                    this,
                    low ? R.color.expense_red_soft : R.color.angkas_blue_soft));
        } else {
            btnWalletStatus.setText("Wallet: Off (Setup)");
            btnWalletStatus.setTextColor(ContextCompat.getColor(this, R.color.angkas_blue_soft));
        }
    }

    private void refreshHistory() {
        List<DailySummary> history = repository.getAllDaySummaries();
        historyAdapter.submitData(history);
        emptyHistoryText.setVisibility(history.isEmpty() ? View.VISIBLE : View.GONE);

        double totalNet = 0.0;
        int totalTrips = 0;
        for (DailySummary day : history) {
            totalNet += day.getNetProfit();
            totalTrips += day.getRideCount();
        }
        historyTotalNetText.setText(CurrencyFormatter.formatPeso(totalNet));
        String dayWord = history.size() == 1 ? "day" : "days";
        String tripWord = totalTrips == 1 ? "trip" : "trips";
        historyTotalsMetaText.setText(
                history.size() + " " + dayWord + " tracked • " + totalTrips + " total " + tripWord);
    }

    private void refreshHotspotCardsOnly() {
        hotspotCardAdapter.submitData(getFilteredZones(), getBestCurrentLocation());
    }

    private void refreshSidebarCustomFeatures() {
        if (navigationView == null) {
            return;
        }
        Menu menu = navigationView.getMenu();
        menu.removeGroup(CUSTOM_SIDEBAR_GROUP_ID);
        sidebarCustomFeatureMap.clear();

        List<CustomFeature> features = repository.getCustomFeatures();
        List<CustomFeature> enabledFeatures = new ArrayList<>();
        for (CustomFeature feature : features) {
            if (feature.isEnabled()) {
                enabledFeatures.add(feature);
            }
        }
        if (enabledFeatures.isEmpty()) {
            return;
        }

        SubMenu customSub = menu.addSubMenu(CUSTOM_SIDEBAR_GROUP_ID, Menu.NONE, 100, "Future / Custom Features");
        for (int i = 0; i < enabledFeatures.size(); i++) {
            CustomFeature feature = enabledFeatures.get(i);
            int itemId = CUSTOM_SIDEBAR_BASE_ID + i;
            MenuItem added = customSub.add(CUSTOM_SIDEBAR_GROUP_ID, itemId, i, feature.getTitle());
            added.setIcon(R.drawable.ic_updates);
            sidebarCustomFeatureMap.put(itemId, feature);
        }
    }

    private void refreshTodayList() {
        String today = CurrencyFormatter.todayDateKey();
        List<RideEntry> rides = repository.getRidesForDate(today);
        List<ExpenseEntry> expenses = repository.getExpensesForDate(today);
        activityAdapter.submitData(rides, expenses);

        boolean isEmpty = rides.isEmpty() && expenses.isEmpty();
        btnClearToday.setVisibility(isEmpty ? View.INVISIBLE : View.VISIBLE);
        emptyTodayText.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private void refreshUi() {
        applyFeatureSettings();
        refreshDashboard();
        refreshTodayList();
        refreshHistory();
        updateBubbleButtonState();
        updateDrawerHeaderStats();
        if (activeNavId == R.id.nav_heatmap) {
            renderHeatmap();
            updateGpsBanner();
        }
        syncBubbleIfRunning();
        if (activeHistoryDayReload != null) {
            activeHistoryDayReload.run();
        }
    }

    private void renderCustomFeatureRows(LinearLayout container, TextView emptyText) {
        container.removeAllViews();
        List<CustomFeature> features = repository.getCustomFeatures();
        emptyText.setVisibility(features.isEmpty() ? View.VISIBLE : View.GONE);

        for (CustomFeature feature : features) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 8, 0, 8);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            textCol.setLayoutParams(colParams);

            TextView titleView = new TextView(this);
            titleView.setText(feature.getTitle() + (feature.isEnabled() ? "" : " (Off)"));
            titleView.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            titleView.setTextSize(13f);
            textCol.addView(titleView);

            String sub = feature.getValueNote().isEmpty()
                    ? feature.getDescription()
                    : feature.getValueNote();
            if (!sub.isEmpty()) {
                TextView subView = new TextView(this);
                subView.setText(sub);
                subView.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                subView.setTextSize(11f);
                textCol.addView(subView);
            }

            SwitchMaterial toggle = new SwitchMaterial(this);
            toggle.setChecked(feature.isEnabled());
            toggle.setOnCheckedChangeListener((btn, checked) -> {
                repository.updateCustomFeature(new CustomFeature(
                        feature.getId(),
                        feature.getTitle(),
                        feature.getDescription(),
                        feature.getValueNote(),
                        checked));
                refreshSidebarCustomFeatures();
                renderCustomFeatureRows(container, emptyText);
            });

            MaterialButton delBtn = new MaterialButton(
                    this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            delBtn.setText("✕");
            delBtn.setTextSize(11f);
            delBtn.setMinWidth(0);
            delBtn.setMinimumWidth(0);
            delBtn.setOnClickListener(v -> {
                repository.deleteCustomFeature(feature.getId());
                refreshSidebarCustomFeatures();
                renderCustomFeatureRows(container, emptyText);
            });

            row.setOnClickListener(v -> showAddOrEditCustomFeatureDialog(feature, () -> {
                refreshSidebarCustomFeatures();
                renderCustomFeatureRows(container, emptyText);
            }));

            row.addView(textCol);
            row.addView(toggle);
            row.addView(delBtn);
            container.addView(row);
        }
    }

    private void renderHeatmap() {
        if (!mapInitialized || mapView == null) {
            return;
        }
        applyMapTheme();
        heatmapWindowBanner.setText(HotspotDataProvider.getWindowDisplayName(selectedTimeWindow));

        List<HotspotZone> visibleZones = getFilteredZones();
        heatmapOverlay.setZones(visibleZones);

        mapView.getOverlays().clear();
        mapView.getOverlays().add(mapEventsOverlay);
        mapView.getOverlays().add(heatmapOverlay);

        if (routePolyline != null) {
            mapView.getOverlays().add(routePolyline);
        }

        double currentZoom = mapView.getZoomLevelDouble();
        lastClusterZoom = currentZoom;
        if (currentZoom < CLUSTER_ZOOM_THRESHOLD && visibleZones.size() > 6) {
            addClusteredMarkers(visibleZones, currentZoom);
        } else {
            for (HotspotZone zone : visibleZones) {
                Marker marker = new Marker(mapView);
                marker.setPosition(new GeoPoint(zone.getLatitude(), zone.getLongitude()));
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                marker.setTitle(zone.getName());
                marker.setInfoWindow(null);
                marker.setOnMarkerClickListener((m, mv) -> {
                    showZoneDetailsDialog(zone);
                    return true;
                });
                mapView.getOverlays().add(marker);
            }
        }

        if (rotationGestureOverlay != null) {
            rotationGestureOverlay.setEnabled(repository.isMapRotationEnabled());
            mapView.getOverlays().add(rotationGestureOverlay);
        }
        if (myLocationOverlay != null) {
            mapView.getOverlays().add(myLocationOverlay);
        }
        updateResetNorthLabel();
        mapView.invalidate();
        hotspotCardAdapter.submitData(visibleZones, getBestCurrentLocation());
    }

    private void addClusteredMarkers(List<HotspotZone> zones, double zoom) {
        boolean[] visited = new boolean[zones.size()];
        float[] dist = new float[1];
        float clusterRadiusMeters = zoom < 10.5 ? 6000f : 1800f;

        for (int i = 0; i < zones.size(); i++) {
            if (visited[i]) {
                continue;
            }
            HotspotZone anchor = zones.get(i);
            visited[i] = true;
            List<HotspotZone> cluster = new ArrayList<>();
            cluster.add(anchor);

            for (int j = i + 1; j < zones.size(); j++) {
                if (visited[j]) {
                    continue;
                }
                HotspotZone candidate = zones.get(j);
                Location.distanceBetween(
                        anchor.getLatitude(), anchor.getLongitude(),
                        candidate.getLatitude(), candidate.getLongitude(), dist);
                if (dist[0] <= clusterRadiusMeters) {
                    visited[j] = true;
                    cluster.add(candidate);
                }
            }

            Marker marker = new Marker(mapView);
            marker.setPosition(new GeoPoint(anchor.getLatitude(), anchor.getLongitude()));
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            marker.setInfoWindow(null);
            if (cluster.size() == 1) {
                marker.setTitle(anchor.getName());
                marker.setOnMarkerClickListener((m, mv) -> {
                    showZoneDetailsDialog(anchor);
                    return true;
                });
            } else {
                marker.setTitle(cluster.size() + " spots nearby");
                marker.setOnMarkerClickListener((m, mv) -> {
                    mapView.getController().animateTo(new GeoPoint(anchor.getLatitude(), anchor.getLongitude()));
                    mapView.getController().setZoom(14.0);
                    Toast.makeText(this, cluster.size() + " spots in this area — zoomed in", Toast.LENGTH_SHORT).show();
                    return true;
                });
            }
            mapView.getOverlays().add(marker);
        }
    }

    private String resolveSelectedChipText(ChipGroup group, String fallback) {
        int checkedId = group.getCheckedChipId();
        if (checkedId != View.NO_ID) {
            Chip selected = group.findViewById(checkedId);
            if (selected != null && selected.getText() != null) {
                return selected.getText().toString();
            }
        }
        return fallback;
    }

    private TimeWindow resolveSelectedTimeWindow() {
        int id = chipGroupTimeWindow.getCheckedChipId();
        if (id == R.id.chipTimeMorning) {
            return TimeWindow.MORNING;
        } else if (id == R.id.chipTimeMidday) {
            return TimeWindow.MIDDAY;
        } else if (id == R.id.chipTimeEvening) {
            return TimeWindow.EVENING;
        } else if (id == R.id.chipTimeNight) {
            return TimeWindow.NIGHT;
        }
        return TimeWindow.NOW;
    }

    private void restoreBackupFromUri(Uri uri) {
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) {
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            repository.importBackupJson(sb.toString());
            refreshUi();
            Toast.makeText(this, "Backup restored successfully!", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Invalid backup file", Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    private void runLegacyGeocodeSearch(Geocoder geocoder, String query) {
        backgroundExecutor.execute(() -> {
            try {
                List<Address> addresses = geocoder.getFromLocationName(query + ", Philippines", 1);
                runOnUiThread(() -> handleGeocodeResult(query, addresses));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(
                        this,
                        "Search needs internet connection for street lookup.",
                        Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void saveQuickWazePin(
            String title,
            String alertType,
            double intensity,
            String note,
            double lat,
            double lon,
            long expiresAtMs
    ) {
        HotspotZone pin = new HotspotZone(
                UUID.randomUUID().toString(),
                title,
                HotspotZone.TYPE_DEMAND.equals(alertType) ? "Rider Report" : "Road Alert",
                lat,
                lon,
                intensity,
                note,
                true,
                1,
                0.0,
                alertType,
                System.currentTimeMillis(),
                expiresAtMs);
        repository.addBookerPin(pin);
        renderHeatmap();
        showSelectedZoneCard(pin);
        Toast.makeText(this, "Pinned: " + title, Toast.LENGTH_SHORT).show();
    }

    private void selectChipMatchingText(ChipGroup group, String target) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                if (chip.getText() != null && chip.getText().toString().equalsIgnoreCase(target)) {
                    chip.setChecked(true);
                    return;
                }
            }
        }
    }

    private void setupActions() {
        findViewById(R.id.btnOpenDrawer).setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        findViewById(R.id.btnWhatsNew).setOnClickListener(v -> showChangelogDialog(ChangeType.ALL));
        findViewById(R.id.btnAddRide).setOnClickListener(v -> showRideDialog(null));
        findViewById(R.id.btnImportScreenshot).setOnClickListener(v -> launchScreenshotPicker(false));
        findViewById(R.id.btnAddExpense).setOnClickListener(v -> showExpenseDialog(null));
        btnQuickCalc.setOnClickListener(v -> showQuickCalcDialog());
        btnSettings.setOnClickListener(v -> showSettingsDialog());
        btnShiftToggle.setOnClickListener(v -> toggleShiftFromDashboard());
        btnWalletStatus.setOnClickListener(v -> showWalletDialog());
        findViewById(R.id.btnShare).setOnClickListener(v -> shareDailySummary());
        btnToggleBubble.setOnClickListener(v -> toggleFloatingBubble());
        btnClearToday.setOnClickListener(v -> confirmClearToday());

        setupSidebarNavigation();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else if (activeNavId != R.id.nav_dashboard) {
                    bottomNavigation.setSelectedItemId(R.id.nav_dashboard);
                } else {
                    finish();
                }
            }
        });

        btnFollowLocation.setOnClickListener(v -> handleMyLocationClick());
        findViewById(R.id.btnPinBooker).setOnClickListener(v -> showWazeReportDialog(null));
        findViewById(R.id.btnZoneClose).setOnClickListener(v -> hideSelectedZoneCard());
        btnZoneGo.setOnClickListener(v -> {
            if (selectedZone != null) {
                openExternalNavigation(selectedZone);
            }
        });
        btnZoneRemove.setOnClickListener(v -> {
            if (selectedZone != null && selectedZone.isUserLogged()) {
                repository.deleteBookerPin(selectedZone.getId());
                hideSelectedZoneCard();
                renderHeatmap();
            }
        });
        btnResetNorth.setOnClickListener(v -> {
            if (mapView != null) {
                mapView.setMapOrientation(0f, true);
                updateResetNorthLabel();
            }
        });

        chipGroupMapFilter.setOnCheckedStateChangeListener((group, checkedIds) -> renderHeatmap());
        chipGroupTimeWindow.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedTimeWindow = resolveSelectedTimeWindow();
            renderHeatmap();
        });

        findViewById(R.id.chipCityManila).setOnClickListener(v -> jumpToCity(METRO_MANILA_CENTER, 12.3, "Metro Manila"));
        findViewById(R.id.chipCityCavite).setOnClickListener(v -> jumpToCity(CAVITE_CENTER, 12.8, "Cavite / Laguna"));
        findViewById(R.id.chipCityCebu).setOnClickListener(v -> jumpToCity(CEBU_CENTER, 13.0, "Cebu City"));
        findViewById(R.id.chipCityDavao).setOnClickListener(v -> jumpToCity(DAVAO_CENTER, 12.8, "Davao City"));

        btnMapThemeChip.setOnClickListener(v -> cycleMapTheme());
        btnHeadingUpChip.setOnClickListener(v -> {
            repository.setHeadingUpEnabled(!repository.isHeadingUpEnabled());
            updateProMapChips();
            Toast.makeText(
                    this,
                    repository.isHeadingUpEnabled() ? "Heading-Up Auto-Rotate ON" : "Heading-Up OFF",
                    Toast.LENGTH_SHORT).show();
        });
        btnVoiceAlertsChip.setOnClickListener(v -> {
            repository.setVoiceAlertsEnabled(!repository.isVoiceAlertsEnabled());
            updateProMapChips();
            Toast.makeText(
                    this,
                    repository.isVoiceAlertsEnabled() ? "Voice Alerts ON (Critical zones)" : "Voice Alerts OFF",
                    Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnCacheOffline).setOnClickListener(v -> downloadCurrentMapOffline());

        setupBotActions();
        setupMapSearch();

        bottomNavigation.setOnItemSelectedListener(item -> {
            activeNavId = item.getItemId();
            updateActiveSection();
            return true;
        });
    }

    private void jumpToCity(GeoPoint center, double zoom, String label) {
        if (mapView == null) {
            return;
        }
        mapView.getController().animateTo(center);
        mapView.getController().setZoom(zoom);
        Toast.makeText(this, "Centered on " + label, Toast.LENGTH_SHORT).show();
    }

    private void cycleMapTheme() {
        String current = repository.getMapThemeMode();
        String next = "AUTO".equals(current) ? "NIGHT" : ("NIGHT".equals(current) ? "DAY" : "AUTO");
        repository.setMapThemeMode(next);
        applyMapTheme();
        updateProMapChips();
    }

    private void applyMapTheme() {
        if (mapView == null || mapView.getOverlayManager() == null
                || mapView.getOverlayManager().getTilesOverlay() == null) {
            return;
        }
        String mode = repository.getMapThemeMode();
        boolean dark;
        if ("NIGHT".equals(mode)) {
            dark = true;
        } else if ("DAY".equals(mode)) {
            dark = false;
        } else {
            int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            dark = hr >= 18 || hr < 6;
        }
        if (dark) {
            float[] matrix = {
                    -0.82f, 0f, 0f, 0f, 225f,
                    0f, -0.82f, 0f, 0f, 230f,
                    0f, 0f, -0.78f, 0f, 240f,
                    0f, 0f, 0f, 1f, 0f
            };
            mapView.getOverlayManager().getTilesOverlay().setColorFilter(new ColorMatrixColorFilter(matrix));
        } else {
            mapView.getOverlayManager().getTilesOverlay().setColorFilter(null);
        }
    }

    private void updateProMapChips() {
        if (btnMapThemeChip != null) {
            String m = repository.getMapThemeMode();
            String label = "NIGHT".equals(m) ? "Night" : ("DAY".equals(m) ? "Day" : "Auto");
            btnMapThemeChip.setText("Map: " + label);
        }
        if (btnHeadingUpChip != null) {
            btnHeadingUpChip.setText(repository.isHeadingUpEnabled() ? "Heading: On" : "Heading: Off");
        }
        if (btnVoiceAlertsChip != null) {
            btnVoiceAlertsChip.setText(repository.isVoiceAlertsEnabled() ? "Voice: On" : "Voice: Off");
        }
    }

    private void downloadCurrentMapOffline() {
        if (mapView == null) {
            return;
        }
        BoundingBox box = mapView.getBoundingBox();
        Toast.makeText(this, "Caching visible map area for offline use...", Toast.LENGTH_SHORT).show();
        CacheManager cacheManager = new CacheManager(mapView);
        cacheManager.downloadAreaAsync(this, box, 12, 15, new CacheManager.CacheManagerCallback() {
            @Override
            public void onTaskComplete() {
                runOnUiThread(() -> Toast.makeText(
                        MainActivity.this, "Map area cached offline!", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onTaskFailed(int errors) {
                runOnUiThread(() -> Toast.makeText(
                        MainActivity.this,
                        "Offline cache finished (" + errors + " tile errors).",
                        Toast.LENGTH_SHORT).show());
            }

            @Override
            public void updateProgress(int progress, int currentZoomLevel, int zoomMin, int zoomMax) {
            }

            @Override
            public void downloadStarted() {
            }

            @Override
            public void setPossibleTilesInArea(int total) {
            }
        });
    }

    private void initTextToSpeech() {
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && textToSpeech != null) {
                int res = textToSpeech.setLanguage(Locale.US);
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
    }

    private void checkProximityVoiceAlerts(Location loc) {
        if (!repository.isVoiceAlertsEnabled() || !ttsReady || textToSpeech == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float[] dist = new float[1];
        for (HotspotZone zone : HotspotDataProvider.getEstimatedHotspots(TimeWindow.NOW)) {
            if (zone.getEffectiveIntensity() < 0.85) {
                continue;
            }
            Location.distanceBetween(loc.getLatitude(), loc.getLongitude(), zone.getLatitude(), zone.getLongitude(), dist);
            if (dist[0] <= 500f) {
                Long lastSpoken = voiceAlertCooldowns.get(zone.getId());
                if (lastSpoken == null || (now - lastSpoken) > VOICE_ALERT_COOLDOWN_MS) {
                    voiceAlertCooldowns.put(zone.getId(), now);
                    textToSpeech.speak("High demand area ahead: " + zone.getName(), TextToSpeech.QUEUE_ADD, null, zone.getId());
                    break;
                }
            }
        }
    }

    private void setupBotActions() {
        findViewById(R.id.btnSendBot).setOnClickListener(v -> sendBotQueryFromInput());
        findViewById(R.id.btnBotUpload).setOnClickListener(v -> launchScreenshotPicker(true));
        findViewById(R.id.chipBotUpload).setOnClickListener(v -> launchScreenshotPicker(true));
        inputBotMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendBotQueryFromInput();
                return true;
            }
            return false;
        });
        findViewById(R.id.chipBotWhere).setOnClickListener(v -> submitBotQuery("Where should I go now?"));
        findViewById(R.id.chipBotEarnings).setOnClickListener(v -> submitBotQuery("How are my earnings today?"));
        findViewById(R.id.chipBotGoal).setOnClickListener(v -> submitBotQuery("Goal plan"));
        findViewById(R.id.chipBotLogRide).setOnClickListener(v -> submitBotQuery("Log ride 150"));
        findViewById(R.id.chipBotBestDay).setOnClickListener(v -> submitBotQuery("Best day & history"));
    }

    private void sendBotQueryFromInput() {
        String q = inputBotMessage.getText() == null ? "" : inputBotMessage.getText().toString().trim();
        if (q.isEmpty()) {
            return;
        }
        inputBotMessage.setText("");
        hideKeyboard(inputBotMessage);
        submitBotQuery(q);
    }

    private void submitBotQuery(String query) {
        chatAdapter.addMessage(new ChatMessage(query, true, System.currentTimeMillis(), null));
        botRecyclerView.scrollToPosition(chatAdapter.getItemCount() - 1);

        Location loc = getBestCurrentLocation();
        backgroundExecutor.execute(() -> {
            RiderBotEngine.BotReply reply = RiderBotEngine.processQuery(query, repository, loc);
            runOnUiThread(() -> {
                chatAdapter.addMessage(new ChatMessage(
                        reply.message, false, System.currentTimeMillis(), reply.suggestedZone));
                botRecyclerView.scrollToPosition(chatAdapter.getItemCount() - 1);
                if (reply.dataChanged) {
                    refreshUi();
                }
            });
        });
    }

    private void setupMap() {
        if (mapView == null) {
            return;
        }
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(12.3);
        mapView.getController().setCenter(METRO_MANILA_CENTER);

        heatmapOverlay = new HeatmapOverlay();

        GpsMyLocationProvider provider = new GpsMyLocationProvider(this);
        myLocationOverlay = new MyLocationNewOverlay(provider, mapView);
        Bitmap riderArrow = createRiderArrowBitmap();
        myLocationOverlay.setPersonIcon(riderArrow);
        myLocationOverlay.setDirectionIcon(riderArrow);
        myLocationOverlay.setDrawAccuracyEnabled(true);

        mapEventsOverlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean longPressHelper(GeoPoint p) {
                showWazeReportDialog(p);
                return true;
            }

            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                return false;
            }
        });

        rotationGestureOverlay = new RotationGestureOverlay(mapView);
        rotationGestureOverlay.setEnabled(repository.isMapRotationEnabled());

        mapView.addMapListener(new MapListener() {
            @Override
            public boolean onScroll(ScrollEvent event) {
                updateResetNorthLabel();
                return false;
            }

            @Override
            public boolean onZoom(ZoomEvent event) {
                updateResetNorthLabel();
                double z = mapView.getZoomLevelDouble();
                boolean crossed = (lastClusterZoom < CLUSTER_ZOOM_THRESHOLD && z >= CLUSTER_ZOOM_THRESHOLD)
                        || (lastClusterZoom >= CLUSTER_ZOOM_THRESHOLD && z < CLUSTER_ZOOM_THRESHOLD);
                if (crossed) {
                    renderHeatmap();
                }
                return false;
            }
        });

        applyMapTheme();
        mapInitialized = true;
    }

    private Bitmap createRiderArrowBitmap() {
        int size = 52;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setColor(Color.WHITE);
        border.setStyle(Paint.Style.FILL);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.rgb(0, 149, 218));
        fill.setStyle(Paint.Style.FILL);

        Path outer = new Path();
        outer.moveTo(size / 2f, 2f);
        outer.lineTo(size - 6f, size - 6f);
        outer.lineTo(size / 2f, size - 14f);
        outer.lineTo(6f, size - 6f);
        outer.close();

        Path inner = new Path();
        inner.moveTo(size / 2f, 8f);
        inner.lineTo(size - 12f, size - 11f);
        inner.lineTo(size / 2f, size - 18f);
        inner.lineTo(12f, size - 11f);
        inner.close();

        canvas.drawPath(outer, border);
        canvas.drawPath(inner, fill);
        return bmp;
    }

    private void setupMapSearch() {
        inputMapSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s == null ? "" : s.toString().trim();
                btnClearMapSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                renderHeatmap();
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });

        inputMapSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                executeMapSearch();
                return true;
            }
            return false;
        });

        findViewById(R.id.btnMapSearch).setOnClickListener(v -> executeMapSearch());
        btnClearMapSearch.setOnClickListener(v -> {
            inputMapSearch.setText("");
            hideKeyboard(inputMapSearch);
        });
    }

    private void setupRecyclerViews() {
        activityAdapter = new ActivityAdapter(this);
        todayRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        todayRecyclerView.setAdapter(activityAdapter);

        historyAdapter = new HistoryAdapter(this::showHistoryDayDialog);
        historyRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        historyRecyclerView.setAdapter(historyAdapter);

        hotspotCardAdapter = new HotspotCardAdapter(this::focusMapOnZone);
        hotspotRecyclerView.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        hotspotRecyclerView.setAdapter(hotspotCardAdapter);

        chatAdapter = new ChatAdapter(zone -> {
            bottomNavigation.setSelectedItemId(R.id.nav_heatmap);
            mapView.post(() -> focusMapOnZone(zone));
        });
        botRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        botRecyclerView.setAdapter(chatAdapter);
        List<ChatMessage> seed = new ArrayList<>();
        seed.add(new ChatMessage(
                "Hi Rider! I'm Riders Bot.\nAsk me \"Where should I go?\", \"Today's earnings\", \"Goal plan\", or type \"Log ride 150\" / \"Log fuel 100\".",
                false,
                System.currentTimeMillis(),
                null));
        chatAdapter.setMessages(seed);
    }

    private void setupSidebarNavigation() {
        if (navigationView == null) {
            return;
        }
        navigationView.setCheckedItem(R.id.drawer_earnings);
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawerLayout.closeDrawer(GravityCompat.START);

            if (id == R.id.drawer_earnings) {
                bottomNavigation.setSelectedItemId(R.id.nav_dashboard);
            } else if (id == R.id.drawer_heatmap) {
                if (!repository.isHeatmapFeatureEnabled()) {
                    Toast.makeText(this, "Heatmap is disabled in Feature Options.", Toast.LENGTH_SHORT).show();
                } else {
                    bottomNavigation.setSelectedItemId(R.id.nav_heatmap);
                }
            } else if (id == R.id.drawer_bot) {
                if (!repository.isBotFeatureEnabled()) {
                    Toast.makeText(this, "Riders Bot is disabled in Feature Options.", Toast.LENGTH_SHORT).show();
                } else {
                    bottomNavigation.setSelectedItemId(R.id.nav_bot);
                }
            } else if (id == R.id.drawer_history) {
                bottomNavigation.setSelectedItemId(R.id.nav_history);
            } else if (id == R.id.drawer_add_ride) {
                showRideDialog(null);
            } else if (id == R.id.drawer_import_screenshot) {
                launchScreenshotPicker(false);
            } else if (id == R.id.drawer_add_expense) {
                showExpenseDialog(null);
            } else if (id == R.id.drawer_bubble) {
                toggleFloatingBubble();
            } else if (id == R.id.drawer_wallet) {
                showWalletDialog();
            } else if (id == R.id.drawer_shift) {
                toggleShiftFromDashboard();
            } else if (id == R.id.drawer_quick_calc) {
                showQuickCalcDialog();
            } else if (id == R.id.drawer_rates) {
                showSettingsDialog();
            } else if (id == R.id.drawer_feature_settings) {
                showFeatureSettingsDialog();
            } else if (id == R.id.drawer_updates) {
                showChangelogDialog(ChangeType.ALL);
            } else if (id == R.id.drawer_updates_added) {
                showChangelogDialog(ChangeType.ADDED);
            } else if (id == R.id.drawer_updates_fixed) {
                showChangelogDialog(ChangeType.FIXED);
            } else if (id == R.id.drawer_updates_updated) {
                showChangelogDialog(ChangeType.UPDATED);
            } else if (id == R.id.drawer_updates_removed) {
                showChangelogDialog(ChangeType.REMOVED);
            } else if (sidebarCustomFeatureMap.containsKey(id)) {
                showCustomFeatureDetailsDialog(sidebarCustomFeatureMap.get(id));
            }
            return true;
        });
    }

    private void shareDailySummary() {
        DailySummary summary = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        String text = CurrencyFormatter.buildShareSummary(
                summary,
                repository.getDailyGoal(),
                repository.isWalletEnabled(),
                repository.getWalletBalance());
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(intent, "Share Daily Earnings Summary"));
    }

    private void showAddOrEditCustomFeatureDialog(
            @Nullable CustomFeature existing,
            @Nullable Runnable onSaved) {
        boolean isEdit = existing != null;
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_add_custom_feature, null);
        TextInputEditText titleInput = view.findViewById(R.id.inputCustomFeatureTitle);
        TextInputEditText descInput = view.findViewById(R.id.inputCustomFeatureDesc);
        TextInputEditText valueInput = view.findViewById(R.id.inputCustomFeatureValue);

        if (isEdit) {
            titleInput.setText(existing.getTitle());
            descInput.setText(existing.getDescription());
            valueInput.setText(existing.getValueNote());
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(isEdit ? "Edit Custom Feature" : "Add Future Feature")
                .setView(view)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(isEdit ? "Update" : "Add to Sidebar", (d, w) -> {
                    String title = titleInput.getText() == null ? "" : titleInput.getText().toString().trim();
                    if (title.isEmpty()) {
                        Toast.makeText(this, "Enter a feature name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String desc = descInput.getText() == null ? "" : descInput.getText().toString().trim();
                    String val = valueInput.getText() == null ? "" : valueInput.getText().toString().trim();
                    if (isEdit) {
                        repository.updateCustomFeature(new CustomFeature(
                                existing.getId(), title, desc, val, existing.isEnabled()));
                    } else {
                        repository.addCustomFeature(new CustomFeature(
                                UUID.randomUUID().toString(), title, desc, val, true));
                    }
                    refreshUi();
                    if (onSaved != null) {
                        onSaved.run();
                    }
                    Toast.makeText(this, "Saved \"" + title + "\" to sidebar", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showChangelogDialog(ChangeType initialFilter) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_changelog, null);
        TextView apkVersionText = dialogView.findViewById(R.id.changelogApkVersionText);
        TextView apkDateText = dialogView.findViewById(R.id.changelogApkDateText);
        MaterialButton btnAll = dialogView.findViewById(R.id.btnChangelogAll);
        MaterialButton btnAdded = dialogView.findViewById(R.id.btnChangelogAdded);
        MaterialButton btnUpdated = dialogView.findViewById(R.id.btnChangelogUpdated);
        MaterialButton btnFixed = dialogView.findViewById(R.id.btnChangelogFixed);
        MaterialButton btnRemoved = dialogView.findViewById(R.id.btnChangelogRemoved);
        RecyclerView changelogRv = dialogView.findViewById(R.id.changelogRecyclerView);

        String versionName = "1.7.0";
        long buildCode = 8;
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (info.versionName != null) {
                versionName = info.versionName;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                buildCode = info.getLongVersionCode();
            } else {
                buildCode = getLegacyVersionCode(info);
            }
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        apkVersionText.setText("Installed APK: v" + versionName + " (Build " + buildCode + ")");
        apkDateText.setText("Latest release date: 2026-12-08 • Tap a filter below");

        ChangelogAdapter changelogAdapter = new ChangelogAdapter();
        changelogRv.setLayoutManager(new LinearLayoutManager(this));
        changelogRv.setAdapter(changelogAdapter);

        btnAll.setOnClickListener(v -> applyChangelogFilter(ChangeType.ALL, changelogAdapter, btnAll, btnAdded,
                btnUpdated, btnFixed, btnRemoved));
        btnAdded.setOnClickListener(v -> applyChangelogFilter(ChangeType.ADDED, changelogAdapter, btnAll, btnAdded,
                btnUpdated, btnFixed, btnRemoved));
        btnUpdated.setOnClickListener(v -> applyChangelogFilter(ChangeType.UPDATED, changelogAdapter, btnAll, btnAdded,
                btnUpdated, btnFixed, btnRemoved));
        btnFixed.setOnClickListener(v -> applyChangelogFilter(ChangeType.FIXED, changelogAdapter, btnAll, btnAdded,
                btnUpdated, btnFixed, btnRemoved));
        btnRemoved.setOnClickListener(v -> applyChangelogFilter(ChangeType.REMOVED, changelogAdapter, btnAll, btnAdded,
                btnUpdated, btnFixed, btnRemoved));

        applyChangelogFilter(initialFilter, changelogAdapter, btnAll, btnAdded, btnUpdated, btnFixed, btnRemoved);

        new MaterialAlertDialogBuilder(this)
                .setTitle("APK Version & Release History")
                .setView(dialogView)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showCustomFeatureDetailsDialog(@Nullable CustomFeature feature) {
        if (feature == null) {
            return;
        }
        StringBuilder msg = new StringBuilder();
        if (!feature.getDescription().isEmpty()) {
            msg.append(feature.getDescription());
        } else {
            msg.append("Custom rider feature added in Settings.");
        }
        if (!feature.getValueNote().isEmpty()) {
            msg.append("\n\nNote / Target: ").append(feature.getValueNote());
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(feature.getTitle())
                .setMessage(msg.toString())
                .setNeutralButton("Edit", (d, w) -> showAddOrEditCustomFeatureDialog(feature, null))
                .setNegativeButton("Remove", (d, w) -> {
                    repository.deleteCustomFeature(feature.getId());
                    refreshUi();
                    Toast.makeText(this, "Removed \"" + feature.getTitle() + "\"", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Close", null)
                .show();
    }

    private void showExpenseDialog(@Nullable ExpenseEntry existing) {
        boolean isEdit = existing != null;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_expense, null);
        ChipGroup categoryGroup = dialogView.findViewById(R.id.chipGroupExpenseCategory);
        TextInputEditText inputAmount = dialogView.findViewById(R.id.inputExpenseAmount);
        TextInputEditText inputNote = dialogView.findViewById(R.id.inputExpenseNote);

        if (isEdit) {
            inputAmount.setText(String.format(Locale.US, "%.2f", existing.getAmount()));
            inputNote.setText(existing.getNote());
            selectChipMatchingText(categoryGroup, existing.getCategory());
        }

        bindAmountPreset(dialogView.findViewById(R.id.chipExp50), inputAmount, "50");
        bindAmountPreset(dialogView.findViewById(R.id.chipExp100), inputAmount, "100");
        bindAmountPreset(dialogView.findViewById(R.id.chipExp200), inputAmount, "200");
        bindAmountPreset(dialogView.findViewById(R.id.chipExp300), inputAmount, "300");

        new MaterialAlertDialogBuilder(this)
                .setTitle(isEdit ? "Edit Expense" : "Log Rider Expense")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(isEdit ? "Update Expense" : "Save Expense", (dialog, which) -> {
                    double amount = parseDoubleOrZero(inputAmount);
                    if (amount <= 0) {
                        Toast.makeText(this, "Enter an expense amount greater than 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String category = resolveSelectedChipText(categoryGroup, "Fuel");
                    String note = inputNote.getText() == null ? "" : inputNote.getText().toString();

                    if (isEdit) {
                        ExpenseEntry updated = new ExpenseEntry(
                                existing.getId(),
                                existing.getDateKey(),
                                existing.getTimestampMs(),
                                category,
                                amount,
                                note);
                        repository.updateExpense(updated);
                    } else {
                        ExpenseEntry entry = new ExpenseEntry(
                                UUID.randomUUID().toString(),
                                CurrencyFormatter.todayDateKey(),
                                System.currentTimeMillis(),
                                category,
                                amount,
                                note);
                        repository.addExpense(entry);
                    }
                    refreshUi();
                })
                .show();
    }

    private void showFeatureSettingsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_feature_settings, null);
        SwitchMaterial switchBubble = dialogView.findViewById(R.id.switchFeatBubble);
        SwitchMaterial switchHeatmap = dialogView.findViewById(R.id.switchFeatHeatmap);
        SwitchMaterial switchMapRotation = dialogView.findViewById(R.id.switchFeatMapRotation);
        SwitchMaterial switchHeadingUp = dialogView.findViewById(R.id.switchFeatHeadingUp);
        SwitchMaterial switchVoiceAlerts = dialogView.findViewById(R.id.switchFeatVoiceAlerts);
        SwitchMaterial switchBot = dialogView.findViewById(R.id.switchFeatBot);
        SwitchMaterial switchAutoTag = dialogView.findViewById(R.id.switchFeatAutoTag);
        SwitchMaterial switchWallet = dialogView.findViewById(R.id.switchFeatWallet);
        SwitchMaterial switchShift = dialogView.findViewById(R.id.switchFeatShift);
        SwitchMaterial switchQuickCalc = dialogView.findViewById(R.id.switchFeatQuickCalc);

        TextInputEditText lowWalletInput = dialogView.findViewById(R.id.inputLowWalletThreshold);
        TextInputEditText quickFuelInput = dialogView.findViewById(R.id.inputQuickFuelAmount);
        TextInputEditText defaultFareInput = dialogView.findViewById(R.id.inputDefaultBubbleFare);
        TextInputEditText aiApiKeyInput = dialogView.findViewById(R.id.inputAiApiKey);

        LinearLayout customContainer = dialogView.findViewById(R.id.customFeaturesListContainer);
        TextView emptyCustomText = dialogView.findViewById(R.id.emptyCustomFeaturesText);

        switchBubble.setChecked(repository.isBubbleFeatureEnabled());
        switchHeatmap.setChecked(repository.isHeatmapFeatureEnabled());
        switchMapRotation.setChecked(repository.isMapRotationEnabled());
        switchHeadingUp.setChecked(repository.isHeadingUpEnabled());
        switchVoiceAlerts.setChecked(repository.isVoiceAlertsEnabled());
        switchBot.setChecked(repository.isBotFeatureEnabled());
        switchAutoTag.setChecked(repository.isAutoTagHeatmapEnabled());
        switchWallet.setChecked(repository.isWalletEnabled());
        switchShift.setChecked(repository.isShiftTimerFeatureEnabled());
        switchQuickCalc.setChecked(repository.isQuickCalcFeatureEnabled());

        lowWalletInput.setText(String.format(Locale.US, "%.0f", repository.getLowWalletThreshold()));
        quickFuelInput.setText(String.format(Locale.US, "%.0f", repository.getQuickFuelAmount()));
        defaultFareInput.setText(String.valueOf(repository.getDefaultBubbleFare()));
        aiApiKeyInput.setText(repository.getAiApiKey());

        Runnable renderCustomRows = () -> renderCustomFeatureRows(customContainer, emptyCustomText);
        renderCustomRows.run();

        dialogView.findViewById(R.id.btnAddFutureFeature)
                .setOnClickListener(v -> showAddOrEditCustomFeatureDialog(null, () -> {
                    renderCustomRows.run();
                    refreshSidebarCustomFeatures();
                }));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Feature Options & Future Features")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Options", (d, w) -> {
                    repository.setBubbleFeatureEnabled(switchBubble.isChecked());
                    repository.setHeatmapFeatureEnabled(switchHeatmap.isChecked());
                    repository.setMapRotationEnabled(switchMapRotation.isChecked());
                    repository.setHeadingUpEnabled(switchHeadingUp.isChecked());
                    repository.setVoiceAlertsEnabled(switchVoiceAlerts.isChecked());
                    repository.setBotFeatureEnabled(switchBot.isChecked());
                    repository.setAutoTagHeatmapEnabled(switchAutoTag.isChecked());
                    repository.setWalletEnabled(switchWallet.isChecked());
                    repository.setShiftTimerFeatureEnabled(switchShift.isChecked());
                    repository.setQuickCalcFeatureEnabled(switchQuickCalc.isChecked());

                    double lowWallet = parseDoubleOrZero(lowWalletInput);
                    double quickFuel = parseDoubleOrZero(quickFuelInput);
                    int defaultFare = (int) Math.round(parseDoubleOrZero(defaultFareInput));

                    repository.setLowWalletThreshold(lowWallet);
                    repository.setQuickFuelAmount(quickFuel > 0 ? quickFuel : RiderRepository.DEFAULT_QUICK_FUEL);
                    repository.setDefaultBubbleFare(
                            defaultFare >= 20 ? defaultFare : RiderRepository.DEFAULT_BUBBLE_FARE);
                    repository.setAiApiKey(
                            aiApiKeyInput.getText() == null ? "" : aiApiKeyInput.getText().toString());
                    refreshUi();
                    Toast.makeText(this, "Feature settings saved", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showPinBookerDialog(@Nullable GeoPoint tappedPoint, @Nullable String prefillName) {
        Location gpsLoc = tappedPoint == null ? getBestCurrentLocation() : null;
        GeoPoint mapCenter = (GeoPoint) mapView.getMapCenter();

        double lat;
        double lon;
        String locationLabel;
        if (tappedPoint != null) {
            lat = tappedPoint.getLatitude();
            lon = tappedPoint.getLongitude();
            locationLabel = "Using tapped map spot";
        } else if (gpsLoc != null) {
            lat = gpsLoc.getLatitude();
            lon = gpsLoc.getLongitude();
            locationLabel = "Using your live GPS location";
        } else {
            lat = mapCenter.getLatitude();
            lon = mapCenter.getLongitude();
            locationLabel = "Using current map center";
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_pin_booker, null);
        TextInputEditText nameInput = dialogView.findViewById(R.id.inputSpotName);
        TextInputEditText noteInput = dialogView.findViewById(R.id.inputSpotNote);
        TextView coordsPreview = dialogView.findViewById(R.id.pinCoordsPreview);
        if (prefillName != null && !prefillName.isEmpty()) {
            nameInput.setText(prefillName);
        }
        coordsPreview.setText(String.format(Locale.US, "%s (%.4f, %.4f)", locationLabel, lat, lon));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Pin Booker / Pickup Spot")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Pin", (d, w) -> {
                    String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
                    if (name.isEmpty()) {
                        name = "Booker Pickup Spot";
                    }
                    String note = noteInput.getText() == null ? "" : noteInput.getText().toString().trim();
                    if (note.isEmpty()) {
                        note = "Logged rider pickup hotspot";
                    }
                    HotspotZone pin = new HotspotZone(
                            UUID.randomUUID().toString(),
                            name,
                            "My Pinned Spot",
                            lat,
                            lon,
                            0.55,
                            note,
                            true);
                    repository.addBookerPin(pin);
                    renderHeatmap();
                    Toast.makeText(this, "Pinned \"" + name + "\" on heatmap", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void showQuickCalcDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_quick_calc, null);
        TextInputEditText grossInput = dialogView.findViewById(R.id.calcGrossInput);
        TextInputEditText commInput = dialogView.findViewById(R.id.calcCommissionInput);
        TextInputEditText tipsInput = dialogView.findViewById(R.id.calcTipsInput);
        TextInputEditText expInput = dialogView.findViewById(R.id.calcExpensesInput);
        TextView resultText = dialogView.findViewById(R.id.calcResultText);

        commInput.setText(String.format(Locale.US, "%.0f", repository.getCommissionRate()));
        double dailyGoal = repository.getDailyGoal();

        Runnable updateCalc = () -> {
            double gross = parseDoubleOrZero(grossInput);
            double commRate = Math.max(0.0, Math.min(100.0, parseDoubleOrZero(commInput)));
            double tips = parseDoubleOrZero(tipsInput);
            double expenses = parseDoubleOrZero(expInput);

            double commAmount = gross * (commRate / 100.0);
            double netProfit = (gross - commAmount) + tips - expenses;
            int goalPct = dailyGoal > 0 ? (int) Math.round((netProfit / dailyGoal) * 100.0) : 0;

            resultText.setText(
                    "Commission Deducted: -" + CurrencyFormatter.formatPeso(commAmount)
                            + "\nNet Take-Home Profit: " + CurrencyFormatter.formatPeso(netProfit)
                            + "\nDaily Goal Progress: " + goalPct + "% of " + CurrencyFormatter.formatPeso(dailyGoal));
        };

        addAfterChangeListener(updateCalc, grossInput, commInput, tipsInput, expInput);
        updateCalc.run();

        new MaterialAlertDialogBuilder(this)
                .setTitle("Quick Earnings Calculator")
                .setView(dialogView)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showRideDialog(@Nullable RideEntry existing) {
        boolean isEdit = existing != null;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_ride, null);
        MaterialButton btnUploadScreenshot = dialogView.findViewById(R.id.btnUploadRideScreenshot);
        TextInputEditText inputGross = dialogView.findViewById(R.id.inputGrossFare);
        TextInputEditText inputTip = dialogView.findViewById(R.id.inputTip);
        TextInputEditText inputNote = dialogView.findViewById(R.id.inputRideNote);
        MaterialButtonToggleGroup paymentToggle = dialogView.findViewById(R.id.togglePaymentMethod);
        MaterialCheckBox tagHeatmapBox = dialogView.findViewById(R.id.checkboxTagHeatmap);
        TextView previewText = dialogView.findViewById(R.id.ridePreviewText);

        double commissionRate = isEdit ? existing.getCommissionRate() : repository.getCommissionRate();

        if (isEdit) {
            btnUploadScreenshot.setVisibility(View.GONE);
            inputGross.setText(String.format(Locale.US, "%.2f", existing.getGrossFare()));
            if (existing.getTip() > 0) {
                inputTip.setText(String.format(Locale.US, "%.2f", existing.getTip()));
            }
            inputNote.setText(existing.getNote());
            paymentToggle.check(
                    RideEntry.PAYMENT_CASHLESS.equals(existing.getPaymentMethod())
                            ? R.id.btnPayCashless
                            : R.id.btnPayCash);
            tagHeatmapBox.setVisibility(View.GONE);
        } else {
            tagHeatmapBox.setChecked(hasLocationPermission() && repository.isAutoTagHeatmapEnabled());
        }

        bindAmountPreset(dialogView.findViewById(R.id.chipFare60), inputGross, "60");
        bindAmountPreset(dialogView.findViewById(R.id.chipFare100), inputGross, "100");
        bindAmountPreset(dialogView.findViewById(R.id.chipFare150), inputGross, "150");
        bindAmountPreset(dialogView.findViewById(R.id.chipFare200), inputGross, "200");
        bindAmountPreset(dialogView.findViewById(R.id.chipFare300), inputGross, "300");

        Runnable updatePreview = () -> {
            double gross = parseDoubleOrZero(inputGross);
            double tip = parseDoubleOrZero(inputTip);
            double comm = gross * (commissionRate / 100.0);
            double net = (gross - comm) + tip;
            previewText.setText(
                    String.format(Locale.US, "Commission (%.1f%%): -%s\nNet Ride Earnings: %s",
                            commissionRate,
                            CurrencyFormatter.formatPeso(comm),
                            CurrencyFormatter.formatPeso(net)));
        };
        addAfterChangeListener(updatePreview, inputGross, inputTip);
        updatePreview.run();

        androidx.appcompat.app.AlertDialog rideDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(isEdit ? "Edit Logged Ride" : "Log Completed Ride")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(isEdit ? "Update Ride" : "Save Ride", (dialog, which) -> {
                    double gross = parseDoubleOrZero(inputGross);
                    if (gross <= 0) {
                        Toast.makeText(this, "Enter a gross fare greater than 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double tip = parseDoubleOrZero(inputTip);
                    String paymentMethod = paymentToggle.getCheckedButtonId() == R.id.btnPayCashless
                            ? RideEntry.PAYMENT_CASHLESS
                            : RideEntry.PAYMENT_CASH;
                    String note = inputNote.getText() == null ? "" : inputNote.getText().toString();

                    if (isEdit) {
                        RideEntry updated = new RideEntry(
                                existing.getId(),
                                existing.getDateKey(),
                                existing.getTimestampMs(),
                                gross,
                                tip,
                                commissionRate,
                                paymentMethod,
                                note,
                                existing.getScreenshotPath());
                        repository.updateRide(updated);
                    } else {
                        RideEntry entry = new RideEntry(
                                UUID.randomUUID().toString(),
                                CurrencyFormatter.todayDateKey(),
                                System.currentTimeMillis(),
                                gross,
                                tip,
                                commissionRate,
                                paymentMethod,
                                note);
                        repository.addRide(entry);

                        if (tagHeatmapBox.isChecked()) {
                            Location loc = getBestCurrentLocation();
                            if (loc != null) {
                                repository.recordRidePickupSpot(note, loc.getLatitude(), loc.getLongitude(), gross);
                            }
                        }
                    }
                    refreshUi();
                })
                .create();
        btnUploadScreenshot.setOnClickListener(v -> {
            rideDialog.dismiss();
            launchScreenshotPicker(false);
        });
        rideDialog.show();
    }

    private void launchScreenshotPicker(boolean fromBot) {
        launchScreenshotPicker(fromBot, "");
    }

    private void launchScreenshotPicker(boolean fromBot, String defaultDateKey) {
        screenshotRequestedFromBot = fromBot;
        pendingScreenshotDateKey = defaultDateKey == null ? "" : defaultDateKey;
        screenshotPickerLauncher.launch("image/*");
    }

    private void processUploadedScreenshot(Uri imageUri) {
        Toast.makeText(this, "Reading screenshot with offline OCR...", Toast.LENGTH_SHORT).show();
        backgroundExecutor.execute(() -> {
            String savedPath = ScreenshotStorage.saveFromUri(this, imageUri);
            Bitmap ocrBitmap = ScreenshotStorage.loadBitmap(savedPath, 1600);
            if (ocrBitmap == null) {
                runOnUiThread(() -> {
                    screenshotRequestedFromBot = false;
                    Toast.makeText(this, "Could not load selected image.", Toast.LENGTH_SHORT).show();
                });
                return;
            }
            InputImage inputImage = InputImage.fromBitmap(ocrBitmap, 0);
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    .process(inputImage)
                    .addOnSuccessListener(visionText -> {
                        AngkasScreenshotParser.ParsedRide parsed = AngkasScreenshotParser.parse(
                                visionText, repository.getCommissionRate());
                        ocrBitmap.recycle();
                        showImportScreenshotDialog(savedPath, parsed);
                    })
                    .addOnFailureListener(e -> {
                        AngkasScreenshotParser.ParsedRide empty = AngkasScreenshotParser.parseRawText(
                                "", repository.getCommissionRate());
                        ocrBitmap.recycle();
                        showImportScreenshotDialog(savedPath, empty);
                    });
        });
    }

    private void showImportScreenshotDialog(
            String screenshotPath,
            AngkasScreenshotParser.ParsedRide parsed
    ) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_import_screenshot, null);
        android.widget.ImageView previewImg = dialogView.findViewById(R.id.importPreviewImage);
        TextView ocrStatusText = dialogView.findViewById(R.id.importOcrStatusText);
        TextInputEditText inputGross = dialogView.findViewById(R.id.inputImportGross);
        TextInputEditText inputNet = dialogView.findViewById(R.id.inputImportNet);
        TextInputEditText inputDate = dialogView.findViewById(R.id.inputImportDate);
        TextInputEditText inputTip = dialogView.findViewById(R.id.inputImportTip);
        MaterialButtonToggleGroup paymentToggle = dialogView.findViewById(R.id.toggleImportPayment);
        TextInputEditText inputNote = dialogView.findViewById(R.id.inputImportNote);
        MaterialCheckBox pinPickupBox = dialogView.findViewById(R.id.checkboxImportPinPickup);
        TextView summaryText = dialogView.findViewById(R.id.textImportSummary);
        MaterialButton btnToggleRawOcr = dialogView.findViewById(R.id.btnToggleRawOcr);
        TextView textRawOcr = dialogView.findViewById(R.id.textRawOcr);

        Bitmap thumb = ScreenshotStorage.loadBitmap(screenshotPath, 900);
        if (thumb != null) {
            previewImg.setImageBitmap(thumb);
        }

        if (parsed.hasCoreAmounts()) {
            ocrStatusText.setText(String.format(
                    Locale.US,
                    "OCR Detected: Gross %s • Net %s (%s)",
                    CurrencyFormatter.formatPeso(parsed.grossFare),
                    CurrencyFormatter.formatPeso(parsed.netEarnings),
                    RideEntry.PAYMENT_CASHLESS.equals(parsed.paymentMethod) ? "Cashless" : "Cash"));
        } else {
            ocrStatusText.setText("Could not detect fare automatically — enter the amounts below to save with this receipt.");
        }

        if (parsed.grossFare > 0.0) {
            inputGross.setText(String.format(Locale.US, "%.2f", parsed.grossFare));
        }
        if (parsed.netEarnings > 0.0) {
            inputNet.setText(String.format(Locale.US, "%.2f", parsed.netEarnings));
        }
        String defaultDate = !pendingScreenshotDateKey.isEmpty()
                ? pendingScreenshotDateKey
                : CurrencyFormatter.todayDateKey();
        pendingScreenshotDateKey = "";
        inputDate.setText(defaultDate);
        paymentToggle.check(RideEntry.PAYMENT_CASHLESS.equals(parsed.paymentMethod)
                ? R.id.btnImportPayCashless
                : R.id.btnImportPayCash);
        inputNote.setText(parsed.buildSuggestedNote());

        String pickupQuery = parsed.buildPickupGeocodeQuery();
        if (!pickupQuery.isEmpty()) {
            pinPickupBox.setText("Pin pickup to Heatmap (" + parsed.pickupTitle + ")");
            pinPickupBox.setChecked(true);
        } else {
            pinPickupBox.setChecked(hasLocationPermission() && repository.isAutoTagHeatmapEnabled());
        }

        textRawOcr.setText(parsed.rawText.isEmpty() ? "(No OCR text detected)" : parsed.rawText);
        btnToggleRawOcr.setOnClickListener(v -> {
            boolean showing = textRawOcr.getVisibility() == View.VISIBLE;
            textRawOcr.setVisibility(showing ? View.GONE : View.VISIBLE);
            btnToggleRawOcr.setText(showing ? "Show Raw OCR Text" : "Hide Raw OCR Text");
        });

        Runnable updateImportSummary = () -> {
            double gross = parseDoubleOrZero(inputGross);
            double netField = parseDoubleOrZero(inputNet);
            double tip = parseDoubleOrZero(inputTip);
            double commRate;
            if (gross > 0.0 && netField > 0.0 && netField <= gross) {
                commRate = ((gross - netField) / gross) * 100.0;
            } else {
                commRate = repository.getCommissionRate();
            }
            double baseNet = gross - (gross * (commRate / 100.0));
            double totalTakeHome = baseNet + tip;
            summaryText.setText(String.format(
                    Locale.US,
                    "Take-Home Preview: %s • Effective Deduction: %.1f%% (-%s)",
                    CurrencyFormatter.formatPeso(totalTakeHome),
                    commRate,
                    CurrencyFormatter.formatPeso(gross - baseNet)));
        };
        addAfterChangeListener(updateImportSummary, inputGross, inputNet, inputTip);
        updateImportSummary.run();

        final boolean[] savedFlag = {false};
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Import Ride Screenshot")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save to Log & History", (d, which) -> {
                    double gross = parseDoubleOrZero(inputGross);
                    if (gross <= 0.0) {
                        Toast.makeText(this, "Enter a Gross / Total Payment > 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double netField = parseDoubleOrZero(inputNet);
                    double tip = parseDoubleOrZero(inputTip);
                    double commRate;
                    if (netField > 0.0 && netField <= gross) {
                        commRate = ((gross - netField) / gross) * 100.0;
                    } else {
                        commRate = repository.getCommissionRate();
                    }

                    String rawDate = inputDate.getText() == null ? "" : inputDate.getText().toString().trim();
                    String dateKey = normalizeDateKeyOrToday(rawDate);
                    long timestampMs = resolveTimestampForDateKey(dateKey);
                    String paymentMethod = paymentToggle.getCheckedButtonId() == R.id.btnImportPayCashless
                            ? RideEntry.PAYMENT_CASHLESS
                            : RideEntry.PAYMENT_CASH;
                    String note = inputNote.getText() == null ? "" : inputNote.getText().toString().trim();

                    RideEntry entry = new RideEntry(
                            UUID.randomUUID().toString(),
                            dateKey,
                            timestampMs,
                            gross,
                            tip,
                            commRate,
                            paymentMethod,
                            note,
                            screenshotPath);
                    repository.addRide(entry);
                    savedFlag[0] = true;

                    if (pinPickupBox.isChecked()) {
                        if (!pickupQuery.isEmpty()) {
                            pinGeocodedAddressToHeatmap(
                                    parsed.pickupTitle.isEmpty() ? note : parsed.pickupTitle,
                                    pickupQuery,
                                    gross);
                        } else {
                            Location loc = getBestCurrentLocation();
                            if (loc != null) {
                                repository.recordRidePickupSpot(note, loc.getLatitude(), loc.getLongitude(), gross);
                            }
                        }
                    }

                    refreshUi();
                    Toast.makeText(
                            this,
                            "Imported " + CurrencyFormatter.formatPeso(entry.getNetEarnings()) + " net (" + dateKey + ")",
                            Toast.LENGTH_SHORT).show();

                    if (screenshotRequestedFromBot) {
                        screenshotRequestedFromBot = false;
                        if (chatAdapter != null && botRecyclerView != null) {
                            String botNote = "Imported ride from screenshot (" + dateKey + "):\n"
                                    + "• Gross Payment: " + CurrencyFormatter.formatPeso(gross) + "\n"
                                    + "• Net Earnings: " + CurrencyFormatter.formatPeso(entry.getNetEarnings()) + "\n"
                                    + "• Method: " + (RideEntry.PAYMENT_CASHLESS.equals(paymentMethod) ? "Cashless" : "Cash")
                                    + (note.isEmpty() ? "" : "\n• Route: " + note)
                                    + "\nReflected in Logged Rides & History!";
                            chatAdapter.addMessage(new ChatMessage(botNote, false, System.currentTimeMillis(), null));
                            botRecyclerView.scrollToPosition(chatAdapter.getItemCount() - 1);
                        }
                    }
                })
                .create();

        dialog.setOnDismissListener(d -> {
            if (!savedFlag[0]) {
                ScreenshotStorage.deleteIfOwned(this, screenshotPath);
                screenshotRequestedFromBot = false;
            }
        });
        dialog.show();
    }

    private void showScreenshotViewerDialog(RideEntry entry) {
        if (entry == null || !entry.hasScreenshot()) {
            Toast.makeText(this, "No screenshot attached to this ride.", Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap full = ScreenshotStorage.loadBitmap(entry.getScreenshotPath(), 1600);
        if (full == null) {
            Toast.makeText(this, "Screenshot file was removed.", Toast.LENGTH_SHORT).show();
            return;
        }
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_view_screenshot, null);
        TextView caption = view.findViewById(R.id.screenshotCaptionText);
        android.widget.ImageView img = view.findViewById(R.id.fullScreenshotImage);

        caption.setText(String.format(
                Locale.US,
                "%s • %s\nGross %s • Net %s%s",
                CurrencyFormatter.formatDisplayDate(entry.getDateKey()),
                CurrencyFormatter.formatTime(entry.getTimestampMs()),
                CurrencyFormatter.formatPeso(entry.getGrossFare()),
                CurrencyFormatter.formatPeso(entry.getNetEarnings()),
                entry.getNote().isEmpty() ? "" : "\n" + entry.getNote()));
        img.setImageBitmap(full);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Ride Receipt Screenshot")
                .setView(view)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showHistoryDayDialog(DailySummary summary) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_history_day, null);
        TextView summaryView = view.findViewById(R.id.historyDaySummaryText);
        RecyclerView rv = view.findViewById(R.id.historyDayRecyclerView);
        TextView emptyView = view.findViewById(R.id.historyDayEmptyText);

        String dateKey = summary.getDateKey();
        rv.setLayoutManager(new LinearLayoutManager(this));

        Runnable[] reload = new Runnable[1];
        ActivityAdapter dayAdapter = new ActivityAdapter(new ActivityAdapter.EntryActionListener() {
            @Override
            public void onEditRide(RideEntry entry) {
                showRideDialog(entry);
            }

            @Override
            public void onDeleteRide(RideEntry entry) {
                new MaterialAlertDialogBuilder(MainActivity.this)
                        .setTitle("Delete Ride?")
                        .setMessage("Remove ride (" + CurrencyFormatter.formatPeso(entry.getGrossFare()) + " gross)?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (d, w) -> {
                            repository.deleteRide(entry.getId());
                            ScreenshotStorage.deleteIfOwned(MainActivity.this, entry.getScreenshotPath());
                            refreshUi();
                            if (reload[0] != null) {
                                reload[0].run();
                            }
                        })
                        .show();
            }

            @Override
            public void onViewScreenshot(RideEntry entry) {
                showScreenshotViewerDialog(entry);
            }

            @Override
            public void onEditExpense(ExpenseEntry entry) {
                showExpenseDialog(entry);
            }

            @Override
            public void onDeleteExpense(ExpenseEntry entry) {
                new MaterialAlertDialogBuilder(MainActivity.this)
                        .setTitle("Delete Expense?")
                        .setMessage("Remove " + entry.getCategory() + " (" + CurrencyFormatter.formatPeso(entry.getAmount()) + ")?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (d, w) -> {
                            repository.deleteExpense(entry.getId());
                            refreshUi();
                            if (reload[0] != null) {
                                reload[0].run();
                            }
                        })
                        .show();
            }
        });
        rv.setAdapter(dayAdapter);

        reload[0] = () -> {
            DailySummary fresh = repository.calculateSummary(dateKey);
            summaryView.setText(String.format(
                    Locale.US,
                    "%d trips • Gross %s • Comm -%s • Exp -%s • Net %s",
                    fresh.getRideCount(),
                    CurrencyFormatter.formatPeso(fresh.getTotalGross()),
                    CurrencyFormatter.formatPeso(fresh.getTotalCommission()),
                    CurrencyFormatter.formatPeso(fresh.getTotalExpenses()),
                    CurrencyFormatter.formatPeso(fresh.getNetProfit())));
            List<RideEntry> dayRides = repository.getRidesForDate(dateKey);
            List<ExpenseEntry> dayExpenses = repository.getExpensesForDate(dateKey);
            dayAdapter.submitData(dayRides, dayExpenses);
            boolean empty = dayRides.isEmpty() && dayExpenses.isEmpty();
            emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
            rv.setVisibility(empty ? View.GONE : View.VISIBLE);
        };
        reload[0].run();
        activeHistoryDayReload = reload[0];

        androidx.appcompat.app.AlertDialog dayDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(CurrencyFormatter.formatDisplayDate(dateKey))
                .setView(view)
                .setNeutralButton("Import Screenshot", (d, w) -> launchScreenshotPicker(false, dateKey))
                .setPositiveButton("Done", (d, w) -> refreshUi())
                .create();
        dayDialog.setOnDismissListener(d -> activeHistoryDayReload = null);
        dayDialog.show();
    }

    private String normalizeDateKeyOrToday(String input) {
        if (input != null && input.matches("\\d{4}-\\d{2}-\\d{2}")) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                sdf.setLenient(false);
                Date parsed = sdf.parse(input);
                if (parsed != null) {
                    return sdf.format(parsed);
                }
            } catch (ParseException ignored) {
            }
        }
        return CurrencyFormatter.todayDateKey();
    }

    private long resolveTimestampForDateKey(String dateKey) {
        if (CurrencyFormatter.todayDateKey().equals(dateKey)) {
            return System.currentTimeMillis();
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date d = sdf.parse(dateKey);
            if (d != null) {
                return d.getTime() + (12L * 60L * 60L * 1000L);
            }
        } catch (ParseException ignored) {
        }
        return System.currentTimeMillis();
    }

    private void pinGeocodedAddressToHeatmap(String label, String addressQuery, double grossFare) {
        if (!Geocoder.isPresent()) {
            Location loc = getBestCurrentLocation();
            if (loc != null) {
                repository.recordRidePickupSpot(label, loc.getLatitude(), loc.getLongitude(), grossFare);
            }
            return;
        }
        Geocoder geocoder = new Geocoder(this, new Locale("en", "PH"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocationName(addressQuery, 1, new Geocoder.GeocodeListener() {
                @Override
                public void onGeocode(@NonNull List<Address> addresses) {
                    if (!addresses.isEmpty()) {
                        Address addr = addresses.get(0);
                        runOnUiThread(() -> {
                            repository.recordRidePickupSpot(label, addr.getLatitude(), addr.getLongitude(), grossFare);
                            renderHeatmap();
                        });
                    }
                }
            });
        } else {
            runLegacyPickupGeocode(geocoder, label, addressQuery, grossFare);
        }
    }

    @SuppressWarnings("deprecation")
    private void runLegacyPickupGeocode(Geocoder geocoder, String label, String addressQuery, double grossFare) {
        backgroundExecutor.execute(() -> {
            try {
                List<Address> addresses = geocoder.getFromLocationName(addressQuery, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    Address addr = addresses.get(0);
                    runOnUiThread(() -> {
                        repository.recordRidePickupSpot(label, addr.getLatitude(), addr.getLongitude(), grossFare);
                        renderHeatmap();
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void showSelectedZoneCard(HotspotZone zone) {
        selectedZone = zone;
        if (selectedZoneCard == null) {
            return;
        }
        selectedZoneCard.setVisibility(View.VISIBLE);
        selectedZoneTitle.setText(zone.getName());
        selectedZoneSubtitle.setText(zone.getAreaTag() + " • " + zone.getPeakInfo());

        if (zone.isRoadAlert()) {
            selectedZoneBadge.setText(zone.getDemandTierLabel());
            selectedZoneBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.angkas_blue_soft));
            selectedZoneBadge.setTextColor(ContextCompat.getColor(this, R.color.navy_surface));
        } else {
            double eff = zone.getEffectiveIntensity();
            int pct = (int) Math.round(eff * 100.0);
            if (eff >= 0.85) {
                selectedZoneBadge.setText("CRITICAL " + pct + "%");
                selectedZoneBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.expense_red_soft));
                selectedZoneBadge.setTextColor(ContextCompat.getColor(this, R.color.expense_red));
            } else if (eff >= 0.65) {
                selectedZoneBadge.setText("FAIR " + pct + "%");
                selectedZoneBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.fair_orange_soft));
                selectedZoneBadge.setTextColor(ContextCompat.getColor(this, R.color.fair_orange));
            } else {
                selectedZoneBadge.setText("FEW " + pct + "%");
                selectedZoneBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.profit_green_soft));
                selectedZoneBadge.setTextColor(ContextCompat.getColor(this, R.color.profit_green));
            }
        }

        Location loc = getBestCurrentLocation();
        if (loc != null) {
            float[] dist = new float[1];
            Location.distanceBetween(loc.getLatitude(), loc.getLongitude(), zone.getLatitude(), zone.getLongitude(),
                    dist);
            float km = dist[0] / 1000f;
            int etaMin = Math.max(1, Math.round((km / 25f) * 60f));
            selectedZoneEta.setText(String.format(Locale.US, "%.1f km • ~%d min", km, etaMin));
            drawPreviewRoute(new GeoPoint(loc.getLatitude(), loc.getLongitude()),
                    new GeoPoint(zone.getLatitude(), zone.getLongitude()), zone);
        } else {
            selectedZoneEta.setText(zone.isUserLogged() ? zone.getBookingCount() + " bookings" : "Tap Go to navigate");
        }
        btnZoneRemove.setVisibility(zone.isUserLogged() ? View.VISIBLE : View.GONE);
    }

    private void drawPreviewRoute(GeoPoint start, GeoPoint end, HotspotZone targetZone) {
        backgroundExecutor.execute(() -> {
            RouteFetcher.RouteResult result = RouteFetcher.fetchRoute(start, end);
            runOnUiThread(() -> {
                if (mapView == null || selectedZone == null || !selectedZone.getId().equals(targetZone.getId())) {
                    return;
                }
                if (routePolyline != null) {
                    mapView.getOverlays().remove(routePolyline);
                }
                routePolyline = new Polyline(mapView);
                routePolyline.setPoints(result.points);
                routePolyline.getOutlinePaint().setColor(Color.rgb(0, 149, 218));
                routePolyline.getOutlinePaint().setStrokeWidth(10f);
                mapView.getOverlays().add(routePolyline);
                mapView.invalidate();

                float km = (float) (result.distanceMeters / 1000.0);
                int mins = Math.max(1, (int) Math.round(result.durationSeconds / 60.0));
                String tag = result.roadMatched ? "road" : "direct";
                selectedZoneEta.setText(String.format(Locale.US, "%.1f km • ~%d min (%s)", km, mins, tag));
            });
        });
    }

    private void showSettingsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null);
        TextInputEditText commInput = dialogView.findViewById(R.id.inputDefaultCommission);
        TextInputEditText goalInput = dialogView.findViewById(R.id.inputDailyGoal);

        commInput.setText(String.format(Locale.US, "%.1f", repository.getCommissionRate()));
        goalInput.setText(String.format(Locale.US, "%.0f", repository.getDailyGoal()));

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Rates, Goal & Backup")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    double rate = parseDoubleOrZero(commInput);
                    double goal = parseDoubleOrZero(goalInput);
                    if (rate > 100) {
                        Toast.makeText(this, "Commission % must be between 0 and 100", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    repository.setCommissionRate(rate);
                    repository.setDailyGoal(goal > 0 ? goal : RiderRepository.DEFAULT_DAILY_GOAL);
                    refreshUi();
                })
                .create();

        dialogView.findViewById(R.id.btnExportCsv).setOnClickListener(v -> {
            dialog.dismiss();
            exportCsvLauncher.launch("riders-helper-" + CurrencyFormatter.todayDateKey() + ".csv");
        });
        dialogView.findViewById(R.id.btnBackupJson).setOnClickListener(v -> {
            dialog.dismiss();
            exportBackupLauncher.launch("riders-helper-backup-" + CurrencyFormatter.todayDateKey() + ".json");
        });
        dialogView.findViewById(R.id.btnRestoreJson).setOnClickListener(v -> {
            dialog.dismiss();
            importBackupLauncher.launch(new String[] { "application/json", "text/plain", "*/*" });
        });

        dialog.show();
    }

    private void showWalletDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_wallet, null);
        SwitchMaterial switchEnabled = dialogView.findViewById(R.id.switchWalletEnabled);
        TextInputEditText balanceInput = dialogView.findViewById(R.id.inputWalletBalance);

        switchEnabled.setChecked(repository.isWalletEnabled());
        balanceInput.setText(String.format(Locale.US, "%.2f", repository.getWalletBalance()));

        bindTopUpChip(dialogView.findViewById(R.id.chipTopUp100), balanceInput, switchEnabled, 100.0);
        bindTopUpChip(dialogView.findViewById(R.id.chipTopUp300), balanceInput, switchEnabled, 300.0);
        bindTopUpChip(dialogView.findViewById(R.id.chipTopUp500), balanceInput, switchEnabled, 500.0);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Rider Wallet / Top-Up Credit")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    repository.setWalletEnabled(switchEnabled.isChecked());
                    repository.setWalletBalance(parseDoubleOrZero(balanceInput));
                    refreshUi();
                })
                .show();
    }

    private void showWazeReportDialog(@Nullable GeoPoint tappedPoint) {
        Location gpsLoc = tappedPoint == null ? getBestCurrentLocation() : null;
        GeoPoint mapCenter = (GeoPoint) mapView.getMapCenter();

        double lat;
        double lon;
        String locationLabel;
        if (tappedPoint != null) {
            lat = tappedPoint.getLatitude();
            lon = tappedPoint.getLongitude();
            locationLabel = "Tapped map location";
        } else if (gpsLoc != null) {
            lat = gpsLoc.getLatitude();
            lon = gpsLoc.getLongitude();
            locationLabel = "Your live GPS location";
        } else {
            lat = mapCenter.getLatitude();
            lon = mapCenter.getLongitude();
            locationLabel = "Current map center";
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_waze_report, null);
        TextView coordsText = dialogView.findViewById(R.id.reportCoordsText);
        coordsText.setText(String.format(Locale.US, "%s (%.4f, %.4f)", locationLabel, lat, lon));

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Report Booking Demand / Pin")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .create();

        long threeHoursLater = System.currentTimeMillis() + (3L * 3_600_000L);
        dialogView.findViewById(R.id.btnReportCritical).setOnClickListener(v -> {
            saveQuickWazePin("Critical Demand Area", HotspotZone.TYPE_DEMAND, 0.92, "Reported critical bookings", lat, lon, 0L);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportFair).setOnClickListener(v -> {
            saveQuickWazePin("Fair Demand Area", HotspotZone.TYPE_DEMAND, 0.72, "Reported steady bookings", lat, lon, 0L);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportFew).setOnClickListener(v -> {
            saveQuickWazePin("Quiet / Few Bookings", HotspotZone.TYPE_DEMAND, 0.45, "Reported few bookings", lat, lon, 0L);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportTraffic).setOnClickListener(v -> {
            saveQuickWazePin("Heavy Traffic Alert", HotspotZone.TYPE_TRAFFIC, 0.85, "Expires in 3 hours", lat, lon, threeHoursLater);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportFlood).setOnClickListener(v -> {
            saveQuickWazePin("Flooded Street Alert", HotspotZone.TYPE_FLOOD, 0.90, "Expires in 3 hours", lat, lon, threeHoursLater);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportGas).setOnClickListener(v -> {
            saveQuickWazePin("Gas Station / Cheap Fuel", HotspotZone.TYPE_GAS, 0.65, "Saved rider fuel stop", lat, lon, 0L);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportShade).setOnClickListener(v -> {
            saveQuickWazePin("Waiting / Shade Spot", HotspotZone.TYPE_SHADE, 0.60, "Saved rider waiting spot", lat, lon, 0L);
            dialog.dismiss();
        });
        dialogView.findViewById(R.id.btnReportCustom).setOnClickListener(v -> {
            dialog.dismiss();
            showPinBookerDialog(new GeoPoint(lat, lon), null);
        });

        dialog.show();
    }

    private void showZoneDetailsDialog(HotspotZone zone) {
        focusMapOnZone(zone);
    }

    private void startBubbleService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this,
                        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        launchFloatingBubbleService();
    }

    @SuppressLint("MissingPermission")
    private void startLiveLocationIfPermitted() {
        if (!hasLocationPermission() || !isDeviceGpsEnabled()) {
            updateGpsBanner();
            return;
        }
        if (myLocationOverlay != null && !myLocationOverlay.isMyLocationEnabled()) {
            myLocationOverlay.enableMyLocation();
            myLocationOverlay.runOnFirstFix(() -> runOnUiThread(() -> {
                GeoPoint fix = myLocationOverlay.getMyLocation();
                if (fix != null && !autoCenteredOnGps && activeNavId == R.id.nav_heatmap) {
                    autoCenteredOnGps = true;
                    mapView.getController().animateTo(fix);
                    mapView.getController().setZoom(14.8);
                    updateGpsBanner();
                    refreshHotspotCardsOnly();
                }
            }));
        }

        if (!locationUpdatesActive) {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm != null) {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 10f, gpsListener);
                }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 4000L, 15f, gpsListener);
                }
                locationUpdatesActive = true;
            }
        }
        if (latestLocation == null) {
            latestLocation = getLastKnownLocationSafe();
        }
        updateGpsBanner();
    }

    private void stopLiveLocationUpdates() {
        if (!locationUpdatesActive) {
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm != null) {
            lm.removeUpdates(gpsListener);
        }
        locationUpdatesActive = false;
    }

    private void syncBubbleIfRunning() {
        if (FloatingBubbleService.isRunning()) {
            Intent refreshIntent = new Intent(this, FloatingBubbleService.class);
            refreshIntent.setAction(FloatingBubbleService.ACTION_REFRESH);
            startService(refreshIntent);
        }
    }

    private void toggleFloatingBubble() {
        if (FloatingBubbleService.isRunning()) {
            Intent stopIntent = new Intent(this, FloatingBubbleService.class);
            stopIntent.setAction(FloatingBubbleService.ACTION_STOP);
            startService(stopIntent);
            btnToggleBubble.postDelayed(this::updateBubbleButtonState, 200);
            return;
        }

        if (!Settings.canDrawOverlays(this)) {
            pendingStartBubbleAfterPermission = true;
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Allow Floating Bubble")
                    .setMessage(
                            "To float Riders Helper over your Angkas app, allow \"Display over other apps\" on the next screen.")
                    .setNegativeButton("Cancel", (d, w) -> pendingStartBubbleAfterPermission = false)
                    .setPositiveButton("Allow", (d, w) -> {
                        Intent intent = new Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                        overlayPermissionLauncher.launch(intent);
                    })
                    .show();
            return;
        }

        startBubbleService();
    }

    private void toggleShiftFromDashboard() {
        if (repository.isShiftActive()) {
            repository.stopShift();
            Toast.makeText(this, "Shift timer stopped", Toast.LENGTH_SHORT).show();
        } else {
            repository.startShift();
            Toast.makeText(this, "Shift timer started", Toast.LENGTH_SHORT).show();
        }
        refreshUi();
    }

    private void updateActiveSection() {
        dashboardContainer.setVisibility(activeNavId == R.id.nav_dashboard ? View.VISIBLE : View.GONE);
        heatmapContainer.setVisibility(activeNavId == R.id.nav_heatmap ? View.VISIBLE : View.GONE);
        botContainer.setVisibility(activeNavId == R.id.nav_bot ? View.VISIBLE : View.GONE);
        historyContainer.setVisibility(activeNavId == R.id.nav_history ? View.VISIBLE : View.GONE);

        if (navigationView != null) {
            if (activeNavId == R.id.nav_heatmap) {
                navigationView.setCheckedItem(R.id.drawer_heatmap);
            } else if (activeNavId == R.id.nav_bot) {
                navigationView.setCheckedItem(R.id.drawer_bot);
            } else if (activeNavId == R.id.nav_history) {
                navigationView.setCheckedItem(R.id.drawer_history);
            } else {
                navigationView.setCheckedItem(R.id.drawer_earnings);
            }
        }

        if (activeNavId == R.id.nav_heatmap) {
            onEnterHeatmapTab();
        } else if (activeNavId == R.id.nav_history) {
            refreshHistory();
        } else if (activeNavId == R.id.nav_bot) {
            // Bot chat updates dynamically per query.
        } else {
            refreshDashboard();
            refreshTodayList();
        }
    }

    private void updateBubbleButtonState() {
        if (btnToggleBubble == null) {
            return;
        }
        boolean active = FloatingBubbleService.isRunning();
        btnToggleBubble.setText(active ? R.string.bubble_stop : R.string.bubble_start);
        int bgColor = active ? R.color.profit_green : R.color.angkas_blue;
        btnToggleBubble.setBackgroundColor(ContextCompat.getColor(this, bgColor));
    }

    private void updateDrawerHeaderStats() {
        if (navigationView == null || navigationView.getHeaderCount() == 0) {
            return;
        }
        View header = navigationView.getHeaderView(0);
        TextView quickStats = header.findViewById(R.id.drawerQuickStats);
        if (quickStats != null) {
            DailySummary summary = repository.calculateSummary(CurrencyFormatter.todayDateKey());
            String trips = summary.getRideCount() == 1 ? "1 trip" : summary.getRideCount() + " trips";
            quickStats.setText("Today Net: " + CurrencyFormatter.formatPeso(summary.getNetProfit()) + " • " + trips);
        }
    }

    private void updateGpsBanner() {
        if (gpsStatusText == null || gpsBadgeText == null) {
            return;
        }
        if (speedText != null) {
            Location loc = getBestCurrentLocation();
            int kmh = (loc != null && loc.hasSpeed()) ? Math.round(loc.getSpeed() * 3.6f) : 0;
            speedText.setText(String.valueOf(Math.max(0, kmh)));
        }
        if (btnFollowLocation != null) {
            boolean following = myLocationOverlay != null && myLocationOverlay.isFollowLocationEnabled();
            btnFollowLocation.setText(following ? "Following" : "Re-center");
        }
        if (!hasLocationPermission()) {
            gpsStatusText.setText("Tap Follow to allow GPS & blue dot");
            gpsBadgeText.setText("ALLOW GPS");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.angkas_blue_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.angkas_blue_dark));
            return;
        }
        if (!isDeviceGpsEnabled()) {
            gpsStatusText.setText("GPS is off — tap Follow to turn on");
            gpsBadgeText.setText("GPS OFF");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.expense_red_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.expense_red));
            return;
        }
        Location loc = getBestCurrentLocation();
        if (loc != null) {
            gpsStatusText.setText("Blue dot live • Twist 2 fingers to rotate");
            gpsBadgeText.setText("LIVE");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.profit_green_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.profit_green));
        } else {
            gpsStatusText.setText("Searching GPS lock • Twist 2 fingers to rotate");
            gpsBadgeText.setText("SEARCHING");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.angkas_blue_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.angkas_blue_dark));
        }
    }

    private void updateResetNorthLabel() {
        if (btnResetNorth == null || mapView == null) {
            return;
        }
        float raw = mapView.getMapOrientation();
        int deg = Math.round(((raw % 360f) + 360f) % 360f);
        if (deg == 360) {
            deg = 0;
        }
        btnResetNorth.setText("N " + deg + "°");
    }

    private void writeTextToUri(Uri uri, String content, String successMessage) {
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os != null) {
                os.write(content.getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Unable to save file", Toast.LENGTH_SHORT).show();

        }
    }
}
