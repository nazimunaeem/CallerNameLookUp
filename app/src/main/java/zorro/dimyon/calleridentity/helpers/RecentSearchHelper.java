package zorro.dimyon.calleridentity.helpers;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight SharedPreferences store for recent home-screen number lookups.
 */
public class RecentSearchHelper {

    private static final String PREF_NAME = "truename_recent_searches";
    private static final String KEY_ITEMS = "items";
    private static final int MAX_ITEMS = 6;

    public static class RecentItem {
        public final String phoneNumber;
        public final String callerName;
        public final String address;
        public final boolean isSpam;

        public RecentItem(String phoneNumber, String callerName, String address, boolean isSpam) {
            this.phoneNumber = phoneNumber;
            this.callerName = callerName;
            this.address = address;
            this.isSpam = isSpam;
        }
    }

    private final SharedPreferences prefs;

    public RecentSearchHelper(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void addSearch(String phoneNumber, String callerName, String address, boolean isSpam) {
        if (phoneNumber == null || phoneNumber.trim().isEmpty()) return;
        List<RecentItem> existing = getRecentSearches();
        JSONArray updated = new JSONArray();
        try {
            JSONObject first = new JSONObject();
            first.put("phone", phoneNumber.trim());
            first.put("name", callerName != null && !callerName.isEmpty() ? callerName : phoneNumber.trim());
            first.put("address", address != null ? address : "");
            first.put("spam", isSpam);
            updated.put(first);

            for (RecentItem item : existing) {
                if (updated.length() >= MAX_ITEMS) break;
                if (item.phoneNumber.equals(phoneNumber.trim())) continue;
                JSONObject obj = new JSONObject();
                obj.put("phone", item.phoneNumber);
                obj.put("name", item.callerName);
                obj.put("address", item.address);
                obj.put("spam", item.isSpam);
                updated.put(obj);
            }
            prefs.edit().putString(KEY_ITEMS, updated.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public List<RecentItem> getRecentSearches() {
        List<RecentItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_ITEMS, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                list.add(new RecentItem(
                        obj.optString("phone", ""),
                        obj.optString("name", ""),
                        obj.optString("address", ""),
                        obj.optBoolean("spam", false)
                ));
            }
        } catch (JSONException ignored) {
        }
        return list;
    }

    public void clear() {
        prefs.edit().remove(KEY_ITEMS).apply();
    }
}
