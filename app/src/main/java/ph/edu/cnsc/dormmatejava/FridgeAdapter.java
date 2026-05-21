package ph.edu.cnsc.dormmatejava;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FridgeAdapter extends RecyclerView.Adapter<FridgeAdapter.FridgeViewHolder> {

    private List<FridgeItem> items;
    private final String currentUserName;
    private final OnItemInteractionListener listener;
    private static final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    public interface OnItemInteractionListener {
        void onQuantityChanged(FridgeItem item, int newQty);
        void onBuyNew(FridgeItem item);
        void onDelete(FridgeItem item);
    }

    public FridgeAdapter(List<FridgeItem> items, String currentUserName, OnItemInteractionListener listener) {
        this.items = items;
        this.currentUserName = currentUserName;
        this.listener = listener;
    }

    public void updateData(List<FridgeItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    // Task 3: Static helper method to decode Base64
    public static Bitmap decodeBase64(String base64Str) {
        if (base64Str == null || base64Str.isEmpty()) return null;
        try {
            byte[] decodedBytes = Base64.decode(base64Str, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
        } catch (Exception e) {
            return null;
        }
    }

    @NonNull
    @Override
    public FridgeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_fridge, parent, false);
        return new FridgeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FridgeViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class FridgeViewHolder extends RecyclerView.ViewHolder {
        ImageView ivImage;
        TextView tvName, tvAddedBy, tvStatusBadge, tvQuantity, tvExpiryDate;
        ImageButton btnPlus, btnMinus, btnDelete;
        MaterialButton btnBuyNew;
        View layoutQuantity;

        public FridgeViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_item_image);
            tvName = itemView.findViewById(R.id.tv_item_name);
            tvAddedBy = itemView.findViewById(R.id.tv_added_by);
            tvStatusBadge = itemView.findViewById(R.id.tv_status_badge);
            tvQuantity = itemView.findViewById(R.id.tv_quantity);
            tvExpiryDate = itemView.findViewById(R.id.tv_expiry_date);
            btnPlus = itemView.findViewById(R.id.btn_plus);
            btnMinus = itemView.findViewById(R.id.btn_minus);
            btnDelete = itemView.findViewById(R.id.btn_delete);
            btnBuyNew = itemView.findViewById(R.id.btn_buy_new);
            layoutQuantity = itemView.findViewById(R.id.layout_quantity);
        }

        public void bind(FridgeItem item) {
            tvName.setText(item.name);
            tvAddedBy.setText("Added by " + (item.addedBy != null ? item.addedBy : "Unknown"));
            tvQuantity.setText(item.quantity + " " + (item.unit != null ? item.unit : ""));
            tvExpiryDate.setText("Expires: " + item.expiryDate);

            // Task 3: Image Decode
            Bitmap bitmap = decodeBase64(item.imageData);
            if (bitmap != null) {
                ivImage.setImageBitmap(bitmap);
            } else {
                ivImage.setImageResource(R.drawable.ic_receipt_long);
            }

            // UI logic for buttons
            if (item.quantity == 0) {
                btnBuyNew.setVisibility(View.VISIBLE);
                layoutQuantity.setVisibility(View.GONE);
            } else {
                btnBuyNew.setVisibility(View.GONE);
                layoutQuantity.setVisibility(View.VISIBLE);
            }

            updateStatusBadges(item);

            btnPlus.setOnClickListener(v -> listener.onQuantityChanged(item, item.quantity + 1));
            btnMinus.setOnClickListener(v -> {
                if (item.quantity > 0) {
                    listener.onQuantityChanged(item, item.quantity - 1);
                }
            });
            btnBuyNew.setOnClickListener(v -> listener.onBuyNew(item));
            btnDelete.setOnClickListener(v -> listener.onDelete(item));
        }

        private void updateStatusBadges(FridgeItem item) {
            tvStatusBadge.setVisibility(View.GONE);

            // Task 3: Expiry & Stock Engine
            boolean isSpoiled = false;
            if (item.expiryDate != null && !item.expiryDate.isEmpty()) {
                try {
                    Date expiry = sdf.parse(item.expiryDate);
                    Date today = Calendar.getInstance().getTime();

                    if (expiry != null) {
                        if (today.after(expiry)) {
                            tvStatusBadge.setVisibility(View.VISIBLE);
                            tvStatusBadge.setText("SPOILED");
                            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_red);
                            isSpoiled = true;
                        } else {
                            long diff = expiry.getTime() - today.getTime();
                            long days = diff / (1000 * 60 * 60 * 24);
                            if (days <= 2 && item.quantity > 0) {
                                tvStatusBadge.setVisibility(View.VISIBLE);
                                tvStatusBadge.setText("EXPIRING SOON");
                                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_yellow);
                            }
                        }
                    }
                } catch (ParseException e) {
                    e.printStackTrace();
                }
            }

            // Stock Logic (if not already showing spoiled)
            if (!isSpoiled) {
                if (item.quantity == 0) {
                    tvStatusBadge.setVisibility(View.VISIBLE);
                    tvStatusBadge.setText("OUT OF STOCK");
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_red);
                } else if (item.quantity == 1) {
                    tvStatusBadge.setVisibility(View.VISIBLE);
                    tvStatusBadge.setText("LOW STOCK");
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_yellow);
                }
            }
        }
    }
}
