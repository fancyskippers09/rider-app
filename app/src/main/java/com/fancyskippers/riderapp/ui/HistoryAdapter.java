package com.fancyskippers.riderapp.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.fancyskippers.riderapp.R;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays daily aggregated earnings summaries in the History tab.
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder> {

    public interface OnDayClickListener {
        void onDayClick(DailySummary summary);
    }

    private final List<DailySummary> items = new ArrayList<>();
    private final OnDayClickListener listener;

    public HistoryAdapter() {
        this(null);
    }

    public HistoryAdapter(OnDayClickListener listener) {
        this.listener = listener;
    }

    public void submitData(List<DailySummary> summaries) {
        items.clear();
        items.addAll(summaries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HistoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history_day, parent, false);
        return new HistoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull HistoryViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class HistoryViewHolder extends RecyclerView.ViewHolder {
        private final TextView dateText;
        private final TextView netText;
        private final TextView metaText;

        HistoryViewHolder(@NonNull View itemView) {
            super(itemView);
            dateText = itemView.findViewById(R.id.historyDateText);
            netText = itemView.findViewById(R.id.historyNetText);
            metaText = itemView.findViewById(R.id.historyMetaText);
        }

        void bind(DailySummary summary, OnDayClickListener listener) {
            dateText.setText(CurrencyFormatter.formatDisplayDate(summary.getDateKey()));

            double net = summary.getNetProfit();
            netText.setText(CurrencyFormatter.formatPeso(net));
            int colorRes = net < 0 ? R.color.expense_red : R.color.profit_green;
            netText.setTextColor(ContextCompat.getColor(itemView.getContext(), colorRes));

            String tripsLabel = summary.getRideCount() == 1 ? "1 trip" : summary.getRideCount() + " trips";
            metaText.setText(
                    tripsLabel
                            + " • Gross " + CurrencyFormatter.formatPeso(summary.getTotalGross())
                            + " • Comm -" + CurrencyFormatter.formatPeso(summary.getTotalCommission())
                            + " • Tips +" + CurrencyFormatter.formatPeso(summary.getTotalTips())
                            + " • Exp -" + CurrencyFormatter.formatPeso(summary.getTotalExpenses())
                            + " • Tap to view rides"
            );
            itemView.setOnClickListener(listener == null ? null : v -> listener.onDayClick(summary));
        }
    }
}
