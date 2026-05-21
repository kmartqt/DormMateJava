package ph.edu.cnsc.dormmatejava;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ChoreAdapter extends RecyclerView.Adapter<ChoreAdapter.ChoreViewHolder> {

    private List<Chore> items;
    private final OnChoreInteractionListener listener;
    private String currentUid;
    private String currentUserName;

    public interface OnChoreInteractionListener {
        void onChoreCompleted(Chore chore, boolean isCompleted);
        void onChoreConfirmed(Chore chore);
        void onChoreArchived(Chore chore);
    }

    public ChoreAdapter(List<Chore> items, String currentUid, String currentUserName, OnChoreInteractionListener listener) {
        this.items = items;
        this.currentUid = currentUid;
        this.currentUserName = currentUserName;
        this.listener = listener;
    }

    public void updateData(List<Chore> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    public void setCurrentUser(String uid, String name) {
        this.currentUid = uid;
        this.currentUserName = name;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChoreViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chore, parent, false);
        return new ChoreViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChoreViewHolder holder, int position) {
        Chore item = items.get(position);
        holder.bind(item, currentUid, currentUserName, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ChoreViewHolder extends RecyclerView.ViewHolder {
        CheckBox cbCompleted;
        TextView tvTitle, tvAssignee, tvStatus;
        ImageButton btnConfirm, btnArchive;

        public ChoreViewHolder(@NonNull View itemView) {
            super(itemView);
            cbCompleted = itemView.findViewById(R.id.cb_chore_completed);
            tvTitle = itemView.findViewById(R.id.tv_chore_title);
            tvAssignee = itemView.findViewById(R.id.tv_chore_assignee);
            tvStatus = itemView.findViewById(R.id.tv_chore_status);
            btnConfirm = itemView.findViewById(R.id.btn_chore_confirm);
            btnArchive = itemView.findViewById(R.id.btn_chore_archive);
        }

        public void bind(Chore chore, String currentUid, String currentUserName, OnChoreInteractionListener listener) {
            tvTitle.setText(chore.title);
            tvAssignee.setText("Assigned to: " + chore.assignedTo);

            // Handle status description text and color
            String statusText;
            int statusColor;
            if (chore.isArchived) {
                statusText = "Status: Archived";
                statusColor = 0xFF9E9E9E; // Gray
            } else if (chore.isConfirmed) {
                statusText = "Status: Confirmed & Verified";
                statusColor = 0xFF2E7D32; // Green
            } else if (chore.isCompleted) {
                statusText = "Status: Done (Awaiting Confirmation)";
                statusColor = 0xFFF57C00; // Orange
            } else {
                statusText = "Status: Pending";
                statusColor = 0xFF757575; // Slate Gray
            }
            tvStatus.setText(statusText);
            tvStatus.setTextColor(statusColor);

            // Reset checkboxes
            cbCompleted.setOnCheckedChangeListener(null);
            cbCompleted.setChecked(chore.isCompleted);

            // Strike through title and dim details if completed or confirmed
            if (chore.isCompleted || chore.isConfirmed) {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                tvTitle.setTextColor(0xFF9E9E9E);
                tvAssignee.setTextColor(0xFF9E9E9E);
            } else {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                tvTitle.setTextColor(0xFF424242);
                tvAssignee.setTextColor(0xFF8D6E63);
            }

            // --- Enforce Business Rules ---

            // Rule 1: Chore completion checkbox can only be checked by the user it's assigned to
            boolean isAssignee = chore.assignedTo != null && chore.assignedTo.equalsIgnoreCase(currentUserName);
            if (chore.isConfirmed) {
                // Once confirmed, it cannot be unchecked
                cbCompleted.setEnabled(false);
            } else {
                cbCompleted.setEnabled(isAssignee);
            }

            cbCompleted.setOnCheckedChangeListener((buttonView, isChecked) -> {
                listener.onChoreCompleted(chore, isChecked);
            });

            // Rule 2: Confirmation button only visible to the creator of the chore when completed and not yet confirmed
            // (If addedByUid is null or empty, treat it as legacy and allow current user to confirm/manage)
            boolean isCreator = chore.addedByUid == null || chore.addedByUid.isEmpty() || chore.addedByUid.equals(currentUid);
            if (isCreator && chore.isCompleted && !chore.isConfirmed) {
                btnConfirm.setVisibility(View.VISIBLE);
            } else {
                btnConfirm.setVisibility(View.GONE);
            }

            btnConfirm.setOnClickListener(v -> {
                listener.onChoreConfirmed(chore);
            });

            // Rule 3: Archive button only visible to the creator of the chore once the chore has been confirmed
            if (isCreator && chore.isConfirmed && !chore.isArchived) {
                btnArchive.setVisibility(View.VISIBLE);
            } else {
                btnArchive.setVisibility(View.GONE);
            }

            btnArchive.setOnClickListener(v -> {
                listener.onChoreArchived(chore);
            });
        }
    }
}
