package com.fancyskippers.riderapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.fancyskippers.riderapp.data.HotspotDataProvider;
import com.fancyskippers.riderapp.data.RiderRepository;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.HotspotZone;
import com.fancyskippers.riderapp.model.RideEntry;
import com.fancyskippers.riderapp.service.FloatingBubbleService;
import com.fancyskippers.riderapp.ui.ActivityAdapter;
import com.fancyskippers.riderapp.ui.HeatmapOverlay;
import com.fancyskippers.riderapp.ui.HistoryAdapter;
import com.fancyskippers.riderapp.ui.HotspotCardAdapter;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

/**
 * Main Riders Helper dashboard: earnings tracker, floating bubble, history, and live-GPS demand heatmap.
 */
public class MainActivity extends AppCompatActivity implements ActivityAdapter.DeleteListener {

    private static final GeoPoint METRO_MANILA_CENTER = new GeoPoint(14.5764, 121.0450);

    private RiderRepository repository;
    private ActivityAdapter activityAdapter;
    private HistoryAdapter historyAdapter;
    private HotspotCardAdapter hotspotCardAdapter;

    private View dashboardContainer;
    private View heatmapContainer;
    private View historyContainer;

    private TextView headerDateText;
    private TextView btnSettings;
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
    private MaterialButton btnClearToday;
    private MaterialButton btnToggleBubble;
    private RecyclerView todayRecyclerView;
    private RecyclerView historyRecyclerView;
    private RecyclerView hotspotRecyclerView;
    private BottomNavigationView bottomNavigation;
    private ChipGroup chipGroupMapFilter;
    private MapView mapView;
    private HeatmapOverlay heatmapOverlay;
    private MyLocationNewOverlay myLocationOverlay;
    private MapEventsOverlay mapEventsOverlay;

    private int activeNavId = R.id.nav_dashboard;
    private boolean mapInitialized = false;
    private boolean autoCenteredOnGps = false;
    private boolean pendingStartBubbleAfterPermission = false;
    private boolean locationUpdatesActive = false;
    @Nullable
    private Location latestLocation;

    private final BroadcastReceiver dataUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshUi();
        }
    };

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
                refreshHotspotCardsOnly();
            }
        }

        @Override
        public void onProviderEnabled(@NonNull String provider) {
            startLiveLocationIfPermitted();
            updateGpsBanner();
        }

        @Override
        public void onProviderDisabled(@NonNull String provider) {
            updateGpsBanner();
        }
    };

    private final ActivityResultLauncher<Intent> overlayPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (Settings.canDrawOverlays(this) && pendingStartBubbleAfterPermission) {
                    pendingStartBubbleAfterPermission = false;
                    startBubbleService();
                } else {
                    pendingStartBubbleAfterPermission = false;
                    updateBubbleButtonState();
                }
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    launchFloatingBubbleService());

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fine = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarse = result.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    enableAndCenterMyLocation();
                } else {
                    updateGpsBanner();
                    Toast.makeText(
                            this,
                            "Allow Location permission to show your live position on the heatmap.",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });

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
    protected void onStop() {
        try {
            unregisterReceiver(dataUpdateReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onStop();
    }

    private void bindViews() {
        dashboardContainer = findViewById(R.id.dashboardContainer);
        heatmapContainer = findViewById(R.id.heatmapContainer);
        historyContainer = findViewById(R.id.historyContainer);

        headerDateText = findViewById(R.id.headerDateText);
        btnSettings = findViewById(R.id.btnSettings);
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
        btnClearToday = findViewById(R.id.btnClearToday);
        btnToggleBubble = findViewById(R.id.btnToggleBubble);
        todayRecyclerView = findViewById(R.id.todayRecyclerView);
        historyRecyclerView = findViewById(R.id.historyRecyclerView);
        hotspotRecyclerView = findViewById(R.id.hotspotRecyclerView);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        chipGroupMapFilter = findViewById(R.id.chipGroupMapFilter);
        mapView = findViewById(R.id.mapView);
    }

    private void setupRecyclerViews() {
        activityAdapter = new ActivityAdapter(this);
        todayRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        todayRecyclerView.setAdapter(activityAdapter);

        historyAdapter = new HistoryAdapter();
        historyRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        historyRecyclerView.setAdapter(historyAdapter);

        hotspotCardAdapter = new HotspotCardAdapter(this::focusMapOnZone);
        hotspotRecyclerView.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        hotspotRecyclerView.setAdapter(hotspotCardAdapter);
    }

    private void setupActions() {
        findViewById(R.id.btnAddRide).setOnClickListener(v -> showAddRideDialog());
        findViewById(R.id.btnAddExpense).setOnClickListener(v -> showAddExpenseDialog());
        findViewById(R.id.btnQuickCalc).setOnClickListener(v -> showQuickCalcDialog());
        btnSettings.setOnClickListener(v -> showSettingsDialog());
        findViewById(R.id.btnShare).setOnClickListener(v -> shareDailySummary());
        btnToggleBubble.setOnClickListener(v -> toggleFloatingBubble());
        btnClearToday.setOnClickListener(v -> confirmClearToday());

        findViewById(R.id.btnMyLocation).setOnClickListener(v -> handleMyLocationClick());
        findViewById(R.id.btnPinBooker).setOnClickListener(v -> showPinBookerDialog(null));
        chipGroupMapFilter.setOnCheckedStateChangeListener((group, checkedIds) -> renderHeatmap());

        bottomNavigation.setOnItemSelectedListener(item -> {
            activeNavId = item.getItemId();
            updateActiveSection();
            return true;
        });
    }

    private void setupMap() {
        if (mapView == null) {
            return;
        }
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(12.5);
        mapView.getController().setCenter(METRO_MANILA_CENTER);

        heatmapOverlay = new HeatmapOverlay();

        GpsMyLocationProvider provider = new GpsMyLocationProvider(this);
        myLocationOverlay = new MyLocationNewOverlay(provider, mapView);
        myLocationOverlay.setDrawAccuracyEnabled(true);

        mapEventsOverlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                showPinBookerDialog(p);
                return true;
            }
        });
        mapInitialized = true;
    }

    private void updateActiveSection() {
        dashboardContainer.setVisibility(activeNavId == R.id.nav_dashboard ? View.VISIBLE : View.GONE);
        heatmapContainer.setVisibility(activeNavId == R.id.nav_heatmap ? View.VISIBLE : View.GONE);
        historyContainer.setVisibility(activeNavId == R.id.nav_history ? View.VISIBLE : View.GONE);

        if (activeNavId == R.id.nav_heatmap) {
            onEnterHeatmapTab();
        } else if (activeNavId == R.id.nav_history) {
            refreshHistory();
        } else {
            refreshDashboard();
            refreshTodayList();
        }
    }

    private void onEnterHeatmapTab() {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        } else {
            startLiveLocationIfPermitted();
        }
        renderHeatmap();
        updateGpsBanner();
    }

    private void refreshUi() {
        refreshDashboard();
        refreshTodayList();
        refreshHistory();
        updateBubbleButtonState();
        if (activeNavId == R.id.nav_heatmap) {
            renderHeatmap();
            updateGpsBanner();
        }
        syncBubbleIfRunning();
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
                        + " goal (" + Math.max(0, rawPct) + "%)"
        );

        grossText.setText(CurrencyFormatter.formatPeso(summary.getTotalGross()));
        commissionLabelText.setText(String.format(Locale.US, "Commission (%.0f%%)", commissionRate));
        commissionText.setText("-" + CurrencyFormatter.formatPeso(summary.getTotalCommission()));
        tipsText.setText("+" + CurrencyFormatter.formatPeso(summary.getTotalTips()));
        expensesText.setText("-" + CurrencyFormatter.formatPeso(summary.getTotalExpenses()));
        paymentBreakdownText.setText(
                "Cash: " + CurrencyFormatter.formatPeso(summary.getCashCollected())
                        + "  •  Cashless: " + CurrencyFormatter.formatPeso(summary.getCashlessEarnings())
                        + "  •  Avg/ride: " + CurrencyFormatter.formatPeso(summary.getAveragePerRide())
        );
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
                history.size() + " " + dayWord + " tracked • " + totalTrips + " total " + tripWord
        );
    }

    private List<HotspotZone> getFilteredZones() {
        int filterId = chipGroupMapFilter.getCheckedChipId();
        boolean includeHotspots = filterId != R.id.chipFilterPins;
        boolean includeUserPins = filterId != R.id.chipFilterHotspots;

        List<HotspotZone> visibleZones = new ArrayList<>();
        if (includeHotspots) {
            visibleZones.addAll(HotspotDataProvider.getEstimatedHotspots());
        }
        if (includeUserPins) {
            visibleZones.addAll(repository.getBookerPins());
        }
        return visibleZones;
    }

    private void renderHeatmap() {
        if (!mapInitialized || mapView == null) {
            return;
        }
        heatmapWindowBanner.setText(
                HotspotDataProvider.getCurrentWindowLabel() + " • Demand Heatmap"
        );

        List<HotspotZone> visibleZones = getFilteredZones();
        heatmapOverlay.setZones(visibleZones);

        mapView.getOverlays().clear();
        mapView.getOverlays().add(mapEventsOverlay);
        mapView.getOverlays().add(heatmapOverlay);

        for (HotspotZone zone : visibleZones) {
            Marker marker = new Marker(mapView);
            marker.setPosition(new GeoPoint(zone.getLatitude(), zone.getLongitude()));
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            marker.setTitle(zone.getName());
            marker.setOnMarkerClickListener((m, mv) -> {
                showZoneDetailsDialog(zone);
                return true;
            });
            mapView.getOverlays().add(marker);
        }

        if (myLocationOverlay != null) {
            mapView.getOverlays().add(myLocationOverlay);
        }
        mapView.invalidate();
        hotspotCardAdapter.submitData(visibleZones, getBestCurrentLocation());
    }

    private void refreshHotspotCardsOnly() {
        hotspotCardAdapter.submitData(getFilteredZones(), getBestCurrentLocation());
    }

    private void focusMapOnZone(HotspotZone zone) {
        if (mapView == null) {
            return;
        }
        GeoPoint point = new GeoPoint(zone.getLatitude(), zone.getLongitude());
        mapView.getController().animateTo(point);
        mapView.getController().setZoom(15.2);
        Toast.makeText(this, zone.getName() + " — " + zone.getPeakInfo(), Toast.LENGTH_SHORT).show();
    }

    private void showZoneDetailsDialog(HotspotZone zone) {
        int demandPct = (int) Math.round(zone.getIntensity() * 100.0);
        String message = zone.getAreaTag()
                + "\n\nDemand Level: " + demandPct + "%"
                + "\n" + zone.getPeakInfo()
                + (zone.isUserLogged()
                        ? "\n\nSource: Your pinned booker spot"
                        : "\n\nSource: Estimated commuter hub (live Angkas server data is private)");

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(zone.getName())
                .setMessage(message)
                .setPositiveButton("Focus", (d, w) -> focusMapOnZone(zone))
                .setNeutralButton("Close", null);

        if (zone.isUserLogged()) {
            builder.setNegativeButton("Remove Pin", (d, w) -> {
                repository.deleteBookerPin(zone.getId());
                renderHeatmap();
            });
        }
        builder.show();
    }

    private boolean hasLocationPermission() {
        boolean fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        return fine || coarse;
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

    private void handleMyLocationClick() {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }
        if (!isDeviceGpsEnabled()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Turn On Device Location?")
                    .setMessage("Your phone's GPS/Location is currently off. Turn it on to show your blue location dot on the heatmap.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Open Location Settings", (d, w) ->
                            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                    .show();
            return;
        }
        enableAndCenterMyLocation();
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

    private void updateGpsBanner() {
        if (gpsStatusText == null || gpsBadgeText == null) {
            return;
        }
        if (!hasLocationPermission()) {
            gpsStatusText.setText("Tap My Location to allow GPS & show blue dot");
            gpsBadgeText.setText("ALLOW GPS");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.angkas_blue_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.angkas_blue_dark));
            return;
        }
        if (!isDeviceGpsEnabled()) {
            gpsStatusText.setText("Phone GPS is off — tap My Location to turn on");
            gpsBadgeText.setText("GPS OFF");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.expense_red_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.expense_red));
            return;
        }
        Location loc = getBestCurrentLocation();
        if (loc != null) {
            gpsStatusText.setText("Your blue dot is live • Nearest spots sorted below");
            gpsBadgeText.setText("LIVE");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.profit_green_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.profit_green));
        } else {
            gpsStatusText.setText("Searching for GPS lock • Estimated hotspots shown");
            gpsBadgeText.setText("SEARCHING");
            gpsBadgeText.setBackgroundColor(ContextCompat.getColor(this, R.color.angkas_blue_soft));
            gpsBadgeText.setTextColor(ContextCompat.getColor(this, R.color.angkas_blue_dark));
        }
    }

    private void showPinBookerDialog(@Nullable GeoPoint tappedPoint) {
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
                            0.90,
                            note,
                            true
                    );
                    repository.addBookerPin(pin);
                    renderHeatmap();
                    Toast.makeText(this, "Pinned \"" + name + "\" on heatmap", Toast.LENGTH_SHORT).show();
                })
                .show();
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
                    .setMessage("To float Riders Helper over your Angkas app, allow \"Display over other apps\" on the next screen.")
                    .setNegativeButton("Cancel", (d, w) -> pendingStartBubbleAfterPermission = false)
                    .setPositiveButton("Allow", (d, w) -> {
                        Intent intent = new Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName())
                        );
                        overlayPermissionLauncher.launch(intent);
                    })
                    .show();
            return;
        }

        startBubbleService();
    }

    private void startBubbleService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        launchFloatingBubbleService();
    }

    private void launchFloatingBubbleService() {
        Intent serviceIntent = new Intent(this, FloatingBubbleService.class);
        ContextCompat.startForegroundService(this, serviceIntent);
        btnToggleBubble.postDelayed(this::updateBubbleButtonState, 250);
        Toast.makeText(this, "Floating bubble active — you can now open Angkas!", Toast.LENGTH_SHORT).show();
    }

    private void syncBubbleIfRunning() {
        if (FloatingBubbleService.isRunning()) {
            Intent refreshIntent = new Intent(this, FloatingBubbleService.class);
            refreshIntent.setAction(FloatingBubbleService.ACTION_REFRESH);
            startService(refreshIntent);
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

    private void showAddRideDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_ride, null);
        TextInputEditText inputGross = dialogView.findViewById(R.id.inputGrossFare);
        TextInputEditText inputTip = dialogView.findViewById(R.id.inputTip);
        TextInputEditText inputNote = dialogView.findViewById(R.id.inputRideNote);
        MaterialButtonToggleGroup paymentToggle = dialogView.findViewById(R.id.togglePaymentMethod);
        TextView previewText = dialogView.findViewById(R.id.ridePreviewText);

        double commissionRate = repository.getCommissionRate();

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
                    String.format(Locale.US, "Commission (%.0f%%): -%s\nNet Ride Earnings: %s",
                            commissionRate,
                            CurrencyFormatter.formatPeso(comm),
                            CurrencyFormatter.formatPeso(net))
            );
        };
        addAfterChangeListener(updatePreview, inputGross, inputTip);
        updatePreview.run();

        new MaterialAlertDialogBuilder(this)
                .setTitle("Log Completed Ride")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Ride", (dialog, which) -> {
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

                    RideEntry entry = new RideEntry(
                            UUID.randomUUID().toString(),
                            CurrencyFormatter.todayDateKey(),
                            System.currentTimeMillis(),
                            gross,
                            tip,
                            commissionRate,
                            paymentMethod,
                            note
                    );
                    repository.addRide(entry);
                    refreshUi();
                })
                .show();
    }

    private void showAddExpenseDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_expense, null);
        ChipGroup categoryGroup = dialogView.findViewById(R.id.chipGroupExpenseCategory);
        TextInputEditText inputAmount = dialogView.findViewById(R.id.inputExpenseAmount);
        TextInputEditText inputNote = dialogView.findViewById(R.id.inputExpenseNote);

        bindAmountPreset(dialogView.findViewById(R.id.chipExp50), inputAmount, "50");
        bindAmountPreset(dialogView.findViewById(R.id.chipExp100), inputAmount, "100");
        bindAmountPreset(dialogView.findViewById(R.id.chipExp200), inputAmount, "200");
        bindAmountPreset(dialogView.findViewById(R.id.chipExp300), inputAmount, "300");

        new MaterialAlertDialogBuilder(this)
                .setTitle("Log Rider Expense")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save Expense", (dialog, which) -> {
                    double amount = parseDoubleOrZero(inputAmount);
                    if (amount <= 0) {
                        Toast.makeText(this, "Enter an expense amount greater than 0", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String category = resolveSelectedChipText(categoryGroup, "Fuel");
                    String note = inputNote.getText() == null ? "" : inputNote.getText().toString();

                    ExpenseEntry entry = new ExpenseEntry(
                            UUID.randomUUID().toString(),
                            CurrencyFormatter.todayDateKey(),
                            System.currentTimeMillis(),
                            category,
                            amount,
                            note
                    );
                    repository.addExpense(entry);
                    refreshUi();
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
                            + "\nDaily Goal Progress: " + goalPct + "% of " + CurrencyFormatter.formatPeso(dailyGoal)
            );
        };

        addAfterChangeListener(updateCalc, grossInput, commInput, tipsInput, expInput);
        updateCalc.run();

        new MaterialAlertDialogBuilder(this)
                .setTitle("Quick Earnings Calculator")
                .setView(dialogView)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showSettingsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null);
        TextInputEditText commInput = dialogView.findViewById(R.id.inputDefaultCommission);
        TextInputEditText goalInput = dialogView.findViewById(R.id.inputDailyGoal);

        commInput.setText(String.format(Locale.US, "%.1f", repository.getCommissionRate()));
        goalInput.setText(String.format(Locale.US, "%.0f", repository.getDailyGoal()));

        new MaterialAlertDialogBuilder(this)
                .setTitle("Rates & Daily Goal")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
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
                .show();
    }

    private void shareDailySummary() {
        DailySummary summary = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        String text = CurrencyFormatter.buildShareSummary(summary, repository.getDailyGoal());
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(intent, "Share Daily Earnings Summary"));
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

    @Override
    public void onDeleteRide(RideEntry entry) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Ride?")
                .setMessage("Remove ride (" + CurrencyFormatter.formatPeso(entry.getGrossFare()) + " gross)?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    repository.deleteRide(entry.getId());
                    refreshUi();
                })
                .show();
    }

    @Override
    public void onDeleteExpense(ExpenseEntry entry) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Expense?")
                .setMessage("Remove " + entry.getCategory() + " (" + CurrencyFormatter.formatPeso(entry.getAmount()) + ")?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    repository.deleteExpense(entry.getId());
                    refreshUi();
                })
                .show();
    }

    private void bindAmountPreset(Chip chip, EditText target, String value) {
        chip.setOnClickListener(v -> {
            target.setText(value);
            target.setSelection(value.length());
        });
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

    private void addAfterChangeListener(Runnable onChange, EditText... fields) {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                onChange.run();
            }
        };
        for (EditText field : fields) {
            field.addTextChangedListener(watcher);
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
}
