package com.veronika.meteo;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.util.ArrayList;
import java.util.List;

public class Models {
    public enum RiskLevel {
        LOW,
        MEDIUM,
        HIGH
    }

    @Entity(tableName = "users")
    public static class User {
        @PrimaryKey
        public int id = 1;
        public int age;
        public String sensitivityType;
        public String chronicDiseases;
    }

    @Entity(tableName = "weather_data")
    public static class WeatherData {
        @PrimaryKey(autoGenerate = true)
        public long id;
        public long timestamp;
        public double temperature;
        public int humidity;
        public int pressure;
        public double tempDelta;
        public int kpIndex;
        public int riskScore;
        public String riskLevel;
    }

    @Entity(tableName = "diary_entries")
    public static class DiaryEntry {
        @PrimaryKey(autoGenerate = true)
        public long id;
        public long timestamp;
        public String wellbeing;
        public String symptomsCsv;
        public long weatherDataId;
    }

    public static String toCsv(List<String> list) {
        return String.join("|", list);
    }

    public static List<String> fromCsv(String csv) {
        List<String> result = new ArrayList<>();
        if (csv == null || csv.trim().isEmpty()) return result;
        String[] parts = csv.split("\\|");
        for (String part : parts) {
            result.add(part);
        }
        return result;
    }
}
