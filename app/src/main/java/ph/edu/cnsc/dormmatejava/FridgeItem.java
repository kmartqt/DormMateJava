package ph.edu.cnsc.dormmatejava;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.ServerTimestamp;

public class FridgeItem {
    @DocumentId
    public String id;
    public String name;
    public int quantity;
    public String unit;
    public String expiryDate; // Format: YYYY-MM-DD
    public String imageData; // Base64 string
    public String houseCode;
    public String addedBy;
    @ServerTimestamp
    public Timestamp timestamp;

    // Empty constructor for Firestore
    public FridgeItem() {}

    public FridgeItem(String name, int quantity, String unit, String expiryDate, String imageData, String houseCode, String addedBy) {
        this.name = name;
        this.quantity = quantity;
        this.unit = unit;
        this.expiryDate = expiryDate;
        this.imageData = imageData;
        this.houseCode = houseCode;
        this.addedBy = addedBy;
    }
}
