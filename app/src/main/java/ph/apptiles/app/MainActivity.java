package ph.apptiles.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int COLS = 4, ROWS = 4, PER_PAGE = COLS * ROWS;

    private static final int BG = 0xFF0F1724, CARD = 0xFF1B2A41, TILE = 0xFF24365A,
            TEXT = 0xFFF3F5F8, MUTED = 0xFF9AA6B8, ACCENT = 0xFFF2A541;

    static final class AppEntry {
        String label, pkg, activity, autoCategory, category;
        Drawable icon;
        boolean overridden;
    }

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, Integer> pageOf = new HashMap<>();

    private List<AppEntry> apps = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout content;
    private TextView subtitle;
    private String query = "";
    private boolean loading;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("categories", MODE_PRIVATE);
        Window w = getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(16), dp(14), dp(16), 0);

        TextView title = text("App Tiles", 24, TEXT, true);
        root.addView(title);
        subtitle = text("Loading apps…", 13, MUTED, false);
        subtitle.setPadding(0, dp(2), 0, dp(10));
        root.addView(subtitle);

        EditText search = new EditText(this);
        search.setHint("Search apps");
        search.setHintTextColor(MUTED);
        search.setTextColor(TEXT);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setBackground(rounded(CARD, dp(14)));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                pageOf.clear();
                render();
            }
        });
        root.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(0, dp(14), 0, dp(24));
        scroll.addView(content);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, sp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps(); // picks up apps installed or removed while we were away
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        render(); // folding/unfolding changes the width
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        exec.shutdownNow();
    }

    // ---------------------------------------------------------------- data

    private void loadApps() {
        if (loading) return;
        loading = true;
        exec.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> found = pm.queryIntentActivities(main, 0);
            List<AppEntry> list = new ArrayList<>();
            for (ResolveInfo ri : found) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName())) continue;
                AppEntry e = new AppEntry();
                e.pkg = pkg;
                e.activity = ri.activityInfo.name;
                CharSequence l = ri.loadLabel(pm);
                e.label = l == null ? pkg : l.toString();
                e.icon = ri.loadIcon(pm);
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                e.autoCategory = Categories.resolve(pkg, e.label, ai);
                String saved = prefs.getString(key(e), null);
                e.overridden = saved != null;
                e.category = saved != null ? saved : e.autoCategory;
                list.add(e);
            }
            Collator col = Collator.getInstance();
            list.sort((a, c) -> col.compare(a.label, c.label));
            ui.post(() -> {
                loading = false;
                apps = list;
                render();
            });
        });
    }

    private static String key(AppEntry e) { return e.pkg + "/" + e.activity; }

    // ---------------------------------------------------------------- UI

    private void render() {
        if (content == null) return;
        content.removeAllViews();

        LinkedHashMap<String, List<AppEntry>> groups = new LinkedHashMap<>();
        for (String c : Categories.ORDER) groups.put(c, new ArrayList<>());
        int shown = 0;
        for (AppEntry e : apps) {
            if (!query.isEmpty() && !e.label.toLowerCase(Locale.ROOT).contains(query)) continue;
            List<AppEntry> g = groups.get(e.category);
            if (g == null) g = groups.get(Categories.OTHER);
            g.add(e);
            shown++;
        }

        int nonEmpty = 0;
        for (List<AppEntry> g : groups.values()) if (!g.isEmpty()) nonEmpty++;
        if (!loading || !apps.isEmpty()) {
            subtitle.setText(query.isEmpty()
                    ? apps.size() + " apps in " + nonEmpty + " categories · long-press an app to move it"
                    : shown + " match" + (shown == 1 ? "" : "es"));
        }

        if (shown == 0 && !apps.isEmpty()) {
            TextView none = text("No apps match \"" + query + "\"", 15, MUTED, false);
            none.setPadding(0, dp(30), 0, 0);
            content.addView(none);
            return;
        }

        // Tile size: 4 columns, capped so tiles stay tidy on a wide (unfolded) screen.
        int screen = getResources().getDisplayMetrics().widthPixels - dp(32);
        int cardInner = Math.min(screen, dp(520)) - dp(24);
        int cell = cardInner / COLS;

        for (Map.Entry<String, List<AppEntry>> g : groups.entrySet()) {
            if (!g.getValue().isEmpty()) addSection(g.getKey(), g.getValue(), cell);
        }
    }

    private void addSection(String name, List<AppEntry> list, int cell) {
        int pages = (list.size() + PER_PAGE - 1) / PER_PAGE;
        Integer saved = pageOf.get(name);
        int page = saved == null ? 0 : Math.max(0, Math.min(saved, pages - 1));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, dp(20)));
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cell * COLS + dp(24), ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.bottomMargin = dp(14);
        content.addView(card, cp);

        // Header: name, count, and page controls
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(4), 0, dp(2), dp(8));
        TextView t = text(name, 16, TEXT, true);
        head.addView(t);
        TextView count = text("  " + list.size(), 13, ACCENT, true);
        head.addView(count);
        View spacer = new View(this);
        head.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        card.addView(head);

        SwipeGrid grid = new SwipeGrid(this);
        grid.setColumnCount(COLS);
        grid.setRowCount(ROWS);
        card.addView(grid);

        if (pages > 1) {
            TextView prev = pager("‹");
            TextView label = text((page + 1) + "/" + pages, 13, MUTED, false);
            label.setPadding(dp(6), 0, dp(6), 0);
            TextView next = pager("›");
            head.addView(prev);
            head.addView(label);
            head.addView(next);

            final int[] cur = {page};
            Runnable refresh = () -> {
                pageOf.put(name, cur[0]);
                label.setText((cur[0] + 1) + "/" + pages);
                prev.setAlpha(cur[0] == 0 ? 0.3f : 1f);
                next.setAlpha(cur[0] == pages - 1 ? 0.3f : 1f);
                fillGrid(grid, list, cur[0], cell);
            };
            prev.setOnClickListener(v -> { if (cur[0] > 0) { cur[0]--; refresh.run(); } });
            next.setOnClickListener(v -> { if (cur[0] < pages - 1) { cur[0]++; refresh.run(); } });
            grid.listener = dir -> {
                int n = cur[0] + dir;
                if (n >= 0 && n < pages) { cur[0] = n; refresh.run(); }
            };
            refresh.run();
        } else {
            fillGrid(grid, list, 0, cell);
        }
    }

    private void fillGrid(GridLayout grid, List<AppEntry> list, int page, int cell) {
        grid.removeAllViews();
        for (int i = 0; i < PER_PAGE; i++) {
            int pos = page * PER_PAGE + i;
            View v = pos < list.size() ? tile(list.get(pos), cell) : new View(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / COLS), GridLayout.spec(i % COLS));
            lp.width = cell;
            lp.height = cell;
            grid.addView(v, lp);
        }
    }

    private View tile(AppEntry e, int cell) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        int inset = dp(3);
        GradientDrawable bg = rounded(TILE, dp(16));
        box.setBackground(new android.graphics.drawable.InsetDrawable(bg, inset));
        box.setPadding(dp(6), dp(6), dp(6), dp(6));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(e.icon);
        int is = (int) (cell * 0.46f);
        box.addView(icon, new LinearLayout.LayoutParams(is, is));

        TextView label = text(e.label, 11, TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setPadding(0, dp(4), 0, 0);
        box.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        box.setContentDescription(e.label);
        box.setOnClickListener(v -> launch(e));
        box.setOnLongClickListener(v -> { showMenu(e); return true; });
        return box;
    }

    private void launch(AppEntry e) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(new ComponentName(e.pkg, e.activity));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Exception ex) {
            Toast.makeText(this, "Can't open " + e.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void showMenu(AppEntry e) {
        List<String> items = new ArrayList<>();
        items.add("Move to another category");
        if (e.overridden) items.add("Reset to automatic (" + e.autoCategory + ")");
        items.add("App info");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(e.label + " · " + e.category)
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    String choice = items.get(which);
                    if (choice.startsWith("Move")) pickCategory(e);
                    else if (choice.startsWith("Reset")) setCategory(e, null);
                    else openAppInfo(e);
                })
                .show();
    }

    private void pickCategory(AppEntry e) {
        int current = 0;
        for (int i = 0; i < Categories.ORDER.length; i++) if (Categories.ORDER[i].equals(e.category)) current = i;
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Move " + e.label + " to")
                .setSingleChoiceItems(Categories.ORDER, current, (d, which) -> {
                    setCategory(e, Categories.ORDER[which]);
                    d.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setCategory(AppEntry e, String cat) {
        SharedPreferences.Editor ed = prefs.edit();
        if (cat == null || cat.equals(e.autoCategory)) {
            ed.remove(key(e));
            e.overridden = false;
            e.category = e.autoCategory;
        } else {
            ed.putString(key(e), cat);
            e.overridden = true;
            e.category = cat;
        }
        ed.apply();
        render();
        Toast.makeText(this, e.label + " → " + e.category, Toast.LENGTH_SHORT).show();
    }

    private void openAppInfo(AppEntry e) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + e.pkg)));
        } catch (Exception ex) {
            Toast.makeText(this, "Can't open app info", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- helpers

    private TextView pager(String s) {
        TextView v = text(s, 22, TEXT, true);
        v.setPadding(dp(10), 0, dp(10), 0);
        v.setGravity(Gravity.CENTER);
        return v;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
