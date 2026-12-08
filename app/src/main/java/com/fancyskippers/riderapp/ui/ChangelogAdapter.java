package com.fancyskippers.riderapp.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.fancyskippers.riderapp.R;
import com.fancyskippers.riderapp.data.ChangelogProvider.ChangeType;
import com.fancyskippers.riderapp.data.ChangelogProvider.ChangelogEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders categorized Added / Updated / Fixed / Removed release notes with version and date.
 */
public class ChangelogAdapter extends RecyclerView.Adapter<ChangelogAdapter.ChangelogViewHolder> {

    private final List<ChangelogEntry> items = new ArrayList<>();

    public void submitData(List<ChangelogEntry> entries) {
        items.clear();
        items.addAll(entries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChangelogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_changelog_entry, parent, false);
        return new ChangelogViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChangelogViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ChangelogViewHolder extends RecyclerView.ViewHolder {
        private final TextView typeBadge;
        private final TextView versionText;
        private final TextView dateText;
        private final TextView titleText;
        private final TextView descText;

        ChangelogViewHolder(@NonNull View itemView) {
            super(itemView);
            typeBadge = itemView.findViewById(R.id.changelogTypeBadge);
            versionText = itemView.findViewById(R.id.changelogVersionText);
            dateText = itemView.findViewById(R.id.changelogDateText);
            titleText = itemView.findViewById(R.id.changelogTitleText);
            descText = itemView.findViewById(R.id.changelogDescText);
        }

        void bind(ChangelogEntry entry) {
            typeBadge.setText(entry.type.getLabel().toUpperCase(Locale.US));
            if (entry.type == ChangeType.ADDED) {
                typeBadge.setBackgroundColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.profit_green_soft));
                typeBadge.setTextColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.profit_green));
            } else if (entry.type == ChangeType.UPDATED) {
                typeBadge.setBackgroundColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.angkas_blue_soft));
                typeBadge.setTextColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.angkas_blue_dark));
            } else if (entry.type == ChangeType.FIXED) {
                typeBadge.setBackgroundColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.fair_orange_soft));
                typeBadge.setTextColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.fair_orange));
            } else {
                typeBadge.setBackgroundColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.expense_red_soft));
                typeBadge.setTextColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.expense_red));
            }

            versionText.setText(entry.version);
            dateText.setText(entry.date);
            titleText.setText(entry.title);
            descText.setText(entry.description);
        }
    }
}
