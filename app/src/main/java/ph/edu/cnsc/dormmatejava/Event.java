package ph.edu.cnsc.dormmatejava;

import com.google.firebase.firestore.DocumentId;

public class Event {
    @DocumentId
    public String id;
    public String title;
    public String date; // "yyyy-MM-dd"
    public String houseCode;
    public String addedBy;

    public Event() {}

    public Event(String title, String date, String houseCode, String addedBy) {
        this.title = title;
        this.date = date;
        this.houseCode = houseCode;
        this.addedBy = addedBy;
    }
}
