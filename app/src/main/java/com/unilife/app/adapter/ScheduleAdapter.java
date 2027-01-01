package com.unilife.app.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.unilife.app.R;
import com.unilife.app.model.Schedule;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter hiển thị danh sách môn học theo Timeline pastel trên {@link com.unilife.app.activity.ScheduleActivity},
 * áp dụng bắt buộc mẫu {@code ViewHolder} theo NFR-12.
 */
public class ScheduleAdapter extends BaseAdapter {

    public interface OnScheduleActionListener {
        void onEdit(Schedule schedule);

        void onDelete(Schedule schedule);
    }

    private static final int[] PASTEL_FALLBACKS = {
            R.color.pastel_lavender_bg,
            R.color.pastel_mint_bg,
            R.color.pastel_rose_bg,
            R.color.pastel_sky_bg,
            R.color.pastel_cream_bg
    };

    private final Context context;
    private final LayoutInflater inflater;
    private final List<Schedule> items = new ArrayList<>();
    private final OnScheduleActionListener listener;

    public ScheduleAdapter(Context context, OnScheduleActionListener listener) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.listener = listener;
    }

    public void setItems(List<Schedule> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Schedule getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).getId();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_schedule, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        Schedule item = getItem(position);
        int bgColor = resolvePastelCardColor(item.getColorHex(), position);
        holder.cardSchedule.setCardBackgroundColor(bgColor);

        holder.tvStart.setText(item.getStartTime() != null ? item.getStartTime() : "");
        holder.tvEnd.setText(item.getEndTime() != null ? item.getEndTime() : "");
        holder.tvTime.setText(context.getString(R.string.schedule_time_range,
                item.getStartTime(), item.getEndTime()));
        holder.tvSubject.setText(item.getSubjectName());

        StringBuilder meta = new StringBuilder();
        if (item.getRoom() != null && !item.getRoom().trim().isEmpty()) {
            meta.append(context.getString(R.string.schedule_room_prefix, item.getRoom().trim()));
        } else {
            meta.append(context.getString(R.string.schedule_no_room));
        }
        if (item.getLecturer() != null && !item.getLecturer().trim().isEmpty()) {
            meta.append(" · ").append(context.getString(R.string.schedule_lecturer_prefix,
                    item.getLecturer().trim()));
        }
        holder.tvMeta.setText(meta.toString());

        holder.btnEdit.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEdit(item);
            }
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDelete(item);
            }
        });

        return convertView;
    }

    private int resolvePastelCardColor(String colorHex, int position) {
        if (colorHex == null || colorHex.trim().isEmpty()) {
            return ContextCompat.getColor(context, PASTEL_FALLBACKS[position % PASTEL_FALLBACKS.length]);
        }
        String hex = colorHex.trim().toUpperCase();
        // Ánh xạ cả mã màu đậm cũ lẫn mã màu pastel mới về hệ pastel Taskhive
        if ("#5B4BDB".equals(hex) || "#E8DDF7".equals(hex)) {
            return ContextCompat.getColor(context, R.color.pastel_lavender_bg);
        }
        if ("#10B981".equals(hex) || "#DCECE3".equals(hex)) {
            return ContextCompat.getColor(context, R.color.pastel_mint_bg);
        }
        if ("#F59E0B".equals(hex) || "#F5EEDB".equals(hex)) {
            return ContextCompat.getColor(context, R.color.pastel_cream_bg);
        }
        if ("#EF4444".equals(hex) || "#EC4899".equals(hex) || "#F5DFDF".equals(hex)) {
            return ContextCompat.getColor(context, R.color.pastel_rose_bg);
        }
        if ("#3B82F6".equals(hex) || "#DFECF8".equals(hex)) {
            return ContextCompat.getColor(context, R.color.pastel_sky_bg);
        }
        if ("#E2E8F0".equals(hex)) {
            return ContextCompat.getColor(context, R.color.pastel_slate_bg);
        }
        return ContextCompat.getColor(context, PASTEL_FALLBACKS[position % PASTEL_FALLBACKS.length]);
    }

    static class ViewHolder {
        final MaterialCardView cardSchedule;
        final TextView tvStart;
        final TextView tvEnd;
        final TextView tvTime;
        final TextView tvSubject;
        final TextView tvMeta;
        final ImageButton btnEdit;
        final ImageButton btnDelete;

        ViewHolder(View root) {
            cardSchedule = root.findViewById(R.id.cardScheduleItem);
            tvStart = root.findViewById(R.id.tvScheduleStart);
            tvEnd = root.findViewById(R.id.tvScheduleEnd);
            tvTime = root.findViewById(R.id.tvScheduleTime);
            tvSubject = root.findViewById(R.id.tvScheduleSubject);
            tvMeta = root.findViewById(R.id.tvScheduleMeta);
            btnEdit = root.findViewById(R.id.btnScheduleEdit);
            btnDelete = root.findViewById(R.id.btnScheduleDelete);
        }
    }
}
