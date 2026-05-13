package com.veronika.meteo;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DiaryAdapter extends RecyclerView.Adapter<DiaryAdapter.Holder> {
    public static class Item {
        public long timestamp;
        public String wellbeing;
        public String symptomsCsv;
        public String weatherText;
    }

    private final List<Item> items;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());

    public DiaryAdapter(List<Item> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_diary, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Item item = items.get(position);
        holder.time.setText(dateFormat.format(new Date(item.timestamp)));
        holder.wellbeing.setText("Самочувствие: " + item.wellbeing);
        holder.symptoms.setText("Симптомы: " + (item.symptomsCsv == null || item.symptomsCsv.isEmpty() ? "нет" : item.symptomsCsv.replace("|", ", ")));
        holder.weather.setText(item.weatherText);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        TextView time, wellbeing, symptoms, weather;
        Holder(@NonNull View itemView) {
            super(itemView);
            time = itemView.findViewById(R.id.itemTime);
            wellbeing = itemView.findViewById(R.id.itemWellbeing);
            symptoms = itemView.findViewById(R.id.itemSymptoms);
            weather = itemView.findViewById(R.id.itemWeather);
        }
    }
}
