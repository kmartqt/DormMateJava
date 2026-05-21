package ph.edu.cnsc.dormmatejava;

import android.app.Activity;
import android.content.Intent;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class NavigationHelper {
    public static void setupBottomNavigation(Activity activity, int selectedItemId) {
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottom_navigation);
        if (bottomNav == null) return;
        
        bottomNav.setSelectedItemId(selectedItemId);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == selectedItemId) return true;

            Intent intent = null;
            if (id == R.id.nav_dashboard) {
                intent = new Intent(activity, DashboardActivity.class);
            } else if (id == R.id.nav_chores) {
                intent = new Intent(activity, ChoresActivity.class);
            } else if (id == R.id.nav_grocery) {
                intent = new Intent(activity, GroceryActivity.class);
            } else if (id == R.id.nav_fridge) {
                intent = new Intent(activity, FridgeActivity.class);
            } else if (id == R.id.nav_settings) {
                intent = new Intent(activity, SettingsActivity.class);
            }

            if (intent != null) {
                activity.startActivity(intent);
                activity.overridePendingTransition(0, 0);
                activity.finish();
                return true;
            }
            return false;
        });
    }
}
