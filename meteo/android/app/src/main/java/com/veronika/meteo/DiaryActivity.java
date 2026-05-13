package com.veronika.meteo;

import android.os.Bundle;
import android.content.Intent;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DiaryActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private AppDatabase db;
    private long weatherDataId;
    private RecyclerView recycler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diary);
        db = AppDatabase.getInstance(this);
        weatherDataId = getIntent().getLongExtra("weather_data_id", 0);

        RadioButton rbGood = findViewById(R.id.rbGood);
        RadioButton rbNormal = findViewById(R.id.rbNormal);
        CheckBox cbHeadache = findViewById(R.id.cbHeadache);
        CheckBox cbSleepy = findViewById(R.id.cbSleepy);
        CheckBox cbFatigue = findViewById(R.id.cbFatigue);
        CheckBox cbJoints = findViewById(R.id.cbJoints);
        CheckBox cbIrritable = findViewById(R.id.cbIrritable);
        CheckBox cbPressure = findViewById(R.id.cbPressure);
        Button save = findViewById(R.id.btnSaveDiary);
        Button btnBackHome = findViewById(R.id.btnBackHomeDiary);
        recycler = findViewById(R.id.diaryRecycler);

        recycler.setLayoutManager(new LinearLayoutManager(this));
        btnBackHome.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        save.setOnClickListener(v -> {
            List<String> symptoms = new ArrayList<>();
            if (cbHeadache.isChecked()) symptoms.add("Головная боль");
            if (cbSleepy.isChecked()) symptoms.add("Сонливость");
            if (cbFatigue.isChecked()) symptoms.add("Усталость");
            if (cbJoints.isChecked()) symptoms.add("Боли в суставах");
            if (cbIrritable.isChecked()) symptoms.add("Раздражительность");
            if (cbPressure.isChecked()) symptoms.add("Скачки давления");

            String wellbeing = "Плохо";
            if (rbGood.isChecked()) wellbeing = "Хорошо";
            else if (rbNormal.isChecked()) wellbeing = "Нормально";

            Models.DiaryEntry entry = new Models.DiaryEntry();
            entry.timestamp = System.currentTimeMillis();
            entry.wellbeing = wellbeing;
            entry.symptomsCsv = Models.toCsv(symptoms);
            entry.weatherDataId = weatherDataId;

            io.execute(() -> {
                db.appDao().insertDiary(entry);
                List<Models.DiaryEntry> items = db.appDao().getDiaryEntries();
                String insight = AppLogic.AnalyticsManager.buildInsight(items, db.appDao(), db.appDao().getLatestWeather());
                List<DiaryAdapter.Item> uiItems = mapToUiItems(items);
                runOnUiThread(() -> {
                    recycler.setAdapter(new DiaryAdapter(uiItems));
                    Toast.makeText(this, "Запись сохранена. " + insight, Toast.LENGTH_LONG).show();
                });
            });
        });

        io.execute(() -> {
            List<Models.DiaryEntry> items = db.appDao().getDiaryEntries();
            List<DiaryAdapter.Item> uiItems = mapToUiItems(items);
            runOnUiThread(() -> recycler.setAdapter(new DiaryAdapter(uiItems)));
        });
    }

    private List<DiaryAdapter.Item> mapToUiItems(List<Models.DiaryEntry> entries) {
        List<DiaryAdapter.Item> result = new ArrayList<>();
        for (Models.DiaryEntry entry : entries) {
            DiaryAdapter.Item item = new DiaryAdapter.Item();
            item.timestamp = entry.timestamp;
            item.wellbeing = entry.wellbeing;
            item.symptomsCsv = entry.symptomsCsv;
            Models.WeatherData weather = db.appDao().getWeatherById(entry.weatherDataId);
            if (weather == null) {
                item.weatherText = "Погода: нет данных";
            } else {
                item.weatherText = "Погода: "
                        + String.format(Locale.getDefault(), "%.1f", weather.temperature)
                        + "°C, " + weather.pressure + " мм, Kp " + weather.kpIndex;
            }
            result.add(item);
        }
        return result;
    }
}
