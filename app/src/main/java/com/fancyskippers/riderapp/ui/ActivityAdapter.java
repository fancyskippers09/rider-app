package com.fancyskippers.riderapp.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.fancyskippers.riderapp.R;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.RideEntry;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Displays today's rides and expenses in reverse chronological order with edit and delete actions.
 */
public class ActivityAdapter extends RecyclerView.Adapter<ActivityAdapter.EntryViewHolder> {

    public interface EntryActionListener {
        void onEditRide(RideEntry entry);
        void onDeleteRide(RideEntry entry);
        void onViewScreenshot(RideEntry entry);
        void onEditExpense(ExpenseEntry entry);
        void onDeleteExpense(ExpenseEntry entry);
    }

    public static class ActivityItem {
        public final RideEntry ride;
        public final ExpenseEntry expense;
        public final long timestampMs;

        public ActivityItem(RideEntry ride) {
            this.ride = ride;
            this.expense = null;
            this.timestampMs = ride.getTimestampMs();
        }

        public ActivityItem(ExpenseEntry expense) {
            this.ride = null;
            this.expense = expense;
            this.timestampMs = expense.getTimestampMs();
        }
    }

    private final List<ActivityItem> items = new ArrayList<>();
    private final EntryActionListener listener;

    public ActivityAdapter(EntryActionListener listener) {
        this.listener = listener;
    }

    public void submitData(List<RideEntry> rides, List<ExpenseEntry> expenses) {
        items.clear();
        for (RideEntry r : rides) {
            items.add(new ActivityItem(r));
        }
        for (ExpenseEntry e : expenses) {
            items.add(new ActivityItem(e));
        }
        Collections.sort(items, (a, b) -> Long.compare(b.timestampMs, a.timestampMs));
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public EntryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_activity_entry, parent, false);
        return new EntryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull EntryViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class EntryViewHolder extends RecyclerView.ViewHolder {
        private final TextView badgeText;
        private final TextView timeText;
        private final TextView detailText;
        private final TextView noteText;
        private final TextView amountText;
        private final MaterialButton btnReceipt;
        private final MaterialButton btnDelete;

        EntryViewHolder(@NonNull View itemView) {
            super(itemView);
            badgeText = itemView.findViewById(R.id.badgeText);
            timeText = itemView.findViewById(R.id.timeText);
            detailText = itemView.findViewById(R.id.detailText);
            noteText = itemView.findViewById(R.id.noteText);
            amountText = itemView.findViewById(R.id.amountText);
            btnReceipt = itemView.findViewById(R.id.btnReceipt);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }

        void bind(ActivityItem item, EntryActionListener listener) {
            if (item.ride != null) {
                bindRide(item.ride, listener);
            } else if (item.expense != null) {
                bindExpense(item.expense, listener);
            }
        }

        private void bindRide(RideEntry ride, EntryActionListener listener) {
            String methodLabel = RideEntry.PAYMENT_CASHLESS.equals(ride.getPaymentMethod())
                    ? "CASHLESS"
                    : "CASH";
            String badgeLabel = ride.hasScreenshot()
                    ? "RIDE • " + methodLabel + " • OCR"
                    : "RIDE • " + methodLabel;
            badgeText.setText(badgeLabel);
            badgeText.setBackgroundColor(
                    ContextCompat.getColor(itemView.getContext(), R.color.angkas_blue_soft));
            badgeText.setTextColor(
                    ContextCompat.getColor(itemView.getContext(), R.color.angkas_blue_dark));

            timeText.setText(CurrencyFormatter.formatTime(ride.getTimestampMs()) + " • Tap to edit");

            StringBuilder details = new StringBuilder();
            details.append("Gross ").append(CurrencyFormatter.formatPeso(ride.getGrossFare()))
                    .append(" • Comm (")
                    .append(String.format(Locale.US, "%.1f%%", ride.getCommissionRate()))
                    .append(") -")
                    .append(CurrencyFormatter.formatPeso(ride.getCommissionAmount()));
            if (ride.getTip() > 0) {
                details.append(" • Tip +").append(CurrencyFormatter.formatPeso(ride.getTip()));
            }
            detailText.setText(details.toString());

            bindNote(ride.getNote());

            amountText.setText("+" + CurrencyFormatter.formatPeso(ride.getNetEarnings()));
            amountText.setTextColor(
                    ContextCompat.getColor(itemView.getContext(), R.color.profit_green));

            if (ride.hasScreenshot()) {
                btnReceipt.setVisibility(View.VISIBLE);
                btnReceipt.setOnClickListener(v -> listener.onViewScreenshot(ride));
            } else {
                btnReceipt.setVisibility(View.GONE);
                btnReceipt.setOnClickListener(null);
            }
            itemView.setOnClickListener(v -> listener.onEditRide(ride));
            btnDelete.setOnClickListener(v -> listener.onDeleteRide(ride));
        }

        private void bindExpense(ExpenseEntry expense, EntryActionListener listener) {
            badgeText.setText("EXPENSE • " + expense.getCategory().toUpperCase(Locale.US));
            badgeText.setBackgroundColor(
                    ContextCompat.getColor(itemView.getContext(), R.color.expense_red_soft));
            badgeText.setTextColor(
                    ContextCompat.getColor(itemView.getContext(), R.color.expense_red));

            timeText.setText(CurrencyFormatter.formatTime(expense.getTimestampMs()) + " • Tap to edit");
            detailText.setText(expense.getCategory() + " deduction");
            bindNote(expense.getNote());

            amountText.setText("-" + CurrencyFormatter.formatPeso(expense.getAmount()));
            amountText.setTextColor(
                    ContextCompat.getColor(itemView.getContext(), R.color.expense_red));

            btnReceipt.setVisibility(View.GONE);
            btnReceipt.setOnClickListener(null);
            itemView.setOnClickListener(v -> listener.onEditExpense(expense));
            btnDelete.setOnClickListener(v -> listener.onDeleteExpense(expense));
        }

        private void bindNote(String note) {
            if (note == null || note.isEmpty()) {
                noteText.setVisibility(View.GONE);
            } else {
                noteText.setVisibility(View.VISIBLE);
                noteText.setText(note);
            }
        }
    }
}
