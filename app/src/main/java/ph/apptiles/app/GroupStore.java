package ph.apptiles.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Saves the user's group layout: the order of groups, custom groups, renamed groups and tile size.
 * Built-in groups use their category name as id; custom groups use ids starting with "c_".
 */
final class GroupStore {

    static final int MIN_SIZE = 3, MAX_SIZE = 6, DEFAULT_SIZE = 4;

    private final SharedPreferences p;
    final List<String> order = new ArrayList<>();

    GroupStore(Context c) {
        p = c.getSharedPreferences("groups", Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        order.clear();
        String saved = p.getString("order", null);
        if (saved != null) {
            try {
                JSONArray a = new JSONArray(saved);
                for (int i = 0; i < a.length(); i++) order.add(a.getString(i));
            } catch (JSONException ignored) {
                order.clear();
            }
        }
        Set<String> builtIns = new HashSet<>(Arrays.asList(Categories.ORDER));
        order.removeIf(id -> !isCustom(id) && !builtIns.contains(id));
        List<String> unique = new ArrayList<>(new LinkedHashSet<>(order));
        order.clear();
        order.addAll(unique);
        for (String b : Categories.ORDER) if (!order.contains(b)) order.add(b);
        save();
    }

    private void save() {
        p.edit().putString("order", new JSONArray(order).toString()).apply();
    }

    static boolean isCustom(String id) { return id.startsWith("c_"); }

    boolean exists(String id) { return order.contains(id); }

    String name(String id) {
        return p.getString("name_" + id, isCustom(id) ? "New group" : id);
    }

    /** Empty name resets a built-in group to its default name; custom groups keep their old name. */
    void rename(String id, String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            if (!isCustom(id)) p.edit().remove("name_" + id).apply();
            return;
        }
        p.edit().putString("name_" + id, n).apply();
    }

    /** Adds a custom group at the top and returns its id. */
    String add(String name) {
        String id = "c_" + System.currentTimeMillis();
        order.add(0, id);
        save();
        rename(id, name == null || name.trim().isEmpty() ? "New group" : name);
        return id;
    }

    void delete(String id) {
        if (!isCustom(id)) return;
        order.remove(id);
        save();
        p.edit().remove("name_" + id).remove("size_" + id).apply();
    }

    /** Moves a group to a new position (clamped to the list). */
    void moveTo(String id, int newIndex) {
        int i = order.indexOf(id);
        if (i < 0) return;
        order.remove(i);
        int j = Math.max(0, Math.min(newIndex, order.size()));
        order.add(j, id);
        save();
    }

    void move(String id, int delta) {
        int i = order.indexOf(id);
        if (i >= 0) moveTo(id, i + delta);
    }

    int defaultSize() { return p.getInt("default_size", DEFAULT_SIZE); }

    /** Tiles per row (and per column) for this group. */
    int size(String id) { return clampSize(p.getInt("size_" + id, defaultSize())); }

    void setSize(String id, int size) { p.edit().putInt("size_" + id, clampSize(size)).apply(); }

    /** Sets one size for every group, clearing per-group sizes. */
    void setAllSizes(int size) {
        SharedPreferences.Editor e = p.edit().putInt("default_size", clampSize(size));
        for (String id : order) e.remove("size_" + id);
        e.apply();
    }

    static int clampSize(int s) { return Math.max(MIN_SIZE, Math.min(MAX_SIZE, s)); }
}
