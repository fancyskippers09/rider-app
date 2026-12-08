package com.fancyskippers.riderapp.ui;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.fancyskippers.riderapp.R;
import com.fancyskippers.riderapp.model.ChatMessage;
import com.fancyskippers.riderapp.model.HotspotZone;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays user and Riders Bot conversation bubbles.
 */
public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    public interface OnZoneActionListener {
        void onViewZoneOnMap(HotspotZone zone);
    }

    private final List<ChatMessage> messages = new ArrayList<>();
    private final OnZoneActionListener listener;

    public ChatAdapter(OnZoneActionListener listener) {
        this.listener = listener;
    }

    public void addMessage(ChatMessage msg) {
        messages.add(msg);
        notifyItemInserted(messages.size() - 1);
    }

    public void setMessages(List<ChatMessage> initial) {
        messages.clear();
        messages.addAll(initial);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        holder.bind(messages.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout rowRoot;
        private final MaterialCardView bubbleCard;
        private final TextView messageText;
        private final MaterialButton btnViewZone;

        ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            rowRoot = itemView.findViewById(R.id.chatRowRoot);
            bubbleCard = itemView.findViewById(R.id.chatBubbleCard);
            messageText = itemView.findViewById(R.id.chatMessageText);
            btnViewZone = itemView.findViewById(R.id.btnChatViewZone);
        }

        void bind(ChatMessage msg, OnZoneActionListener listener) {
            rowRoot.setGravity(msg.fromUser ? Gravity.END : Gravity.START);
            bubbleCard.setCardBackgroundColor(ContextCompat.getColor(
                    itemView.getContext(),
                    msg.fromUser ? R.color.angkas_blue : R.color.navy_surface
            ));
            messageText.setText(msg.text);

            if (!msg.fromUser && msg.actionZone != null) {
                btnViewZone.setVisibility(View.VISIBLE);
                btnViewZone.setOnClickListener(v -> listener.onViewZoneOnMap(msg.actionZone));
            } else {
                btnViewZone.setVisibility(View.GONE);
            }
        }
    }
}
