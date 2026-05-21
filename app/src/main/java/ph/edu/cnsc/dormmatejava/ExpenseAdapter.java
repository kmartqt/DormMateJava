package ph.edu.cnsc.dormmatejava;

import android.graphics.Color;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;

import java.util.List;
import java.util.Locale;

public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {

    private List<Expense> expenseList;
    private int memberCount;
    private final String currentUserId;
    private final String currentUserName;
    private final Runnable onActionSuccess;
    private String adminUid;

    public void setAdminUid(String adminUid) {
        this.adminUid = adminUid;
        notifyDataSetChanged();
    }

    public ExpenseAdapter(List<Expense> expenseList, int memberCount, String currentUserName, Runnable onActionSuccess) {
        this.expenseList = expenseList;
        this.memberCount = memberCount;
        this.currentUserId = FirebaseAuth.getInstance().getUid();
        this.currentUserName = currentUserName;
        this.onActionSuccess = onActionSuccess;
    }

    public void updateData(List<Expense> newList, int newMemberCount) {
        this.expenseList = newList;
        this.memberCount = newMemberCount;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        Expense expense = expenseList.get(position);
        holder.bind(expense, memberCount, currentUserId, currentUserName, adminUid, onActionSuccess);
    }

    @Override
    public int getItemCount() {
        return expenseList.size();
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvAddedBy, tvAmount, tvStatusBadge, tvPaidCount;
        LinearProgressIndicator progressPaid;
        MaterialButton btnPayShare;
        View recurringBadge;

        public ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_expense_title);
            tvAddedBy = itemView.findViewById(R.id.tv_added_by);
            tvAmount = itemView.findViewById(R.id.tv_expense_amount);
            tvStatusBadge = itemView.findViewById(R.id.tv_status_badge);
            tvPaidCount = itemView.findViewById(R.id.tv_paid_count);
            progressPaid = itemView.findViewById(R.id.progress_paid);
            btnPayShare = itemView.findViewById(R.id.btn_pay_share);
            recurringBadge = itemView.findViewById(R.id.tv_recurring_badge);
        }

        public void bind(Expense expense, int memberCount, String currentUserId, String currentUserName, String adminUid, Runnable onActionSuccess) {
            tvTitle.setText(expense.title);
            tvAddedBy.setText(String.format("Added by %s", expense.addedBy));
            tvAmount.setText(String.format(Locale.US, "₱%.2f", expense.amount));

            int paidCount = expense.paidByMembers != null ? expense.paidByMembers.size() : 0;
            boolean hasPaid = expense.paidByMembers != null && expense.paidByMembers.contains(currentUserId);
            boolean isPending = expense.pendingApprovalMembers != null && expense.pendingApprovalMembers.contains(currentUserId);
            boolean isCreator = currentUserId != null && currentUserId.equals(expense.addedByUid);
            boolean isAdmin = currentUserId != null && currentUserId.equals(adminUid);
            int mCount = Math.max(1, memberCount);
            
            recurringBadge.setVisibility(expense.isRecurring ? View.VISIBLE : View.GONE);

            // Progress Logic
            tvPaidCount.setText(String.format(Locale.US, "%d/%d paid", paidCount, mCount));
            progressPaid.setProgress((int) ((paidCount / (float) mCount) * 100));

            // Individual Share Calculation
            double individualShare = 0;
            if ("EXACT".equals(expense.splitType) && expense.exactSplits != null) {
                Double exactAmount = expense.exactSplits.get(currentUserId);
                if (exactAmount != null) {
                    individualShare = exactAmount;
                }
            } else {
                individualShare = expense.amount / mCount;
            }
            
            boolean owesNothing = "EXACT".equals(expense.splitType) && individualShare <= 0;

            // Status & Action Logic
            if (expense.isPaid) {
                // Fully Paid Styling
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                tvAmount.setPaintFlags(tvAmount.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                tvTitle.setTextColor(Color.GRAY);
                tvAmount.setTextColor(Color.GRAY);
                
                tvStatusBadge.setVisibility(View.VISIBLE);
                tvStatusBadge.setText("Fully Settled");
                tvStatusBadge.setTextColor(Color.parseColor("#2E7D32"));
                
                btnPayShare.setVisibility(View.GONE);
                progressPaid.setVisibility(View.GONE);
                tvPaidCount.setVisibility(View.GONE);
            } else {
                // Not fully paid
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                tvAmount.setPaintFlags(tvAmount.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                tvTitle.setTextColor(Color.parseColor("#424242"));
                tvAmount.setTextColor(Color.parseColor("#8B4513")); // WarmBrown

                progressPaid.setVisibility(View.VISIBLE);
                tvPaidCount.setVisibility(View.VISIBLE);

                if (hasPaid) {
                    tvStatusBadge.setVisibility(View.VISIBLE);
                    tvStatusBadge.setText("You Paid");
                    tvStatusBadge.setTextColor(Color.parseColor("#2E7D32"));
                    btnPayShare.setVisibility(View.GONE);
                } else if ((isCreator || isAdmin) && expense.pendingApprovalMembers != null && !expense.pendingApprovalMembers.isEmpty()) {
                    tvStatusBadge.setVisibility(View.GONE);
                    btnPayShare.setVisibility(View.VISIBLE);
                    btnPayShare.setText(isAdmin && !isCreator ? "Approve Pending (Admin)" : "Approve Pending");
                    btnPayShare.setOnClickListener(v -> {
                        String memberToApprove = expense.pendingApprovalMembers.get(0);
                        FirestoreManager.getInstance().approveSettlement(expense.id, memberToApprove, mCount, expense.houseCode, currentUserName, onActionSuccess);
                    });
                } else if (isPending) {
                    tvStatusBadge.setVisibility(View.VISIBLE);
                    tvStatusBadge.setText("Pending Approval");
                    tvStatusBadge.setTextColor(Color.parseColor("#F57F17"));
                    btnPayShare.setVisibility(View.GONE);
                } else if (owesNothing) {
                    tvStatusBadge.setVisibility(View.VISIBLE);
                    tvStatusBadge.setText("No Share");
                    tvStatusBadge.setTextColor(Color.parseColor("#9E9E9E"));
                    btnPayShare.setVisibility(View.GONE);
                } else {
                    tvStatusBadge.setVisibility(View.GONE);
                    btnPayShare.setVisibility(View.VISIBLE);
                    btnPayShare.setText(String.format(Locale.US, "Pay My Share (₱%.2f)", individualShare));
                    btnPayShare.setOnClickListener(v -> {
                        FirestoreManager.getInstance().requestSettlement(expense.id, expense.houseCode, currentUserName, onActionSuccess);
                    });
                }
            }

            itemView.setOnLongClickListener(v -> {
                if (isCreator || isAdmin) {
                    new androidx.appcompat.app.AlertDialog.Builder(itemView.getContext())
                            .setTitle("Delete Expense")
                            .setMessage("Are you sure you want to delete this expense: " + expense.title + "?")
                            .setPositiveButton("Delete", (dialog, which) -> {
                                FirestoreManager.getInstance().deleteExpense(expense.id, expense.houseCode, currentUserName);
                                if (onActionSuccess != null) onActionSuccess.run();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                }
                return false;
            });
        }
    }
}
