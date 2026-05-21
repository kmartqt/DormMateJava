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

public class GroceryAdapter extends RecyclerView.Adapter<GroceryAdapter.GroceryViewHolder> {

    private List<ShoppingItem> items;
    private final OnGroceryInteractionListener listener;
    private String currentUid;
    private String currentUserName;

    public interface OnGroceryInteractionListener {
        void onCheckChanged(ShoppingItem item, boolean isChecked);
        void onConfirmClicked(ShoppingItem item);
        void onArchiveClicked(ShoppingItem item);
        void onDeleteClicked(ShoppingItem item);
    }

    public GroceryAdapter(List<ShoppingItem> items, String currentUid, String currentUserName, OnGroceryInteractionListener listener) {
        this.items = items;
        this.currentUid = currentUid;
        this.currentUserName = currentUserName;
        this.listener = listener;
    }

    public void updateData(List<ShoppingItem> newItems) {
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
    public GroceryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_grocery, parent, false);
        return new GroceryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull GroceryViewHolder holder, int position) {
        ShoppingItem item = items.get(position);
        holder.bind(item, currentUid, currentUserName, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class GroceryViewHolder extends RecyclerView.ViewHolder {
        CheckBox cbItem;
        TextView tvName, tvAddedBy, tvAssignee, tvStatus;
        ImageButton btnConfirm, btnArchive, btnDelete;

        public GroceryViewHolder(@NonNull View itemView) {
            super(itemView);
            cbItem = itemView.findViewById(R.id.cb_grocery_item);
            tvName = itemView.findViewById(R.id.tv_grocery_name);
            tvAddedBy = itemView.findViewById(R.id.tv_grocery_added_by);
            tvAssignee = itemView.findViewById(R.id.tv_grocery_assignee);
            tvStatus = itemView.findViewById(R.id.tv_grocery_status);
            btnConfirm = itemView.findViewById(R.id.btn_grocery_confirm);
            btnArchive = itemView.findViewById(R.id.btn_grocery_archive);
            btnDelete = itemView.findViewById(R.id.btn_delete_grocery);
        }

        public void bind(ShoppingItem item, String currentUid, String currentUserName, OnGroceryInteractionListener listener) {
            tvName.setText(item.name);
            tvAddedBy.setText("Added by: " + item.addedBy);
            
            if (item.assignedTo != null && !item.assignedTo.isEmpty()) {
                tvAssignee.setText("Assigned to: " + item.assignedTo);
                tvAssignee.setVisibility(View.VISIBLE);
            } else {
                tvAssignee.setText("Assigned to: Anyone");
                tvAssignee.setVisibility(View.VISIBLE);
            }

            // Handle grocery item status
            String statusText;
            int statusColor;
            if (item.isArchived) {
                statusText = "Status: Archived";
                statusColor = 0xFF9E9E9E; // Gray
            } else if (item.isConfirmed) {
                statusText = "Status: Confirmed Bought";
                statusColor = 0xFF2E7D32; // Green
            } else if (item.isChecked) {
                statusText = "Status: Bought (Awaiting Confirmation)";
                statusColor = 0xFFF57C00; // Orange
            } else {
                statusText = "Status: Needed";
                statusColor = 0xFF757575; // Slate Gray
            }
            tvStatus.setText(statusText);
            tvStatus.setTextColor(statusColor);

            // Reset listener
            cbItem.setOnCheckedChangeListener(null);
            cbItem.setChecked(item.isChecked);

            // Strike through if checked (bought) or confirmed
            if (item.isChecked || item.isConfirmed) {
                tvName.setPaintFlags(tvName.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                tvName.setTextColor(0xFF9E9E9E);
                tvAddedBy.setTextColor(0xFF9E9E9E);
                tvAssignee.setTextColor(0xFF9E9E9E);
            } else {
                tvName.setPaintFlags(tvName.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                tvName.setTextColor(0xFF424242);
                tvAddedBy.setTextColor(0xFF757575);
                tvAssignee.setTextColor(0xFF8D6E63);
            }

            // --- Enforce Business Rules ---

            // Rule 1: Completion checkbox can only be toggled by the assignee
            // (If assigned to "Anyone" or empty, any roommate can check it off!)
            boolean isAssignee = item.assignedTo == null || item.assignedTo.isEmpty() || item.assignedTo.equalsIgnoreCase("Anyone") || item.assignedTo.equalsIgnoreCase(currentUserName);
            
            if (item.isConfirmed) {
                cbItem.setEnabled(false);
            } else {
                cbItem.setEnabled(isAssignee);
            }

            cbItem.setOnCheckedChangeListener((buttonView, isChecked) -> {
                listener.onCheckChanged(item, isChecked);
            });

            // Rule 2: Creator can confirm and archive items
            boolean isCreator = item.addedByUid == null || item.addedByUid.isEmpty() || item.addedByUid.equals(currentUid);

            // Confirm Button: visible to creator when checked off and not yet confirmed
            if (isCreator && item.isChecked && !item.isConfirmed) {
                btnConfirm.setVisibility(View.VISIBLE);
            } else {
                btnConfirm.setVisibility(View.GONE);
            }

            btnConfirm.setOnClickListener(v -> listener.onConfirmClicked(item));

            // Archive Button: visible to creator once confirmed
            if (isCreator && item.isConfirmed && !item.isArchived) {
                btnArchive.setVisibility(View.VISIBLE);
            } else {
                btnArchive.setVisibility(View.GONE);
            }

            btnArchive.setOnClickListener(v -> listener.onArchiveClicked(item));

            // Delete Button: only visible to creator (or always visible as fallback if empty addedByUid)
            if (isCreator) {
                btnDelete.setVisibility(View.VISIBLE);
            } else {
                btnDelete.setVisibility(View.GONE);
            }

            btnDelete.setOnClickListener(v -> listener.onDeleteClicked(item));
        }
    }
}
