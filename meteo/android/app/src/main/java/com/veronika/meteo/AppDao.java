package com.veronika.meteo;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface AppDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertUser(Models.User user);

    @Query("SELECT * FROM users WHERE id = 1 LIMIT 1")
    Models.User getUser();

    @Insert
    long insertWeather(Models.WeatherData data);

    @Insert
    void insertDiary(Models.DiaryEntry entry);

    @Query("SELECT * FROM diary_entries ORDER BY timestamp DESC")
    List<Models.DiaryEntry> getDiaryEntries();

    @Query("SELECT * FROM weather_data WHERE id = :id LIMIT 1")
    Models.WeatherData getWeatherById(long id);

    @Query("SELECT * FROM weather_data ORDER BY timestamp DESC LIMIT 1")
    Models.WeatherData getLatestWeather();
}
