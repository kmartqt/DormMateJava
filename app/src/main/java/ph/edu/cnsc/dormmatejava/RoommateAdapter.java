package ph.edu.cnsc.dormmatejava;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class RoommateAdapter extends RecyclerView.Adapter<RoommateAdapter.RoommateViewHolder> {

    private List<Roommate> roommateList;
    private String adminUid;
    private OnRoommateClickListener listener;

    public interface OnRoommateClickListener {
        void onRoommateClick(Roommate roommate);
    }

    public RoommateAdapter(List<Roommate> roommateList) {
        this.roommateList = roommateList;
    }

    public void setOnRoommateClickListener(OnRoommateClickListener listener) {
        this.listener = listener;
    }

    public void setAdminUid(String adminUid) {
        this.adminUid = adminUid;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RoommateViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_roommate, parent, false);
        return new RoommateViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RoommateViewHolder holder, int position) {
        Roommate roommate = roommateList.get(position);
        
        String displayName = roommate.displayName != null ? roommate.displayName.split(" ")[0] : "User";
        if (roommate.uid != null && roommate.uid.equals(adminUid)) {
            displayName += " (Admin)";
        }
        holder.tvName.setText(displayName);
        
        holder.tvInitial.setText(roommate.displayName != null && !roommate.displayName.isEmpty() ? 
                String.valueOf(roommate.displayName.charAt(0)).toUpperCase() : "?");

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRoommateClick(roommate);
            }
        });
    }

    @Override
    public int getItemCount() {
        return roommateList.size();
    }

    static class RoommateViewHolder extends RecyclerView.ViewHolder {
        TextView tvInitial, tvName;

        public RoommateViewHolder(@NonNull View itemView) {
            super(itemView);
            tvInitial = itemView.findViewById(R.id.tv_initial);
            tvName = itemView.findViewById(R.id.tv_roommate_name);
        }
    }
}