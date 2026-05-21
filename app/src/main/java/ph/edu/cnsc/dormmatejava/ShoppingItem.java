package ph.edu.cnsc.dormmatejava;

import com.google.firebase.firestore.DocumentId;

public class ShoppingItem {
    @DocumentId
    public String id;
    public String name;
    public String addedBy;
    public String houseCode;
    public boolean isChecked;
    
    public String assignedTo;
    public String addedByUid;
    public boolean isConfirmed;
    public boolean isArchived;

    public ShoppingItem() {}

    public ShoppingItem(String name, String addedBy, String houseCode, boolean isChecked) {
        this.name = name;
        this.addedBy = addedBy;
        this.houseCode = houseCode;
        this.isChecked = isChecked;
    }
}