package ph.edu.cnsc.dormmatejava;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Expense {
    @DocumentId
    public String id;

    public String title;
    public double amount;
    public String category;
    public String addedBy;
    public String addedByUid;
    public String splitType = "EQUAL";
    public Map<String, Double> exactSplits = new HashMap<>();
    
    public String houseCode; // Standardized key
    public Timestamp timestamp;
    public boolean isPaid;
    public boolean isRecurring;
    public int dayOfMonth;
    public String lastGeneratedMonth;
    public List<String> paidByMembers;
    public List<String> pendingApprovalMembers;

    public Expense() {
        this.paidByMembers = new ArrayList<>();
        this.pendingApprovalMembers = new ArrayList<>();
    }

    public Expense(String id, String title, double amount, String category, String addedBy, String addedByUid, 
                   String houseCode, Timestamp timestamp, boolean isPaid, boolean isRecurring, int dayOfMonth, 
                   String lastGeneratedMonth, List<String> paidByMembers, List<String> pendingApprovalMembers) {
        this.id = id;
        this.title = title;
        this.amount = amount;
        this.category = category;
        this.addedBy = addedBy;
        this.addedByUid = addedByUid;
        this.houseCode = houseCode;
        this.timestamp = timestamp;
        this.isPaid = isPaid;
        this.isRecurring = isRecurring;
        this.dayOfMonth = dayOfMonth;
        this.lastGeneratedMonth = lastGeneratedMonth;
        this.paidByMembers = paidByMembers != null ? paidByMembers : new ArrayList<>();
        this.pendingApprovalMembers = pendingApprovalMembers != null ? pendingApprovalMembers : new ArrayList<>();
    }
}