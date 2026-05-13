package com.veronika.meteo;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    private static final int LOCATION_REQUEST_CODE = 2001;
    private static final int NOTIFICATION_REQUEST_CODE = 2002;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private AppDatabase db;
    private TextView tvTemp;
    private TextView tvHumidity;
    private TextView tvPressure;
    private TextView tvKp;
    private TextView tvRisk;
    private TextView tvAdvice;
    private TextView tvInsight;
    private long latestWeatherId = 0;
    private long lastRefreshClickMs = 0L;
    private Models.WeatherData latestWeatherSnapshot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = AppDatabase.getInstance(this);
        NotificationHelper.createChannels(this);
        requestPermissionsIfNeeded();

        tvTemp = findViewById(R.id.tvTemp);
        tvHumidity = findViewById(R.id.tvHumidity);
        tvPressure = findViewById(R.id.tvPressure);
        tvKp = findViewById(R.id.tvKp);
        tvRisk = findViewById(R.id.tvRisk);
        tvAdvice = findViewById(R.id.tvAdvice);
        tvInsight = findViewById(R.id.tvInsight);
        Button btnRefresh = findViewById(R.id.btnRefresh);
        Button btnDiary = findViewById(R.id.btnDiary);
        Button btnProfile = findViewById(R.id.btnProfile);

        btnRefresh.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (now - lastRefreshClickMs <= 450) {
                boolean sent = NotificationHelper.sendTestNotifications(this);
                Toast.makeText(this,
                        sent ? "Отправлены тестовые уведомления" : "Разрешите уведомления для приложения",
                        Toast.LENGTH_SHORT).show();
                lastRefreshClickMs = 0L;
                return;
            }
            lastRefreshClickMs = now;
            loadWeatherAndUpdateRisk();
        });
        btnDiary.setOnClickListener(v -> {
            Intent intent = new Intent(this, DiaryActivity.class);
            intent.putExtra("weather_data_id", latestWeatherId);
            startActivity(intent);
        });
        btnProfile.setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));

        loadWeatherAndUpdateRisk();
        refreshInsight();
    }

    private void loadWeatherAndUpdateRisk() {
        Location location = getLastLocationOrNull();
        double lat = location != null ? location.getLatitude() : 55.7558;
        double lon = location != null ? location.getLongitude() : 37.6176;

        NetworkClient.loadWeatherAndKp(lat, lon, (temp, humidity, pressure, tempDelta, kp) -> {
            int score = AppLogic.RiskCalculator.calculateScore(pressure - 742, tempDelta, humidity, kp);
            Models.RiskLevel level = AppLogic.RiskCalculator.resolve(score);
            io.execute(() -> {
                Models.WeatherData weather = new Models.WeatherData();
                weather.timestamp = System.currentTimeMillis();
                weather.temperature = temp;
                weather.humidity = humidity;
                weather.pressure = pressure;
                weather.tempDelta = tempDelta;
                weather.kpIndex = kp;
                weather.riskScore = score;
                weather.riskLevel = level.name();
                latestWeatherSnapshot = weather;
                latestWeatherId = db.appDao().insertWeather(weather);

                runOnUiThread(() -> {
                    tvTemp.setText("Температура: " + format1(temp) + "°C");
                    tvHumidity.setText("Влажность: " + humidity + "%");
                    tvPressure.setText("Давление: " + pressure + " мм рт.ст.");
                    tvKp.setText("Kp-индекс: " + kp);
                    tvRisk.setText("Индекс метеоопасности: " + levelToRu(level));
                    tvAdvice.setText(AppLogic.RiskCalculator.recommendation(level));
                    paintRisk(level);
                    NotificationHelper.notifyByConditions(this, kp, pressure, tempDelta);
                    refreshInsight();
                });
            });
        });
    }

    private void refreshInsight() {
        io.execute(() -> {
            Models.WeatherData weather = latestWeatherSnapshot;
            if (weather == null) {
                weather = db.appDao().getLatestWeather();
            }
            String insight = AppLogic.AnalyticsManager.buildInsight(
                    db.appDao().getDiaryEntries(),
                    db.appDao(),
                    weather
            );
            runOnUiThread(() -> tvInsight.setText(insight));
        });
    }

    private void paintRisk(Models.RiskLevel level) {
        int color = level == Models.RiskLevel.HIGH ? Color.parseColor("#F7D4D4")
                : level == Models.RiskLevel.MEDIUM ? Color.parseColor("#FFF3CD")
                : Color.parseColor("#DDF3E3");
        findViewById(R.id.mainRoot).setBackgroundColor(color);
    }

    private String levelToRu(Models.RiskLevel level) {
        if (level == Models.RiskLevel.HIGH) return "Высокий (красный)";
        if (level == Models.RiskLevel.MEDIUM) return "Средний (желтый)";
        return "Низкий (зеленый)";
    }

    private String format1(double value) {
        return String.format(Locale.getDefault(), "%.1f", value);
    }

    private void requestPermissionsIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, LOCATION_REQUEST_CODE);
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_REQUEST_CODE);
        }
    }

    private Location getLastLocationOrNull() {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return null;
            }
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm == null) return null;
            Location gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            Location net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            Location best = pickNewest(gps, net);
            if (best == null) return null;
            long age = System.currentTimeMillis() - best.getTime();
            return age <= TimeUnit.HOURS.toMillis(2) ? best : null;
        } catch (Exception e) {
            return null;
        }
    }

    private Location pickNewest(Location a, Location b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.getTime() >= b.getTime() ? a : b;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_REQUEST_CODE) {
            loadWeatherAndUpdateRisk();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshInsight();
    }
}
