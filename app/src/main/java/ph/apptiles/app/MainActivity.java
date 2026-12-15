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
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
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
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class MainActivity extends Activity {

    private static final int BG = 0xFF0F1724, CARD = 0xFF1B2A41, TILE = 0xFF24365A,
            TEXT = 0xFFF3F5F8, MUTED = 0xFF9AA6B8, ACCENT = 0xFFF2A541, BUTTON = 0xFF2E86AB;

    static final class AppEntry {
        String label, pkg, activity, autoGroup, group;
        Drawable icon;
        boolean overridden, hidden;
    }

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, Integer> pageOf = new HashMap<>();

    private List<AppEntry> apps = new ArrayList<>();
    private SharedPreferences overrides, hiddenPrefs;
    private GroupStore groups;
    private LinearLayout content;
    private TextView subtitle, sizeLabel, arrangeBtn, hiddenBtn;
    private SeekBar sizeBar;
    private String query = "";
    private boolean loading, arranging;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        overrides = getSharedPreferences("categories", MODE_PRIVATE);
        hiddenPrefs = getSharedPreferences("hidden", MODE_PRIVATE);
        groups = new GroupStore(this);
        Window w = getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(16), dp(14), dp(16), 0);

        root.addView(text("App Tiles", 24, TEXT, true));
        subtitle = text("Loading apps…", 13, MUTED, false);
        subtitle.setPadding(0, dp(2), 0, dp(10));
        root.addView(subtitle);

        // Toolbar: add group, arrange groups
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView addBtn = pill("+ New group", BUTTON);
        addBtn.setOnClickListener(v -> askName("New group", "", name -> {
            groups.add(name);
            render();
        }));
        bar.addView(addBtn);
        arrangeBtn = pill("Arrange groups", CARD);
        arrangeBtn.setOnClickListener(v -> {
            arranging = !arranging;
            arrangeBtn.setText(arranging ? "Done" : "Arrange groups");
            arrangeBtn.setBackground(rounded(arranging ? ACCENT : CARD, dp(18)));
            arrangeBtn.setTextColor(arranging ? BG : TEXT);
            render();
        });
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.leftMargin = dp(8);
        bar.addView(arrangeBtn, ap);
        root.addView(bar);

        // Tile size slider (applies to all groups)
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        sizeRow.setPadding(0, dp(10), 0, dp(6));
        sizeRow.addView(text("Tile size", 13, MUTED, false));
        TextView big = text("Big", 11, MUTED, false);
        big.setPadding(dp(12), 0, dp(4), 0);
        sizeRow.addView(big);
        sizeBar = new SeekBar(this);
        sizeBar.setMax(GroupStore.MAX_SIZE - GroupStore.MIN_SIZE);
        sizeBar.setProgress(groups.defaultSize() - GroupStore.MIN_SIZE);
        sizeRow.addView(sizeBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView small = text("Small", 11, MUTED, false);
        small.setPadding(dp(4), 0, dp(8), 0);
        sizeRow.addView(small);
        sizeLabel = text("", 13, ACCENT, true);
        sizeRow.addView(sizeLabel);
        updateSizeLabel(groups.defaultSize());
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (!fromUser) return;
                int size = p + GroupStore.MIN_SIZE;
                updateSizeLabel(size);
                groups.setAllSizes(size);
                pageOf.clear();
                render();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        root.addView(sizeRow);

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

        // Add / Remove / Removed buttons
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(10), 0, 0);
        TextView addAppsBtn = chip("+ Add apps", ACCENT, BG);
        addAppsBtn.setOnClickListener(v -> addAppsAnywhere());
        actions.addView(addAppsBtn);
        TextView removeBtn = chip("− Remove apps", TILE, TEXT);
        removeBtn.setOnClickListener(v -> removeAppsAnywhere());
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.leftMargin = dp(8);
        actions.addView(removeBtn, gap);
        hiddenBtn = chip("Removed (0)", TILE, MUTED);
        hiddenBtn.setOnClickListener(v -> restoreHidden());
        LinearLayout.LayoutParams gap2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap2.leftMargin = dp(8);
        actions.addView(hiddenBtn, gap2);
        root.addView(actions);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(0, dp(14), 0, dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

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
                e.autoGroup = Categories.resolve(pkg, e.label, ai);
                e.group = e.autoGroup;
                list.add(e);
            }
            Collator col = Collator.getInstance();
            list.sort((a, c) -> col.compare(a.label, c.label));
            ui.post(() -> {
                loading = false;
                apps = list;
                applyOverrides();
                render();
            });
        });
    }

    /** Applies saved "moved to group" choices; drops any that point at a deleted group. */
    private void applyOverrides() {
        SharedPreferences.Editor ed = null;
        for (AppEntry e : apps) {
            String saved = overrides.getString(key(e), null);
            if (saved != null && !groups.exists(saved)) {
                if (ed == null) ed = overrides.edit();
                ed.remove(key(e));
                saved = null;
            }
            e.overridden = saved != null;
            e.group = saved != null ? saved : e.autoGroup;
            e.hidden = hiddenPrefs.getBoolean(key(e), false);
        }
        if (ed != null) ed.apply();
    }

    private static String key(AppEntry e) { return e.pkg + "/" + e.activity; }

    // ---------------------------------------------------------------- UI

    private void render() {
        if (content == null) return;
        content.removeAllViews();

        LinkedHashMap<String, List<AppEntry>> byGroup = new LinkedHashMap<>();
        for (String id : groups.order) byGroup.put(id, new ArrayList<>());
        int shown = 0, kept = 0, hiddenCount = 0;
        for (AppEntry e : apps) {
            if (e.hidden) { hiddenCount++; continue; }
            kept++;
            if (!query.isEmpty() && !e.label.toLowerCase(Locale.ROOT).contains(query)) continue;
            List<AppEntry> g = byGroup.get(e.group);
            if (g == null) g = byGroup.get(Categories.OTHER);
            g.add(e);
            shown++;
        }

        int visible = 0;
        for (Map.Entry<String, List<AppEntry>> g : byGroup.entrySet()) {
            if (isVisible(g.getKey(), g.getValue())) visible++;
        }
        if (!loading || !apps.isEmpty()) {
            if (arranging) subtitle.setText("Use ▲ ▼ to reorder groups. Tap Done when finished.");
            else if (query.isEmpty()) subtitle.setText(kept + " apps in " + visible + " groups · long-press an app for options · pinch a group to resize");
            else subtitle.setText(shown + " match" + (shown == 1 ? "" : "es"));
        }

        if (hiddenBtn != null) {
            hiddenBtn.setText("Removed (" + hiddenCount + ")");
            hiddenBtn.setVisibility(hiddenCount > 0 ? View.VISIBLE : View.GONE);
        }

        if (shown == 0 && !apps.isEmpty() && !query.isEmpty()) {
            TextView none = text("No apps match \"" + query + "\"", 15, MUTED, false);
            none.setPadding(0, dp(30), 0, 0);
            content.addView(none);
            return;
        }

        for (Map.Entry<String, List<AppEntry>> g : byGroup.entrySet()) {
            if (isVisible(g.getKey(), g.getValue())) addSection(g.getKey(), g.getValue());
        }
    }

    /** Built-in groups show only when they have apps; your own groups always show (except while searching). */
    private boolean isVisible(String id, List<AppEntry> list) {
        if (!list.isEmpty()) return true;
        return query.isEmpty() && GroupStore.isCustom(id);
    }

    private int cardWidth() {
        int screen = getResources().getDisplayMetrics().widthPixels - dp(32);
        return Math.min(screen, dp(520));
    }

    private void addSection(String id, List<AppEntry> list) {
        int cols = groups.size(id);
        int perPage = cols * cols;
        int cell = (cardWidth() - dp(24)) / cols;
        int pages = Math.max(1, (list.size() + perPage - 1) / perPage);
        Integer saved = pageOf.get(id);
        int page = saved == null ? 0 : Math.max(0, Math.min(saved, pages - 1));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(arranging ? TILE : CARD, dp(20)));
        card.setPadding(dp(12), dp(10), dp(12), arranging ? dp(10) : dp(12));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cardWidth(), ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.bottomMargin = dp(arranging ? 8 : 14);
        content.addView(card, cp);

        // Header: name (tap to rename), count, then page controls or arrange arrows, then menu
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(4), 0, 0, arranging ? 0 : dp(8));
        TextView title = text(groups.name(id), 16, TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setOnClickListener(v -> renameGroup(id));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(text("  " + list.size(), 13, ACCENT, true));
        card.addView(head);

        if (arranging) {
            int idx = groups.order.indexOf(id);
            TextView up = iconBtn("▲");
            TextView down = iconBtn("▼");
            up.setAlpha(idx == 0 ? 0.3f : 1f);
            down.setAlpha(idx == groups.order.size() - 1 ? 0.3f : 1f);
            up.setOnClickListener(v -> { groups.move(id, -1); render(); });
            down.setOnClickListener(v -> { groups.move(id, 1); render(); });
            head.addView(up);
            head.addView(down);
            return; // compact cards while arranging
        }

        SwipeGrid grid = new SwipeGrid(this);
        grid.setColumnCount(cols);
        grid.setRowCount(cols);
        grid.pinchListener = delta -> {
            int ns = GroupStore.clampSize(groups.size(id) + delta);
            if (ns != groups.size(id)) {
                groups.setSize(id, ns);
                pageOf.remove(id);
                ui.post(this::render); // rebuild after the touch event finishes
            }
        };

        if (pages > 1) {
            TextView prev = iconBtn("‹");
            TextView label = text((page + 1) + "/" + pages, 13, MUTED, false);
            label.setPadding(dp(4), 0, dp(4), 0);
            TextView next = iconBtn("›");
            head.addView(prev);
            head.addView(label);
            head.addView(next);
            final int[] cur = {page};
            Runnable refresh = () -> {
                pageOf.put(id, cur[0]);
                label.setText((cur[0] + 1) + "/" + pages);
                prev.setAlpha(cur[0] == 0 ? 0.3f : 1f);
                next.setAlpha(cur[0] == pages - 1 ? 0.3f : 1f);
                fillGrid(grid, list, cur[0], cols, cell);
            };
            prev.setOnClickListener(v -> { if (cur[0] > 0) { cur[0]--; refresh.run(); } });
            next.setOnClickListener(v -> { if (cur[0] < pages - 1) { cur[0]++; refresh.run(); } });
            grid.swipeListener = dir -> {
                int n = cur[0] + dir;
                if (n >= 0 && n < pages) { cur[0] = n; refresh.run(); }
            };
            refresh.run();
        } else {
            fillGrid(grid, list, 0, cols, cell);
        }

        TextView plus = iconBtn("+");
        plus.setTextColor(ACCENT);
        plus.setContentDescription("Add apps to " + groups.name(id));
        plus.setOnClickListener(v -> addAppsTo(id));
        head.addView(plus);
        TextView minus = iconBtn("−");
        minus.setContentDescription("Remove apps from " + groups.name(id));
        minus.setOnClickListener(v -> removeAppsFrom(id));
        head.addView(minus);

        TextView menu = iconBtn("⋮");
        menu.setOnClickListener(v -> groupMenu(id, list.size()));
        head.addView(menu);

        if (list.isEmpty()) {
            TextView hint = text("Empty. Tap + to add apps, or long-press any app and choose \"Move to group\".", 13, MUTED, false);
            hint.setPadding(dp(4), dp(4), dp(4), dp(8));
            card.addView(hint);
        } else {
            card.addView(grid);
        }
    }

    private void fillGrid(GridLayout grid, List<AppEntry> list, int page, int cols, int cell) {
        grid.removeAllViews();
        int perPage = cols * cols;
        int rows = Math.min(cols, Math.max(1, (Math.min(list.size() - page * perPage, perPage) + cols - 1) / cols));
        if (list.size() > perPage) rows = cols; // keep paged groups a constant height
        for (int i = 0; i < rows * cols; i++) {
            int pos = page * perPage + i;
            View v = pos < list.size() ? tile(list.get(pos), cell, cols) : new View(this);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / cols), GridLayout.spec(i % cols));
            lp.width = cell;
            lp.height = cell;
            grid.addView(v, lp);
        }
    }

    private View tile(AppEntry e, int cell, int cols) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(new InsetDrawable(rounded(TILE, dp(cols >= 5 ? 12 : 16)), dp(cols >= 5 ? 2 : 3)));
        int pad = dp(cols >= 5 ? 3 : 6);
        box.setPadding(pad, pad, pad, pad);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(e.icon);
        int is = (int) (cell * (cols >= 5 ? 0.5f : 0.46f));
        box.addView(icon, new LinearLayout.LayoutParams(is, is));

        int sp = cols <= 3 ? 13 : cols == 4 ? 11 : cols == 5 ? 10 : 9;
        TextView label = text(e.label, sp, TEXT, false);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setPadding(0, dp(cols >= 5 ? 2 : 4), 0, 0);
        box.addView(label, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        box.setContentDescription(e.label);
        box.setOnClickListener(v -> launch(e));
        box.setOnLongClickListener(v -> { appMenu(e); return true; });
        return box;
    }

    // ---------------------------------------------------------------- group actions

    private void groupMenu(String id, int count) {
        List<String> items = new ArrayList<>();
        items.add("Rename");
        items.add("Tile size for this group");
        items.add("Move up");
        items.add("Move down");
        items.add("Move to top");
        items.add("Move to bottom");
        if (GroupStore.isCustom(id)) items.add("Delete group");
        dialog().setTitle(groups.name(id) + " · " + count + " app" + (count == 1 ? "" : "s"))
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    switch (items.get(which)) {
                        case "Rename": renameGroup(id); break;
                        case "Tile size for this group": pickGroupSize(id); break;
                        case "Move up": groups.move(id, -1); render(); break;
                        case "Move down": groups.move(id, 1); render(); break;
                        case "Move to top": groups.moveTo(id, 0); render(); break;
                        case "Move to bottom": groups.moveTo(id, groups.order.size()); render(); break;
                        case "Delete group": deleteGroup(id, count); break;
                        default: break;
                    }
                })
                .show();
    }

    private void renameGroup(String id) {
        String hint = GroupStore.isCustom(id) ? "" : " (leave empty to reset to \"" + id + "\")";
        askName("Rename group" + hint, groups.name(id), name -> {
            groups.rename(id, name);
            render();
        });
    }

    private void pickGroupSize(String id) {
        String[] opts = new String[GroupStore.MAX_SIZE - GroupStore.MIN_SIZE + 1];
        for (int s = GroupStore.MIN_SIZE; s <= GroupStore.MAX_SIZE; s++) {
            String note = s == GroupStore.MIN_SIZE ? " (biggest)" : s == GroupStore.MAX_SIZE ? " (smallest)" : "";
            opts[s - GroupStore.MIN_SIZE] = s + " × " + s + note;
        }
        dialog().setTitle("Tile size: " + groups.name(id))
                .setSingleChoiceItems(opts, groups.size(id) - GroupStore.MIN_SIZE, (d, which) -> {
                    groups.setSize(id, which + GroupStore.MIN_SIZE);
                    pageOf.remove(id);
                    d.dismiss();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteGroup(String id, int count) {
        String msg = count == 0 ? "This group is empty."
                : "Its " + count + " app" + (count == 1 ? "" : "s") + " will go back to their automatic groups.";
        dialog().setTitle("Delete \"" + groups.name(id) + "\"?")
                .setMessage(msg)
                .setPositiveButton("Delete", (d, w) -> {
                    groups.delete(id);
                    applyOverrides();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------------------------------------------------------------- app actions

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

    private void appMenu(AppEntry e) {
        List<String> items = new ArrayList<>();
        items.add("Move to group");
        if (e.overridden) items.add("Reset to automatic (" + groups.name(e.autoGroup) + ")");
        items.add("Remove from App Tiles");
        items.add("Uninstall app");
        items.add("App info");
        dialog().setTitle(e.label + " · " + groups.name(e.group))
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    String choice = items.get(which);
                    if (choice.startsWith("Move")) pickGroup(e);
                    else if (choice.startsWith("Reset")) setGroup(e, null);
                    else if (choice.startsWith("Remove")) setHidden(Collections.singletonList(e), true);
                    else if (choice.startsWith("Uninstall")) uninstall(e);
                    else openAppInfo(e);
                })
                .show();
    }

    private void pickGroup(AppEntry e) {
        List<String> ids = new ArrayList<>(groups.order);
        String[] names = new String[ids.size() + 1];
        int current = -1;
        for (int i = 0; i < ids.size(); i++) {
            names[i] = groups.name(ids.get(i));
            if (ids.get(i).equals(e.group)) current = i;
        }
        names[ids.size()] = "+ New group…";
        dialog().setTitle("Move " + e.label + " to")
                .setSingleChoiceItems(names, current, (d, which) -> {
                    d.dismiss();
                    if (which == ids.size()) {
                        askName("New group", "", name -> setGroup(e, groups.add(name)));
                    } else {
                        setGroup(e, ids.get(which));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setGroup(AppEntry e, String id) {
        SharedPreferences.Editor ed = overrides.edit();
        if (id == null || id.equals(e.autoGroup)) {
            ed.remove(key(e));
            e.overridden = false;
            e.group = e.autoGroup;
        } else {
            ed.putString(key(e), id);
            e.overridden = true;
            e.group = id;
        }
        ed.apply();
        render();
        Toast.makeText(this, e.label + " → " + groups.name(e.group), Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- add / remove

    /** "+ Add apps": choose a group (empty ones included), then the apps to put in it. */
    private void addAppsAnywhere() {
        if (apps.isEmpty()) return;
        List<String> ids = new ArrayList<>(groups.order);
        String[] names = new String[ids.size()];
        for (int i = 0; i < ids.size(); i++) names[i] = groups.name(ids.get(i));
        dialog().setTitle("Add apps to which group?")
                .setItems(names, (d, which) -> addAppsTo(ids.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Pick any app not already shown in this group (removed apps included) and put it here. */
    private void addAppsTo(String id) {
        List<AppEntry> cands = new ArrayList<>();
        for (AppEntry e : apps) if (e.hidden || !id.equals(e.group)) cands.add(e);
        String name = groups.name(id);
        pickApps("Add to " + name, cands, "Add", true, chosen -> {
            SharedPreferences.Editor ed = overrides.edit();
            SharedPreferences.Editor hd = hiddenPrefs.edit();
            for (AppEntry e : chosen) {
                if (id.equals(e.autoGroup)) { ed.remove(key(e)); e.overridden = false; }
                else { ed.putString(key(e), id); e.overridden = true; }
                e.group = id;
                e.hidden = false;
                hd.remove(key(e));
            }
            ed.apply();
            hd.apply();
            pageOf.remove(id);
            render();
            toast(chosen.size() + (chosen.size() == 1 ? " app" : " apps") + " added to " + name);
        });
    }

    /** "− Remove apps": pick from every app currently shown. */
    private void removeAppsAnywhere() {
        List<AppEntry> cands = new ArrayList<>();
        for (AppEntry e : apps) if (!e.hidden) cands.add(e);
        pickApps("Remove from App Tiles", cands, "Remove", true, chosen -> setHidden(chosen, true));
    }

    private void removeAppsFrom(String id) {
        List<AppEntry> cands = new ArrayList<>();
        for (AppEntry e : apps) if (!e.hidden && id.equals(e.group)) cands.add(e);
        pickApps("Remove from " + groups.name(id), cands, "Remove", false, chosen -> setHidden(chosen, true));
    }

    /** "Removed (n)": bring removed apps back to their group. */
    private void restoreHidden() {
        List<AppEntry> cands = new ArrayList<>();
        for (AppEntry e : apps) if (e.hidden) cands.add(e);
        pickApps("Bring back removed apps", cands, "Restore", true, chosen -> setHidden(chosen, false));
    }

    /** Removing only hides the app from App Tiles; it stays installed on the phone. */
    private void setHidden(List<AppEntry> list, boolean hide) {
        if (list.isEmpty()) return;
        SharedPreferences.Editor hd = hiddenPrefs.edit();
        for (AppEntry e : list) {
            e.hidden = hide;
            if (hide) hd.putBoolean(key(e), true); else hd.remove(key(e));
        }
        hd.apply();
        render();
        String what = list.size() == 1 ? list.get(0).label : list.size() + " apps";
        toast(hide ? what + " removed from App Tiles (still installed)" : what + " restored");
    }

    private void uninstall(AppEntry e) {
        try {
            startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + e.pkg)));
        } catch (Exception ex) {
            toast("Can't uninstall " + e.label);
        }
    }

    interface OnPicked { void picked(List<AppEntry> chosen); }

    /** A searchable checklist of apps. */
    private void pickApps(String title, List<AppEntry> cands, String action, boolean showGroup, OnPicked cb) {
        if (cands.isEmpty()) { toast("No apps to choose from"); return; }
        Set<AppEntry> chosen = new HashSet<>();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);

        EditText find = new EditText(this);
        find.setHint("Search");
        find.setSingleLine(true);
        find.setInputType(InputType.TYPE_CLASS_TEXT);
        box.addView(find);

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(rows);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(380)));

        List<View> rowViews = new ArrayList<>();
        for (AppEntry e : cands) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(6), 0, dp(6));
            ImageView ic = new ImageView(this);
            ic.setImageDrawable(e.icon);
            r.addView(ic, new LinearLayout.LayoutParams(dp(32), dp(32)));
            LinearLayout txt = new LinearLayout(this);
            txt.setOrientation(LinearLayout.VERTICAL);
            txt.setPadding(dp(12), 0, dp(8), 0);
            TextView name = new TextView(this);
            name.setText(e.label);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            txt.addView(name);
            if (showGroup) {
                TextView sub = new TextView(this);
                sub.setText(e.hidden ? "Removed" : groups.name(e.group));
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                sub.setAlpha(0.6f);
                txt.addView(sub);
            }
            r.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            CheckBox check = new CheckBox(this);
            check.setClickable(false);
            check.setFocusable(false);
            r.addView(check);
            r.setOnClickListener(v -> {
                boolean now = !check.isChecked();
                check.setChecked(now);
                if (now) chosen.add(e); else chosen.remove(e);
            });
            r.setTag(e.label.toLowerCase(Locale.ROOT));
            rows.addView(r);
            rowViews.add(r);
        }
        find.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                for (View v : rowViews) v.setVisibility(q.isEmpty() || ((String) v.getTag()).contains(q) ? View.VISIBLE : View.GONE);
            }
        });

        dialog().setTitle(title)
                .setView(box)
                .setPositiveButton(action, (d, w) -> {
                    if (chosen.isEmpty()) { toast("No apps selected"); return; }
                    List<AppEntry> out = new ArrayList<>();
                    for (AppEntry e : cands) if (chosen.contains(e)) out.add(e);
                    cb.picked(out);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private void openAppInfo(AppEntry e) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + e.pkg)));
        } catch (Exception ex) {
            Toast.makeText(this, "Can't open app info", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- helpers

    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
    }

    private void askName(String title, String initial, Consumer<String> onOk) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setText(initial);
        input.setSelectAllOnFocus(true);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(input);
        AlertDialog d = dialog().setTitle(title)
                .setView(box)
                .setPositiveButton("OK", (dlg, w) -> onOk.accept(input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .create();
        d.show();
        input.requestFocus();
    }

    private void updateSizeLabel(int size) {
        sizeLabel.setText(size + "×" + size);
    }

    private TextView chip(String s, int bg, int fg) {
        TextView v = text(s, 13, fg, true);
        v.setPadding(dp(14), dp(8), dp(14), dp(8));
        v.setBackground(rounded(bg, dp(18)));
        return v;
    }

    private TextView pill(String s, int bg) {
        TextView v = text(s, 14, TEXT, true);
        v.setPadding(dp(14), dp(8), dp(14), dp(8));
        v.setBackground(rounded(bg, dp(18)));
        return v;
    }

    private TextView iconBtn(String s) {
        TextView v = text(s, 20, TEXT, true);
        v.setPadding(dp(10), 0, dp(10), 0);
        v.setGravity(Gravity.CENTER);
        v.setMinWidth(dp(36));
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
