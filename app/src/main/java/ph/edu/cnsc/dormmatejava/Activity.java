package ph.edu.cnsc.dormmatejava;

import com.google.firebase.Timestamp;

public class Activity {
    public String id;
    public String message;
    public Timestamp timestamp;

    public Activity() {}

    public Activity(String id, String message, Timestamp timestamp) {
        this.id = id;
        this.message = message;
        this.timestamp = timestamp;
    }
}