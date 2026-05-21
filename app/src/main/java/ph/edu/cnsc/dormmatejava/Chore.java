package ph.edu.cnsc.dormmatejava;

import com.google.firebase.firestore.DocumentId;

public class Chore {
    @DocumentId
    public String id;
    public String title;
    public String assignedTo;
    public String houseCode;
    public boolean isCompleted;
    public String addedByUid;
    public String addedByName;
    public boolean isConfirmed;
    public boolean isArchived;

    public Chore() {}

    public Chore(String title, String assignedTo, String houseCode, boolean isCompleted) {
        this.title = title;
        this.assignedTo = assignedTo;
        this.houseCode = houseCode;
        this.isCompleted = isCompleted;
    }
}
