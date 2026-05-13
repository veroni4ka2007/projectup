package com.veronika.meteo;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProfileActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        AppDatabase db = AppDatabase.getInstance(this);

        EditText etAge = findViewById(R.id.etAge);
        Spinner spSensitivity = findViewById(R.id.spSensitivity);
        Spinner spDiseases = findViewById(R.id.spDiseases);
        Switch swKp = findViewById(R.id.swNotifyKp);
        Switch swPressure = findViewById(R.id.swNotifyPressure);
        Switch swTemp = findViewById(R.id.swNotifyTemp);
        android.widget.TextView tvMlSummary = findViewById(R.id.tvMlSummary);
        Button btnBackHome = findViewById(R.id.btnBackHomeProfile);
        Button btnSave = findViewById(R.id.btnSaveProfile);

        String[] sensitivityOptions = {
                "Слабая",
                "Умеренная",
                "Сильная",
                "Не знаю"
        };
        String[] diseaseOptions = {
                "Нет",
                "Гипертония",
                "Гипотония",
                "Вегетососудистая дистония",
                "Сердечно-сосудистые заболевания",
                "Мигрень"
        };
        ArrayAdapter<String> sensitivityAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, sensitivityOptions);
        sensitivityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSensitivity.setAdapter(sensitivityAdapter);

        ArrayAdapter<String> diseasesAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, diseaseOptions);
        diseasesAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spDiseases.setAdapter(diseasesAdapter);

        SharedPreferences prefs = getSharedPreferences(NotificationHelper.PREFS, Context.MODE_PRIVATE);
        etAge.setText(prefs.getString("age", ""));
        setSpinnerSelection(spSensitivity, prefs.getString("sensitivity", "Не знаю"));
        setSpinnerSelection(spDiseases, prefs.getString("diseases", "Нет"));
        swKp.setChecked(prefs.getBoolean("notify_kp", true));
        swPressure.setChecked(prefs.getBoolean("notify_pressure", true));
        swTemp.setChecked(prefs.getBoolean("notify_temp", true));
        refreshMlSummary(db, tvMlSummary);

        btnBackHome.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        btnSave.setOnClickListener(v -> {
            prefs.edit()
                    .putString("age", etAge.getText().toString().trim())
                    .putString("sensitivity", String.valueOf(spSensitivity.getSelectedItem()))
                    .putString("diseases", String.valueOf(spDiseases.getSelectedItem()))
                    .putBoolean("notify_kp", swKp.isChecked())
                    .putBoolean("notify_pressure", swPressure.isChecked())
                    .putBoolean("notify_temp", swTemp.isChecked())
                    .apply();
            Toast.makeText(this, "Профиль и настройки сохранены", Toast.LENGTH_SHORT).show();
            refreshMlSummary(db, tvMlSummary);
        });
    }

    private void refreshMlSummary(AppDatabase db, android.widget.TextView tvMlSummary) {
        io.execute(() -> {
            String summary = AppLogic.AnalyticsManager.buildMlProfileSummary(
                    db.appDao().getDiaryEntries(),
                    db.appDao()
            );
            runOnUiThread(() -> tvMlSummary.setText(summary));
        });
    }

    private void setSpinnerSelection(Spinner spinner, String value) {
        ArrayAdapter<?> adapter = (ArrayAdapter<?>) spinner.getAdapter();
        for (int i = 0; i < adapter.getCount(); i++) {
            if (String.valueOf(adapter.getItem(i)).equals(value)) {
                spinner.setSelection(i);
                return;
            }
        }
    }
}
