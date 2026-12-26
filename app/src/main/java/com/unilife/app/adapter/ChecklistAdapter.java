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

import com.unilife.app.R;
import com.unilife.app.model.NoteChecklist;
import com.unilife.app.utils.ThemeManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter hiển thị danh sách mục Checklist bên trong {@link com.unilife.app.activity.NoteDetailActivity},
 * áp dụng mẫu {@code ViewHolder} theo NFR-12.
 */
public class ChecklistAdapter extends BaseAdapter {

    public interface OnChecklistActionListener {
        void onToggleChecked(NoteChecklist item, boolean isChecked);

        void onDeleteItem(NoteChecklist item);
    }

    private final Context context;
    private final LayoutInflater inflater;
    private final List<NoteChecklist> items = new ArrayList<>();
    private final OnChecklistActionListener listener;
    private boolean darkTextOnLightBg = false;

    public ChecklistAdapter(Context context, OnChecklistActionListener listener) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.listener = listener;
    }

    public void setDarkTextOnLightBackground(boolean darkTextOnLightBg) {
        this.darkTextOnLightBg = darkTextOnLightBg;
        notifyDataSetChanged();
    }

    public void setItems(List<NoteChecklist> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public List<NoteChecklist> getItems() {
        return items;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public NoteChecklist getItem(int position) {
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
            convertView = inflater.inflate(R.layout.item_checklist, parent, false);
            holder = new ViewHolder(convertView);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        NoteChecklist item = getItem(position);
        boolean checked = item.isChecked();

        holder.cbItem.setOnCheckedChangeListener(null);
        holder.cbItem.setChecked(checked);
        holder.cbItem.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (listener != null) {
                listener.onToggleChecked(item, isChecked);
            }
        });

        holder.tvText.setText(item.getItemText());
        int primaryColor = darkTextOnLightBg
                ? androidx.core.content.ContextCompat.getColor(context, R.color.note_pastel_text)
                : ThemeManager.resolveColor(context, R.attr.unilifeTextPrimary);
        int secondaryColor = darkTextOnLightBg
                ? androidx.core.content.ContextCompat.getColor(context, R.color.note_pastel_text_muted)
                : ThemeManager.resolveColor(context, R.attr.unilifeTextSecondary);
        if (checked) {
            holder.tvText.setPaintFlags(holder.tvText.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvText.setTextColor(secondaryColor);
        } else {
            holder.tvText.setPaintFlags(holder.tvText.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvText.setTextColor(primaryColor);
        }

        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDeleteItem(item);
            }
        });

        return convertView;
    }

    static class ViewHolder {
        final CheckBox cbItem;
        final TextView tvText;
        final ImageButton btnDelete;

        ViewHolder(View root) {
            cbItem = root.findViewById(R.id.cbChecklistItem);
            tvText = root.findViewById(R.id.tvChecklistText);
            btnDelete = root.findViewById(R.id.btnChecklistDelete);
        }
    }
}
