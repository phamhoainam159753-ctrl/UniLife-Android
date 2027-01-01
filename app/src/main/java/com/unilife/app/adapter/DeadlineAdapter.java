package com.unilife.app.adapter;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.unilife.app.R;
import com.unilife.app.model.Deadline;
import com.unilife.app.utils.DateTimeUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter hiển thị danh sách Deadline pastel phẳng trên {@link com.unilife.app.activity.DeadlineActivity},
 * áp dụng mẫu {@code ViewHolder} theo NFR-12.
 */
public class DeadlineAdapter extends BaseAdapter {

    public interface OnDeadlineActionListener {
        void onToggleDone(Deadline deadline, boolean isChecked);

        void onDelete(Deadline deadline);
    }

    private final Context context;
    private final LayoutInflater inflater;
    private final List<Deadline> items = new ArrayList<>();
    private final OnDeadlineActionListener listener;

    public DeadlineAdapter(Context context, OnDeadlineActionListener listener) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.listener = listener;
    }

    public void setItems(List<Deadline> newItems) {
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
    public Deadline getItem(int position) {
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
            convertView = inflater.inflate(R.layout.item_deadline, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        Deadline item = getItem(position);
        boolean isDone = item.isDone();
        String todayIso = DateTimeUtils.getTodayIsoDate();
        boolean isOverdue = !isDone && DateTimeUtils.isOverdue(item.getDueDate(), todayIso);

        holder.cardDeadline.setCardBackgroundColor(resolveCardPastel(item, isOverdue));

        holder.cbDone.setOnCheckedChangeListener(null);
        holder.cbDone.setChecked(isDone);
        holder.cbDone.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (listener != null) {
                listener.onToggleDone(item, isChecked);
            }
        });

        holder.tvTitle.setText(item.getTitle());
        if (isDone) {
            holder.tvTitle.setPaintFlags(holder.tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        } else {
            holder.tvTitle.setPaintFlags(holder.tvTitle.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        }

        if (item.getSubjectName() != null && !item.getSubjectName().trim().isEmpty()) {
            holder.tvSubject.setVisibility(View.VISIBLE);
            holder.tvSubject.setText(item.getSubjectName().trim());
        } else {
            holder.tvSubject.setVisibility(View.GONE);
        }

        String displayDate = DateTimeUtils.formatDisplayDate(item.getDueDate());
        holder.tvDueDate.setText(context.getString(R.string.deadline_due_prefix, displayDate));

        if (isOverdue) {
            holder.tvDueDate.setTextColor(ContextCompat.getColor(context, R.color.status_danger));
            holder.tvUrgentBadge.setVisibility(View.VISIBLE);
            holder.tvUrgentBadge.setText(R.string.deadline_badge_overdue);
        } else if (!isDone && DateTimeUtils.isDueToday(item.getDueDate(), todayIso)) {
            holder.tvDueDate.setTextColor(ContextCompat.getColor(context, R.color.status_danger));
            holder.tvUrgentBadge.setVisibility(View.VISIBLE);
            holder.tvUrgentBadge.setText(R.string.deadline_badge_today);
        } else {
            holder.tvDueDate.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            holder.tvUrgentBadge.setVisibility(View.GONE);
        }

        bindPriority(holder.tvPriority, item.getPriority());
        bindStatus(holder.tvStatus, item.getStatus());

        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDelete(item);
            }
        });

        return convertView;
    }

    private int resolveCardPastel(Deadline item, boolean isOverdue) {
        if (item.isDone()) {
            return ContextCompat.getColor(context, R.color.pastel_mint_bg);
        }
        if (isOverdue || Deadline.PRIORITY_HIGH.equals(item.getPriority())) {
            return ContextCompat.getColor(context, R.color.pastel_rose_bg);
        }
        if (Deadline.PRIORITY_LOW.equals(item.getPriority())) {
            return ContextCompat.getColor(context, R.color.pastel_sky_bg);
        }
        return ContextCompat.getColor(context, R.color.pastel_lavender_bg);
    }

    private void bindPriority(TextView tv, String priority) {
        if (Deadline.PRIORITY_HIGH.equals(priority)) {
            tv.setText(R.string.deadline_priority_high);
            tv.setTextColor(ContextCompat.getColor(context, R.color.status_danger));
        } else if (Deadline.PRIORITY_LOW.equals(priority)) {
            tv.setText(R.string.deadline_priority_low);
            tv.setTextColor(ContextCompat.getColor(context, R.color.status_success));
        } else {
            tv.setText(R.string.deadline_priority_medium);
            tv.setTextColor(ContextCompat.getColor(context, R.color.status_warning));
        }
    }

    private void bindStatus(TextView tv, String status) {
        if (Deadline.STATUS_DONE.equals(status)) {
            tv.setText(R.string.deadline_status_done);
            tv.setTextColor(ContextCompat.getColor(context, R.color.status_success));
        } else if (Deadline.STATUS_DOING.equals(status)) {
            tv.setText(R.string.deadline_status_doing);
            tv.setTextColor(ContextCompat.getColor(context, R.color.primary));
        } else {
            tv.setText(R.string.deadline_status_todo);
            tv.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        }
    }

    static class ViewHolder {
        final MaterialCardView cardDeadline;
        final CheckBox cbDone;
        final TextView tvTitle;
        final TextView tvSubject;
        final TextView tvDueDate;
        final TextView tvPriority;
        final TextView tvStatus;
        final TextView tvUrgentBadge;
        final ImageButton btnDelete;

        ViewHolder(View root) {
            cardDeadline = root.findViewById(R.id.cardDeadlineItem);
            cbDone = root.findViewById(R.id.cbDeadlineDone);
            tvTitle = root.findViewById(R.id.tvDeadlineTitle);
            tvSubject = root.findViewById(R.id.tvDeadlineSubject);
            tvDueDate = root.findViewById(R.id.tvDeadlineDueDate);
            tvPriority = root.findViewById(R.id.tvDeadlinePriority);
            tvStatus = root.findViewById(R.id.tvDeadlineStatus);
            tvUrgentBadge = root.findViewById(R.id.tvDeadlineUrgentBadge);
            btnDelete = root.findViewById(R.id.btnDeadlineDelete);
        }
    }
}
