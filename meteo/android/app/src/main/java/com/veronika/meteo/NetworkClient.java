package com.veronika.meteo;

import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.GET;
import retrofit2.http.Query;
import retrofit2.http.Url;

public class NetworkClient {
    public interface WeatherCallback {
        void onResult(double temp, int humidity, int pressure, double tempDelta, int kp);
    }

    public interface OpenMeteoApi {
        @GET("v1/forecast")
        Call<OpenMeteoResponse> now(
                @Query("latitude") double lat,
                @Query("longitude") double lon,
                @Query("current") String current,
                @Query("daily") String daily,
                @Query("timezone") String timezone,
                @Query("forecast_days") int days
        );
    }

    public interface KpApi {
        @GET
        Call<ResponseBody> latestKp(@Url String url);
    }

    private static Retrofit weatherRetrofit() {
        HttpLoggingInterceptor logger = new HttpLoggingInterceptor();
        logger.setLevel(HttpLoggingInterceptor.Level.BASIC);
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(logger).build();
        return new Retrofit.Builder()
                .baseUrl("https://api.open-meteo.com/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    private static Retrofit kpRetrofit() {
        return new Retrofit.Builder()
                .baseUrl("https://services.swpc.noaa.gov/")
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    public static void loadWeatherAndKp(double lat, double lon, @NonNull WeatherCallback callback) {
        OpenMeteoApi weatherApi = weatherRetrofit().create(OpenMeteoApi.class);
        KpApi kpApi = kpRetrofit().create(KpApi.class);

        weatherApi.now(
                lat,
                lon,
                "temperature_2m,relative_humidity_2m,surface_pressure",
                "temperature_2m_max,temperature_2m_min",
                "auto",
                1
        ).enqueue(new Callback<>() {
            @Override
            public void onResponse(@NonNull Call<OpenMeteoResponse> call, @NonNull Response<OpenMeteoResponse> response) {
                OpenMeteoResponse meteo = response.body();
                if (!response.isSuccessful() || meteo == null || meteo.current == null) {
                    callback.onResult(0, 60, 742, 7, 3);
                    return;
                }
                double tempDelta = 7.0;
                if (meteo.daily != null
                        && meteo.daily.temperature_2m_max != null
                        && meteo.daily.temperature_2m_min != null
                        && meteo.daily.temperature_2m_max.length > 0
                        && meteo.daily.temperature_2m_min.length > 0) {
                    tempDelta = meteo.daily.temperature_2m_max[0] - meteo.daily.temperature_2m_min[0];
                }
                loadKpAndFinish(kpApi, meteo, tempDelta, callback);
            }

            @Override
            public void onFailure(@NonNull Call<OpenMeteoResponse> call, @NonNull Throwable t) {
                callback.onResult(0, 60, 742, 7, 3);
            }
        });
    }

    private static void loadKpAndFinish(KpApi kpApi, OpenMeteoResponse meteo, double tempDelta, WeatherCallback callback) {
        kpApi.latestKp("json/planetary_k_index_1m.json").enqueue(new Callback<>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call, @NonNull Response<ResponseBody> response) {
                int kp = 3;
                try {
                    ResponseBody body = response.body();
                    if (body != null) {
                        JSONArray arr = new JSONArray(body.string());
                        if (arr.length() > 0) {
                            JSONObject last = arr.getJSONObject(arr.length() - 1);
                            kp = (int) Math.round(last.optDouble("kp_index", 3));
                        }
                    }
                } catch (Exception e) {
                    Log.e("NetworkClient", "Kp parse error", e);
                }
                callback.onResult(
                        meteo.current.temperature_2m,
                        meteo.current.relative_humidity_2m,
                        (int) Math.round(meteo.current.surface_pressure * 0.75006),
                        tempDelta,
                        kp
                );
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                callback.onResult(
                        meteo.current.temperature_2m,
                        meteo.current.relative_humidity_2m,
                        (int) Math.round(meteo.current.surface_pressure * 0.75006),
                        tempDelta,
                        3
                );
            }
        });
    }

    public static class OpenMeteoResponse {
        public Current current;
        public Daily daily;
        public static class Current {
            public double temperature_2m;
            public int relative_humidity_2m;
            public double surface_pressure;
        }
        public static class Daily {
            public double[] temperature_2m_max;
            public double[] temperature_2m_min;
        }
    }
}
