package ph.edu.cnsc.dormmatejava;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.CalendarView;
import java.text.SimpleDateFormat;
import java.util.Date;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.Bitmap;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.textfield.TextInputLayout;
import java.io.IOException;
import android.os.Build;
import android.graphics.ImageDecoder;

public class DashboardActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private String houseCode;
    private String userName;
    private String houseAdminUid;

    private TextView tvGreeting, tvSummary, tvInviteCode, tvTotalBalance, tvUserShare;
    private RecyclerView rvRoommates, rvExpenses;
    private android.widget.LinearLayout llDebtsContainer;
    private ExpenseAdapter expenseAdapter;
    private RoommateAdapter roommateAdapter;
    private List<Expense> expenseList = new ArrayList<>();
    private List<Roommate> roommateList = new ArrayList<>();
    
    private ListenerRegistration expensesListener, roommatesListener;
    private TextInputEditText currentDialogAmountEdit;

    private android.widget.GridView calendarGridView;
    private TextView tvMonthTitle;
    private ImageButton btnPrevMonth, btnNextMonth;
    private java.util.Calendar currentMonthCalendar;
    private java.util.Calendar selectedCalendar;
    private java.util.Set<String> eventDates = new java.util.HashSet<>();
    private ListenerRegistration allEventsListener;

    private RecyclerView rvCalendarEvents;
    private EventAdapter eventAdapter;
    private List<Event> eventList = new ArrayList<>();
    private String selectedDateStr;
    private ListenerRegistration eventsListener;

    private TextView tvHouseNotice, tvNoticeAuthor;
    private ImageButton btnEditNotice;
    private ListenerRegistration houseListener;

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) {
                        processReceiptImage(imageUri);
                    }
                }
            }
    );

    private void processReceiptImage(Uri uri) {
        try {
            Bitmap bitmap;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri));
            } else {
                bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            }
            Toast.makeText(this, "Scanning receipt...", Toast.LENGTH_SHORT).show();
            FirestoreManager.getInstance().extractPriceFromImage(bitmap, new FirestoreManager.DataCallback<Double>() {
                @Override
                public void onDataRetrieved(Double data) {
                    if (data != null && currentDialogAmountEdit != null) {
                        currentDialogAmountEdit.setText(String.format(Locale.US, "%.2f", data));
                        Toast.makeText(DashboardActivity.this, "Amount extracted!", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(DashboardActivity.this, "No price found on receipt.", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onError(Exception e) {
                    Toast.makeText(DashboardActivity.this, "Failed to scan receipt", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        mAuth = FirebaseAuth.getInstance();

        initViews();
        setupNavigation();
        setupRecyclerViews();
        fetchUserData();
    }

    private void initViews() {
        tvGreeting = findViewById(R.id.tv_greeting);
        tvSummary = findViewById(R.id.tv_summary);
        tvInviteCode = findViewById(R.id.tv_invite_code);
        tvTotalBalance = findViewById(R.id.tv_total_balance);
        tvUserShare = findViewById(R.id.tv_user_share);
        rvRoommates = findViewById(R.id.rv_roommates);
        rvExpenses = findViewById(R.id.rv_expenses);
        llDebtsContainer = findViewById(R.id.ll_debts_container);

        ImageButton btnCopy = findViewById(R.id.btn_copy_code);
        btnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("House Code", tvInviteCode.getText());
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Code copied!", Toast.LENGTH_SHORT).show();
        });

        tvHouseNotice = findViewById(R.id.tv_house_notice);
        tvNoticeAuthor = findViewById(R.id.tv_notice_author);
        btnEditNotice = findViewById(R.id.btn_edit_notice);
        btnEditNotice.setOnClickListener(v -> showEditNoticeDialog());

        FloatingActionButton fab = findViewById(R.id.fabAddExpense);
        fab.setOnClickListener(v -> showAddExpenseDialog());

        setupCustomCalendar();
        rvCalendarEvents = findViewById(R.id.rv_calendar_events);
        MaterialButton btnAddEvent = findViewById(R.id.btn_add_event);

        btnAddEvent.setOnClickListener(v -> showAddEventDialog());
    }

    private void setupNavigation() {
        NavigationHelper.setupBottomNavigation(this, R.id.nav_dashboard);
    }

    private void setupRecyclerViews() {
        roommateAdapter = new RoommateAdapter(roommateList);
        roommateAdapter.setOnRoommateClickListener(roommate -> {
            String myUid = mAuth.getUid();
            if (myUid != null && houseAdminUid != null && myUid.equals(houseAdminUid)) {
                if (roommate.uid != null && !roommate.uid.equals(myUid)) {
                    new AlertDialog.Builder(this)
                            .setTitle("Remove Roommate")
                            .setMessage("Are you sure you want to remove " + roommate.displayName + " from the house?")
                            .setPositiveButton("Remove", (dialog, which) -> removeRoommateFromHouse(roommate))
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            }
        });
        rvRoommates.setAdapter(roommateAdapter);

        expenseAdapter = new ExpenseAdapter(expenseList, 1, userName != null ? userName : "Roommate", this::loadExpensesManual);
        rvExpenses.setAdapter(expenseAdapter);

        eventAdapter = new EventAdapter(eventList);
        rvCalendarEvents.setAdapter(eventAdapter);
    }

    private void removeRoommateFromHouse(Roommate roommate) {
        if (roommate == null || roommate.uid == null || houseCode == null) return;
        
        FirebaseFirestore.getInstance().collection("users").document(roommate.uid)
                .update("houseCode", "")
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, roommate.displayName + " removed from house.", Toast.LENGTH_SHORT).show();
                    FirestoreManager.getInstance().logActivity(houseCode, userName + " removed " + roommate.displayName + " from the house.");
                    loadExpensesManual();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to remove roommate: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void fetchUserData() {
        String uid = mAuth.getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance()
            .collection("users").document(uid).get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    userName = documentSnapshot.getString("displayName");
                    houseCode = documentSnapshot.getString("houseCode");
                    tvGreeting.setText(String.format("Good Morning, %s!", userName != null ? userName : "Roommate"));
                    tvInviteCode.setText(houseCode);

                    if (houseCode != null && !houseCode.isEmpty()) {
                        // Manual Sync Fallback: Load manually on start
                        loadExpensesManual();
                        loadEventsForSelectedDate();
                        startRealtimeListeners();
                        
                        // Fetch adminUid for the RoommateAdapter and ExpenseAdapter
                        FirebaseFirestore.getInstance().collection("houses").document(houseCode).get()
                            .addOnSuccessListener(houseDoc -> {
                                if (houseDoc.exists()) {
                                    String adminUid = houseDoc.getString("adminUid");
                                    if (adminUid != null) {
                                        houseAdminUid = adminUid;
                                        roommateAdapter.setAdminUid(adminUid);
                                        expenseAdapter.setAdminUid(adminUid);
                                    }
                                }
                            });
                    }
                }
            });
    }

    // Manual Trigger: Does not care about the index or the listener
    public void loadExpensesManual() {
        if (houseCode == null || houseCode.isEmpty()) return;

        Log.d("DORMMATE_DEBUG", "Manual Fetch Triggered");

        FirebaseFirestore.getInstance().collection("users")
                .whereEqualTo("houseCode", houseCode)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    roommateList.clear();
                    roommateList.addAll(queryDocumentSnapshots.toObjects(Roommate.class));
                    roommateAdapter.notifyDataSetChanged();

                    FirebaseFirestore.getInstance().collection("expenses")
                            .whereEqualTo("houseCode", houseCode)
                            .get() // Using .get() to bypass potential index/listener delays
                            .addOnSuccessListener(expenseSnapshots -> {
                                List<Expense> data = expenseSnapshots.toObjects(Expense.class);
                                
                                expenseList.clear();
                                expenseList.addAll(data);

                                double totalUnpaid = 0;
                                double myShare = 0;
                                int mCount = Math.max(1, roommateList.size());
                                String uid = mAuth.getUid();
                                if (uid == null) uid = "";
                                int pendingCount = 0;

                                for (Expense e : data) {
                                    if (!e.isPaid) {
                                        totalUnpaid += e.amount;
                                        if (e.paidByMembers == null || !e.paidByMembers.contains(uid)) {
                                            if ("EXACT".equals(e.splitType) && e.exactSplits != null) {
                                                Double amt = e.exactSplits.get(uid);
                                                if (amt != null) {
                                                    myShare += amt;
                                                    pendingCount++;
                                                }
                                            } else {
                                                myShare += (e.amount / mCount);
                                                pendingCount++;
                                            }
                                        }
                                    }
                                }

                                // Update UI manually
                                tvTotalBalance.setText(String.format(Locale.US, "₱%.2f", totalUnpaid));
                                tvUserShare.setText(String.format(Locale.US, "₱%.2f", myShare));
                                tvSummary.setText(String.format(Locale.US, "You have %d pending payments.", pendingCount));

                                expenseAdapter.updateData(expenseList, roommateList.size());
                                updateDebtSummary();
                                Log.d("DORMMATE_DEBUG", "Manual Fetch Complete. Count: " + expenseList.size());
                            });
                });
    }

    private void startRealtimeListeners() {
        if (expensesListener != null) expensesListener.remove();
        if (roommatesListener != null) roommatesListener.remove();

        expensesListener = FirestoreManager.getInstance().listenToExpenses(houseCode, new FirestoreManager.DataCallback<List<Expense>>() {
            @Override
            public void onDataRetrieved(List<Expense> data) {
                runOnUiThread(() -> {
                    expenseList.clear();
                    expenseList.addAll(data);
                    
                    double totalUnpaid = 0;
                    double myShare = 0;
                    int mCount = Math.max(1, roommateList.size());
                    String uid = mAuth.getUid();
                    if (uid == null) uid = "";
                    int pendingCount = 0;

                    for (Expense e : data) {
                        if (!e.isPaid) {
                            totalUnpaid += e.amount;
                            if (e.paidByMembers == null || !e.paidByMembers.contains(uid)) {
                                if ("EXACT".equals(e.splitType) && e.exactSplits != null) {
                                    Double amt = e.exactSplits.get(uid);
                                    if (amt != null) {
                                        myShare += amt;
                                        pendingCount++;
                                    }
                                } else {
                                    myShare += (e.amount / mCount);
                                    pendingCount++;
                                }
                            }
                        }
                    }

                    tvTotalBalance.setText(String.format(Locale.US, "₱%.2f", totalUnpaid));
                    tvUserShare.setText(String.format(Locale.US, "₱%.2f", myShare));
                    tvSummary.setText(String.format(Locale.US, "You have %d pending payments.", pendingCount));

                    expenseAdapter.updateData(expenseList, roommateList.size());
                    updateDebtSummary();
                });
            }

            @Override
            public void onError(Exception e) {
                Log.e("Dashboard", "Error loading expenses", e);
            }
        });

        roommatesListener = FirestoreManager.getInstance().listenForRoommates(houseCode, new FirestoreManager.DataCallback<List<Roommate>>() {
            @Override
            public void onDataRetrieved(List<Roommate> data) {
                runOnUiThread(() -> {
                    roommateList.clear();
                    roommateList.addAll(data);
                    roommateAdapter.notifyDataSetChanged();
                    loadExpensesManual(); // Sync totals if roommates change
                });
            }

            @Override
            public void onError(Exception e) {
                Log.e("Dashboard", "Error loading roommates", e);
            }
        });

        startAllEventsListener();

        if (houseListener != null) houseListener.remove();
        houseListener = FirebaseFirestore.getInstance().collection("houses").document(houseCode)
                .addSnapshotListener((documentSnapshot, error) -> {
                    if (error != null) {
                        Log.e("Dashboard", "Error listening to house updates", error);
                        return;
                    }
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        String adminUid = documentSnapshot.getString("adminUid");
                        if (adminUid != null) {
                            houseAdminUid = adminUid;
                            roommateAdapter.setAdminUid(adminUid);
                            expenseAdapter.setAdminUid(adminUid);
                        }
                        
                        String noticeText = documentSnapshot.getString("noticeText");
                        String noticeAuthor = documentSnapshot.getString("noticeAuthor");
                        
                        if (noticeText != null && !noticeText.isEmpty()) {
                            tvHouseNotice.setText(noticeText);
                        } else {
                            tvHouseNotice.setText("Welcome to DormMate! Tap the pencil icon to leave a notice, message, or chore reminder for your roommates.");
                        }
                        
                        if (noticeAuthor != null && !noticeAuthor.isEmpty()) {
                            tvNoticeAuthor.setText("— " + noticeAuthor);
                        } else {
                            tvNoticeAuthor.setText("— System");
                        }
                    }
                });
    }

    private void loadEventsForSelectedDate() {
        if (houseCode == null || houseCode.isEmpty() || selectedDateStr == null) return;
        if (eventsListener != null) eventsListener.remove();

        eventsListener = FirebaseFirestore.getInstance().collection("events")
                .whereEqualTo("houseCode", houseCode)
                .whereEqualTo("date", selectedDateStr)
                .addSnapshotListener((value, error) -> {
                    if (error != null) return;
                    if (value != null) {
                        eventList.clear();
                        eventList.addAll(value.toObjects(Event.class));
                        eventAdapter.notifyDataSetChanged();
                    }
                });
    }

    private void setupCustomCalendar() {
        calendarGridView = findViewById(R.id.calendarGridView);
        tvMonthTitle = findViewById(R.id.tv_month_title);
        btnPrevMonth = findViewById(R.id.btn_prev_month);
        btnNextMonth = findViewById(R.id.btn_next_month);

        currentMonthCalendar = java.util.Calendar.getInstance();
        selectedCalendar = java.util.Calendar.getInstance();

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        selectedDateStr = sdf.format(selectedCalendar.getTime());

        btnPrevMonth.setOnClickListener(v -> {
            currentMonthCalendar.add(java.util.Calendar.MONTH, -1);
            updateCalendarGrid();
        });

        btnNextMonth.setOnClickListener(v -> {
            currentMonthCalendar.add(java.util.Calendar.MONTH, 1);
            updateCalendarGrid();
        });

        calendarGridView.setOnItemClickListener((parent, view, position, id) -> {
            Date clickedDate = (Date) parent.getItemAtPosition(position);
            selectedCalendar.setTime(clickedDate);
            SimpleDateFormat keySdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            selectedDateStr = keySdf.format(clickedDate);
            
            java.util.Calendar clickedCal = java.util.Calendar.getInstance();
            clickedCal.setTime(clickedDate);
            if (clickedCal.get(java.util.Calendar.MONTH) != currentMonthCalendar.get(java.util.Calendar.MONTH)) {
                currentMonthCalendar.setTime(clickedDate);
            }
            
            updateCalendarGrid();
            loadEventsForSelectedDate();
        });

        updateCalendarGrid();
    }

    private void updateCalendarGrid() {
        SimpleDateFormat monthSdf = new SimpleDateFormat("MMMM yyyy", Locale.US);
        tvMonthTitle.setText(monthSdf.format(currentMonthCalendar.getTime()));

        List<Date> dayList = new ArrayList<>();
        java.util.Calendar calendar = (java.util.Calendar) currentMonthCalendar.clone();
        calendar.set(java.util.Calendar.DAY_OF_MONTH, 1);
        int monthBeginningCell = calendar.get(java.util.Calendar.DAY_OF_WEEK) - 1;
        calendar.add(java.util.Calendar.DAY_OF_MONTH, -monthBeginningCell);

        while (dayList.size() < 42) {
            dayList.add(calendar.getTime());
            calendar.add(java.util.Calendar.DAY_OF_MONTH, 1);
        }

        CalendarAdapter adapter = new CalendarAdapter(dayList);
        calendarGridView.setAdapter(adapter);
    }

    private void startAllEventsListener() {
        if (houseCode == null || houseCode.isEmpty()) return;
        if (allEventsListener != null) allEventsListener.remove();

        allEventsListener = FirebaseFirestore.getInstance().collection("events")
                .whereEqualTo("houseCode", houseCode)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e("Dashboard", "Error listening to events", error);
                        return;
                    }
                    if (value != null) {
                        eventDates.clear();
                        for (com.google.firebase.firestore.QueryDocumentSnapshot doc : value) {
                            String eventDate = doc.getString("date");
                            if (eventDate != null) {
                                eventDates.add(eventDate);
                            }
                        }
                        runOnUiThread(this::updateCalendarGrid);
                    }
                });
    }

    private void showEditNoticeDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit House Notice");

        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        int paddingPx = (int) (16 * getResources().getDisplayMetrics().density);
        container.setPadding(paddingPx, paddingPx, paddingPx, paddingPx);

        TextInputLayout textInputLayout = new TextInputLayout(this);
        textInputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        textInputLayout.setBoxStrokeColor(android.graphics.Color.parseColor("#8B4513"));
        textInputLayout.setHint("Announcement or Note");

        TextInputEditText inputEdit = new TextInputEditText(this);
        inputEdit.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        inputEdit.setSingleLine(false);
        inputEdit.setLines(4);
        inputEdit.setGravity(android.view.Gravity.TOP);
        
        String currentNotice = tvHouseNotice.getText().toString();
        if (!currentNotice.startsWith("Welcome to DormMate!")) {
            inputEdit.setText(currentNotice);
        }

        textInputLayout.addView(inputEdit);
        container.addView(textInputLayout);
        builder.setView(container);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newNotice = inputEdit.getText().toString().trim();
            if (!newNotice.isEmpty()) {
                java.util.Map<String, Object> updates = new java.util.HashMap<>();
                updates.put("noticeText", newNotice);
                updates.put("noticeAuthor", userName != null ? userName : "Roommate");
                
                FirebaseFirestore.getInstance().collection("houses").document(houseCode)
                        .update(updates)
                        .addOnSuccessListener(aVoid -> {
                            Toast.makeText(DashboardActivity.this, "Notice updated!", Toast.LENGTH_SHORT).show();
                            FirestoreManager.getInstance().logActivity(houseCode, userName + " updated the Notice Board.");
                        })
                        .addOnFailureListener(e -> {
                            Toast.makeText(DashboardActivity.this, "Failed to update notice: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showAddEventDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Event on " + selectedDateStr);
        View view = getLayoutInflater().inflate(R.layout.dialog_add_event, null);
        builder.setView(view);

        TextInputEditText inputTitle = view.findViewById(R.id.et_event_title);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String title = inputTitle.getText().toString().trim();
            if (!title.isEmpty()) {
                Event event = new Event(title, selectedDateStr, houseCode, userName);
                FirebaseFirestore.getInstance().collection("events").add(event);
                FirestoreManager.getInstance().logActivity(houseCode, userName + " added an event: " + title);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showAddExpenseDialog() {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.layout_add_expense, null);
        bottomSheetDialog.setContentView(view);

        TextInputEditText nameEdit = view.findViewById(R.id.etExpenseName);
        TextInputEditText amountEdit = view.findViewById(R.id.etExpenseAmount);
        TextInputLayout tilAmount = view.findViewById(R.id.tilExpenseAmount);
        android.widget.AutoCompleteTextView categoryDropdown = view.findViewById(R.id.et_category);
        MaterialButton saveBtn = view.findViewById(R.id.btnSaveExpense);

        String[] categories = new String[]{"Rent", "Groceries", "Utilities", "Internet", "Cleaning", "Others"};
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, categories);
        categoryDropdown.setAdapter(adapter);

        android.widget.RadioGroup rgSplit = view.findViewById(R.id.rg_split_mode);
        android.widget.LinearLayout llExact = view.findViewById(R.id.ll_exact_amounts_container);
        
        List<TextInputEditText> exactInputs = new ArrayList<>();
        List<String> exactUids = new ArrayList<>();

        rgSplit.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rb_split_exact) {
                llExact.setVisibility(View.VISIBLE);
                llExact.removeAllViews();
                exactInputs.clear();
                exactUids.clear();
                
                for (Roommate r : roommateList) {
                    if (r.uid == null) continue;
                    
                    TextInputLayout til = new TextInputLayout(this);
                    til.setHint(r.displayName + "'s share (₱)");
                    til.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
                    til.setPadding(0, 0, 0, 16);
                    
                    TextInputEditText et = new TextInputEditText(this);
                    et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
                    til.addView(et);
                    
                    llExact.addView(til);
                    exactInputs.add(et);
                    exactUids.add(r.uid);
                }
            } else {
                llExact.setVisibility(View.GONE);
            }
        });

        currentDialogAmountEdit = amountEdit;

        tilAmount.setEndIconOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pickImageLauncher.launch(intent);
        });

        saveBtn.setOnClickListener(v -> {
            String name = nameEdit.getText().toString().trim();
            String amountStr = amountEdit.getText().toString().trim();
            String category = categoryDropdown.getText().toString().trim();
            boolean isEqual = rgSplit.getCheckedRadioButtonId() == R.id.rb_split_equal;

            if (!name.isEmpty() && !amountStr.isEmpty()) {
                try {
                    double amount = Double.parseDouble(amountStr);
                    
                    java.util.Map<String, Double> exactSplits = new java.util.HashMap<>();
                    if (!isEqual) {
                        for (int i=0; i<exactInputs.size(); i++) {
                            String s = exactInputs.get(i).getText().toString();
                            double val = s.isEmpty() ? 0 : Double.parseDouble(s);
                            exactSplits.put(exactUids.get(i), val);
                        }
                    }

                    FirestoreManager.getInstance().addExpense(name, amount, category, houseCode, userName, isEqual ? "EQUAL" : "EXACT", exactSplits, () -> {
                        Toast.makeText(this, "Expense Added!", Toast.LENGTH_SHORT).show();
                        loadExpensesManual(); // Manual trigger on success
                        bottomSheetDialog.dismiss();
                    });
                } catch (NumberFormatException e) {
                    Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show();
                }
            }
        });

        bottomSheetDialog.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (expensesListener != null) expensesListener.remove();
        if (roommatesListener != null) roommatesListener.remove();
        if (eventsListener != null) eventsListener.remove();
        if (houseListener != null) houseListener.remove();
        if (allEventsListener != null) allEventsListener.remove();
    }

    private class CalendarAdapter extends android.widget.BaseAdapter {
        private final List<Date> days;
        private final java.util.Calendar cellCal = java.util.Calendar.getInstance();
        private final SimpleDateFormat dateKeySdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        public CalendarAdapter(List<Date> days) {
            this.days = days;
        }

        @Override
        public int getCount() {
            return days.size();
        }

        @Override
        public Object getItem(int position) {
            return days.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(R.layout.item_calendar_day, parent, false);
            }

            TextView tvDay = convertView.findViewById(R.id.tv_day_number);
            View viewDot = convertView.findViewById(R.id.view_event_dot);

            Date date = days.get(position);
            cellCal.setTime(date);

            int day = cellCal.get(java.util.Calendar.DAY_OF_MONTH);
            tvDay.setText(String.valueOf(day));

            int cellMonth = cellCal.get(java.util.Calendar.MONTH);
            int currentMonth = currentMonthCalendar.get(java.util.Calendar.MONTH);
            
            String dateKey = dateKeySdf.format(date);
            String selectedKey = dateKeySdf.format(selectedCalendar.getTime());
            String todayKey = dateKeySdf.format(new Date());

            if (cellMonth != currentMonth) {
                tvDay.setTextColor(android.graphics.Color.parseColor("#808080"));
                tvDay.setAlpha(0.5f);
            } else {
                tvDay.setTextColor(android.graphics.Color.parseColor("#8B4513"));
                tvDay.setAlpha(1.0f);
            }

            if (dateKey.equals(selectedKey)) {
                tvDay.setBackgroundResource(R.drawable.bg_calendar_selected);
                tvDay.setTextColor(android.graphics.Color.WHITE);
            } else if (dateKey.equals(todayKey)) {
                tvDay.setBackgroundResource(R.drawable.bg_calendar_today);
            } else {
                tvDay.setBackground(null);
            }

            if (eventDates.contains(dateKey)) {
                viewDot.setVisibility(View.VISIBLE);
            } else {
                viewDot.setVisibility(View.INVISIBLE);
            }

            return convertView;
        }
    }

    public static class DebtTransaction {
        public String debtorUid;
        public String debtorName;
        public String creditorUid;
        public String creditorName;
        public double amount;

        public DebtTransaction(String debtorUid, String debtorName, String creditorUid, String creditorName, double amount) {
            this.debtorUid = debtorUid;
            this.debtorName = debtorName;
            this.creditorUid = creditorUid;
            this.creditorName = creditorName;
            this.amount = amount;
        }
    }

    private List<DebtTransaction> calculateSimplifiedDebts(List<Roommate> roommates, List<Expense> expenses) {
        List<DebtTransaction> transactions = new ArrayList<>();
        if (roommates == null || roommates.isEmpty()) return transactions;

        // Map uid to net balance
        Map<String, Double> balances = new HashMap<>();
        Map<String, String> uidToName = new HashMap<>();

        for (Roommate r : roommates) {
            if (r.uid != null) {
                balances.put(r.uid, 0.0);
                uidToName.put(r.uid, r.displayName != null ? r.displayName : "Roommate");
            }
        }

        if (expenses == null) return transactions;

        int numRoommates = roommates.size();

        for (Expense e : expenses) {
            if (e.isPaid) continue;
            String creator = e.addedByUid;
            if (creator == null || !balances.containsKey(creator)) continue;

            for (Roommate r : roommates) {
                if (r.uid == null || r.uid.equals(creator)) continue;

                boolean hasPaid = e.paidByMembers != null && e.paidByMembers.contains(r.uid);
                if (!hasPaid) {
                    double share = 0;
                    if ("EXACT".equals(e.splitType) && e.exactSplits != null) {
                        Double amt = e.exactSplits.get(r.uid);
                        if (amt != null) {
                            share = amt;
                        }
                    } else {
                        share = e.amount / numRoommates;
                    }

                    if (share > 0) {
                        balances.put(r.uid, balances.get(r.uid) - share);
                        balances.put(creator, balances.get(creator) + share);
                    }
                }
            }
        }

        // Simplify debts algorithm
        List<String> debtors = new ArrayList<>();
        List<String> creditors = new ArrayList<>();

        for (Map.Entry<String, Double> entry : balances.entrySet()) {
            double bal = entry.getValue();
            if (bal < -0.01) {
                debtors.add(entry.getKey());
            } else if (bal > 0.01) {
                creditors.add(entry.getKey());
            }
        }

        // Greedy matching
        while (!debtors.isEmpty() && !creditors.isEmpty()) {
            // Find most negative debtor and most positive creditor
            String worstDebtor = debtors.get(0);
            double minBal = balances.get(worstDebtor);
            for (String d : debtors) {
                if (balances.get(d) < minBal) {
                    worstDebtor = d;
                    minBal = balances.get(d);
                }
            }

            String bestCreditor = creditors.get(0);
            double maxBal = balances.get(bestCreditor);
            for (String c : creditors) {
                if (balances.get(c) > maxBal) {
                    bestCreditor = c;
                    maxBal = balances.get(c);
                }
            }

            double amountToSettle = Math.min(-balances.get(worstDebtor), balances.get(bestCreditor));
            if (amountToSettle > 0.01) {
                transactions.add(new DebtTransaction(
                    worstDebtor, uidToName.get(worstDebtor),
                    bestCreditor, uidToName.get(bestCreditor),
                    amountToSettle
                ));
            }

            balances.put(worstDebtor, balances.get(worstDebtor) + amountToSettle);
            balances.put(bestCreditor, balances.get(bestCreditor) - amountToSettle);

            if (Math.abs(balances.get(worstDebtor)) < 0.01) {
                debtors.remove(worstDebtor);
            }
            if (Math.abs(balances.get(bestCreditor)) < 0.01) {
                creditors.remove(bestCreditor);
            }
        }

        return transactions;
    }

    private void updateDebtSummary() {
        if (llDebtsContainer == null) return;
        llDebtsContainer.removeAllViews();

        String myUid = mAuth.getUid();
        if (myUid == null) return;

        List<DebtTransaction> txList = calculateSimplifiedDebts(roommateList, expenseList);

        if (txList.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("All settled up! No active debts in the house.");
            tvEmpty.setTextColor(android.graphics.Color.parseColor("#808080"));
            tvEmpty.setGravity(android.view.Gravity.CENTER);
            tvEmpty.setPadding(0, 16, 0, 16);
            tvEmpty.setTypeface(null, android.graphics.Typeface.ITALIC);
            tvEmpty.setTextSize(14);
            llDebtsContainer.addView(tvEmpty);
            return;
        }

        for (DebtTransaction tx : txList) {
            android.widget.LinearLayout rowLayout = new android.widget.LinearLayout(this);
            rowLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            rowLayout.setGravity(android.view.Gravity.CENTER_VERTICAL);
            rowLayout.setPadding(0, 8, 0, 8);

            android.widget.LinearLayout.LayoutParams rowParams = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rowLayout.setLayoutParams(rowParams);

            TextView tvDebt = new TextView(this);
            android.widget.LinearLayout.LayoutParams textParams = new android.widget.LinearLayout.LayoutParams(
                0,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                1.0f
            );
            tvDebt.setLayoutParams(textParams);
            tvDebt.setTextSize(14);
            tvDebt.setTextColor(android.graphics.Color.parseColor("#8B4513")); // WarmBrown

            if (tx.debtorUid.equals(myUid)) {
                tvDebt.setText(String.format(Locale.US, "You owe %s ₱%.2f", tx.creditorName, tx.amount));
            } else if (tx.creditorUid.equals(myUid)) {
                tvDebt.setText(String.format(Locale.US, "%s owes you ₱%.2f", tx.debtorName, tx.amount));
            } else {
                tvDebt.setText(String.format(Locale.US, "%s owes %s ₱%.2f", tx.debtorName, tx.creditorName, tx.amount));
            }
            rowLayout.addView(tvDebt);

            if (tx.debtorUid.equals(myUid)) {
                com.google.android.material.button.MaterialButton btnSettle = new com.google.android.material.button.MaterialButton(
                    this,
                    null,
                    com.google.android.material.R.attr.materialButtonStyle
                );
                android.widget.LinearLayout.LayoutParams btnParams = new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    (int) (36 * getResources().getDisplayMetrics().density)
                );
                btnParams.setMargins((int) (8 * getResources().getDisplayMetrics().density), 0, 0, 0);
                btnSettle.setLayoutParams(btnParams);
                btnSettle.setText("Settle");
                btnSettle.setTextSize(12);
                btnSettle.setPadding(
                    (int) (12 * getResources().getDisplayMetrics().density),
                    0,
                    (int) (12 * getResources().getDisplayMetrics().density),
                    0
                );
                btnSettle.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#F5E6D3"))); // SoftPeach/Light Warm
                btnSettle.setTextColor(android.graphics.Color.parseColor("#8B4513")); // WarmBrown
                btnSettle.setCornerRadius((int) (8 * getResources().getDisplayMetrics().density));
                btnSettle.setOnClickListener(v -> showSettleUpDialog(tx));
                rowLayout.addView(btnSettle);
            }

            llDebtsContainer.addView(rowLayout);
        }
    }

    private void showSettleUpDialog(DebtTransaction tx) {
        String myUid = mAuth.getUid();
        if (myUid == null || houseCode == null) return;

        new AlertDialog.Builder(this)
            .setTitle("Settle Up")
            .setMessage("Would you like to request to settle your total debt of ₱" + 
                        String.format(Locale.US, "%.2f", tx.amount) + " to " + tx.creditorName + "? " +
                        "This will send a settlement request for all your outstanding shares of expenses paid by " + tx.creditorName + ".")
            .setPositiveButton("Send Request", (dialog, which) -> {
                int count = 0;
                for (Expense e : expenseList) {
                    if (!e.isPaid && tx.creditorUid.equals(e.addedByUid)) {
                        boolean hasPaid = e.paidByMembers != null && e.paidByMembers.contains(myUid);
                        boolean alreadyPending = e.pendingApprovalMembers != null && e.pendingApprovalMembers.contains(myUid);
                        if (!hasPaid && !alreadyPending) {
                            count++;
                            FirestoreManager.getInstance().requestSettlement(e.id, houseCode, userName, null);
                        }
                    }
                }
                if (count > 0) {
                    Toast.makeText(this, "Sent settlement requests for " + count + " expenses!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Requests already sent or no individual expenses to settle.", Toast.LENGTH_SHORT).show();
                }
                loadExpensesManual();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }
}
