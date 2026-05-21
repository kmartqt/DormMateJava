package ph.edu.cnsc.dormmatejava;

public class Roommate {
    public String uid;
    public String displayName;
    public String email;
    public String houseCode; // Added to match Firestore document

    public Roommate() {}

    public Roommate(String uid, String displayName, String email, String houseCode) {
        this.uid = uid;
        this.displayName = displayName;
        this.email = email;
        this.houseCode = houseCode;
    }
}