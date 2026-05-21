package ph.edu.cnsc.dormmatejava;

import android.graphics.Bitmap;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FirestoreManager {
    private static FirestoreManager instance;
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public interface DataCallback<T> {
        void onDataRetrieved(T data);
        void onError(Exception e);
    }

    public interface SimpleCallback {
        void onDone();
    }

    private FirestoreManager() {
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
    }

    public static synchronized FirestoreManager getInstance() {
        if (instance == null) {
            instance = new FirestoreManager();
        }
        return instance;
    }

    // --- REAL-TIME LISTENERS ---

    public ListenerRegistration listenToExpenses(String houseCode, DataCallback<List<Expense>> callback) {
        return db.collection("expenses")
                .whereEqualTo("houseCode", houseCode)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("FirestoreManager", "Snapshot Error: ", error);
                        callback.onError(error);
                        return;
                    }
                    if (value != null) {
                        Log.d("DORMMATE_DEBUG", "Snapshot received. Count: " + value.size());
                        try {
                            List<Expense> expenses = value.toObjects(Expense.class);
                            callback.onDataRetrieved(expenses);
                        } catch (Exception e) {
                            Log.e("FirestoreManager", "Mapping error", e);
                            callback.onError(e);
                        }
                    }
                });
    }

    public ListenerRegistration listenForFridgeItems(String houseCode, DataCallback<List<FridgeItem>> callback) {
        return db.collection("fridge")
                .whereEqualTo("houseCode", houseCode)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onError(error);
                        return;
                    }
                    if (value != null) {
                        callback.onDataRetrieved(value.toObjects(FridgeItem.class));
                    }
                });
    }

    public ListenerRegistration listenForRoommates(String houseCode, DataCallback<List<Roommate>> callback) {
        return db.collection("users")
                .whereEqualTo("houseCode", houseCode)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        callback.onError(error);
                        return;
                    }
                    if (value != null) {
                        callback.onDataRetrieved(value.toObjects(Roommate.class));
                    }
                });
    }

    // --- AMBAGAN ENGINE ---

    public void addExpense(String name, double amount, String category, String houseCode, String userName, String splitType, Map<String, Double> exactSplits, Runnable onSuccess) {
        String userId = auth.getUid();
        if (userId == null) return;

        Map<String, Object> expenseData = new HashMap<>();
        expenseData.put("title", name);
        expenseData.put("amount", amount);
        expenseData.put("houseCode", houseCode);
        expenseData.put("addedBy", userName);
        expenseData.put("addedByUid", userId);
        expenseData.put("timestamp", FieldValue.serverTimestamp());
        expenseData.put("isPaid", false);
        expenseData.put("splitType", splitType != null ? splitType : "EQUAL");
        expenseData.put("exactSplits", exactSplits != null ? exactSplits : new HashMap<>());
        expenseData.put("paidByMembers", new ArrayList<String>());
        expenseData.put("category", category != null && !category.isEmpty() ? category : "Others");
        expenseData.put("isRecurring", false);
        expenseData.put("dayOfMonth", 1);
        expenseData.put("lastGeneratedMonth", "");

        db.collection("expenses")
                .add(expenseData)
                .addOnSuccessListener(documentReference -> {
                    logActivity(houseCode, userName + " added expense: " + name);
                    if (onSuccess != null) onSuccess.run();
                })
                .addOnFailureListener(e -> Log.e("FirestoreManager", "Error adding expense", e));
    }

    public void deleteExpense(String expenseId, String houseCode, String userName) {
        if (expenseId == null) return;
        db.collection("expenses").document(expenseId).delete()
                .addOnSuccessListener(aVoid -> logActivity(houseCode, userName + " deleted an expense"));
    }

    public void requestSettlement(String expenseId, String houseCode, String userName, Runnable onSuccess) {
        if (expenseId == null) return;
        String userId = auth.getUid();
        DocumentReference expenseRef = db.collection("expenses").document(expenseId);

        db.runTransaction(transaction -> {
            Expense expense = transaction.get(expenseRef).toObject(Expense.class);
            if (expense != null) {
                if (expense.pendingApprovalMembers == null) {
                    expense.pendingApprovalMembers = new ArrayList<>();
                }
                if (!expense.pendingApprovalMembers.contains(userId) && 
                    (expense.paidByMembers == null || !expense.paidByMembers.contains(userId))) {
                    transaction.update(expenseRef, "pendingApprovalMembers", FieldValue.arrayUnion(userId));
                }
            }
            return null;
        }).addOnSuccessListener(aVoid -> {
            logActivity(houseCode, userName + " requested to settle an expense.");
            if (onSuccess != null) onSuccess.run();
        });
    }

    public void approveSettlement(String expenseId, String memberUidToApprove, int memberCount, String houseCode, String userName, Runnable onSuccess) {
        if (expenseId == null) return;
        DocumentReference expenseRef = db.collection("expenses").document(expenseId);

        db.runTransaction(transaction -> {
            Expense expense = transaction.get(expenseRef).toObject(Expense.class);
            if (expense != null) {
                transaction.update(expenseRef, "pendingApprovalMembers", FieldValue.arrayRemove(memberUidToApprove));
                transaction.update(expenseRef, "paidByMembers", FieldValue.arrayUnion(memberUidToApprove));
                
                int newPaidCount = (expense.paidByMembers != null ? expense.paidByMembers.size() : 0) + 1;
                if (newPaidCount >= memberCount) {
                    transaction.update(expenseRef, "isPaid", true);
                }
            }
            return null;
        }).addOnSuccessListener(aVoid -> {
            logActivity(houseCode, userName + " approved a payment.");
            if (onSuccess != null) onSuccess.run();
        });
    }

    // --- SMART FRIDGE ENGINE ---

    public void addFridgeItem(String name, int qty, String unit, String expiry, String base64, String houseCode, String userName, SimpleCallback callback) {
        Map<String, Object> fridgeData = new HashMap<>();
        fridgeData.put("name", name);
        fridgeData.put("quantity", qty);
        fridgeData.put("unit", unit);
        fridgeData.put("expiryDate", expiry);
        fridgeData.put("imageData", base64);
        fridgeData.put("houseCode", houseCode);
        fridgeData.put("addedBy", userName);

        db.collection("fridge").add(fridgeData).addOnSuccessListener(doc -> {
            logActivity(houseCode, userName + " added " + name + " to the fridge.");
            if (callback != null) callback.onDone();
        });
    }

    public void deleteFridgeItem(String itemId, String houseCode, String userName) {
        if (itemId == null) return;
        db.collection("fridge").document(itemId).delete().addOnSuccessListener(aVoid -> {
             logActivity(houseCode, userName + " removed an item from the fridge.");
        });
    }

    public void updateFridgeItemQuantity(String itemId, String itemName, int newQty, String houseCode, String userName, SimpleCallback callback) {
        if (itemId == null) return;

        if (newQty <= 0) {
            db.collection("fridge").document(itemId).delete().addOnSuccessListener(aVoid -> {
                Map<String, Object> shoppingData = new HashMap<>();
                shoppingData.put("name", itemName);
                shoppingData.put("houseCode", houseCode);
                shoppingData.put("addedBy", "System (Auto)");
                shoppingData.put("isChecked", false);

                db.collection("shopping_list").add(shoppingData).addOnSuccessListener(doc -> {
                    logActivity(houseCode, userName + " used up " + itemName + " (Added to shopping list)");
                    if (callback != null) callback.onDone();
                });
            });
        } else {
            db.collection("fridge").document(itemId).update("quantity", newQty).addOnSuccessListener(aVoid -> {
                if (callback != null) callback.onDone();
            });
        }
    }

    // --- OCR ENGINE ---

    public void extractPriceFromImage(Bitmap bitmap, DataCallback<Double> callback) {
        InputImage image = InputImage.fromBitmap(bitmap, 0);
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        recognizer.process(image)
                .addOnSuccessListener(visionText -> {
                    String fullText = visionText.getText();
                    String[] keywords = {"total", "php", "p", "amount", "due", "pay", "net"};
                    Pattern pricePattern = Pattern.compile("(\\d{1,3}(?:,\\d{3})*(?:\\.\\d{2})?)");
                    
                    double maxPrice = 0.0;
                    boolean found = false;

                    for (Text.TextBlock block : visionText.getTextBlocks()) {
                        for (Text.Line line : block.getLines()) {
                            String lineText = line.getText().toLowerCase();
                            for (String keyword : keywords) {
                                if (lineText.contains(keyword)) {
                                    Matcher matcher = pricePattern.matcher(lineText);
                                    while (matcher.find()) {
                                        try {
                                            double price = Double.parseDouble(matcher.group(1).replace(",", ""));
                                            if (price > maxPrice) {
                                                maxPrice = price;
                                                found = true;
                                            }
                                        } catch (Exception ignored) {}
                                    }
                                }
                            }
                        }
                    }

                    if (!found) {
                        Matcher matcher = pricePattern.matcher(fullText);
                        while (matcher.find()) {
                            try {
                                double price = Double.parseDouble(matcher.group(1).replace(",", ""));
                                if (price > maxPrice) {
                                    maxPrice = price;
                                    found = true;
                                }
                            } catch (Exception ignored) {}
                        }
                    }

                    callback.onDataRetrieved(found ? maxPrice : null);
                })
                .addOnFailureListener(callback::onError);
    }

    public void logActivity(String houseCode, String message) {
        if (houseCode == null || houseCode.isEmpty()) return;
        Map<String, Object> activity = new HashMap<>();
        activity.put("houseCode", houseCode);
        activity.put("message", message);
        activity.put("timestamp", FieldValue.serverTimestamp());
        db.collection("activities").add(activity);
    }
}
