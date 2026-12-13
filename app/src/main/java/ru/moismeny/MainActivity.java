package ru.moismeny;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.List;

/** A single activity with a persistent menu and an adaptive, scrollable content panel. */
public final class MainActivity extends Activity {
    private static final int JOURNAL = 0, EDIT = 1, HELP = 2, ABOUT = 3;
    private static final Locale RU = new Locale("ru", "RU");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", RU);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", RU);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM • EEE", RU);
    private ShiftStore store;
    private Ledger ledger;
    private LinearLayout body;
    private YearMonth month = YearMonth.now();
    private int page = JOURNAL, editing = -1;
    private LocalDate day;
    private LocalTime start, end;
    private String rest;
    private TextView total;

    @Override public void onCreate(Bundle saved) {
        setTheme(R.style.AppTheme);
        super.onCreate(saved);
        store = new ShiftStore(getFilesDir());
        try {
            ledger = store.read();
        } catch (Exception failure) {
            new AlertDialog.Builder(this).setTitle("Журнал недоступен")
                .setMessage(R.string.file_error).setCancelable(false)
                .setPositiveButton("Закрыть", (dialog, which) -> finish()).show();
            return;
        }
        if (saved != null) {
            month = YearMonth.parse(saved.getString("month"));
            page = saved.getInt("page");
            if (page == EDIT) {
                editing = saved.getInt("index");
                day = LocalDate.parse(saved.getString("day"));
                start = LocalTime.parse(saved.getString("start"));
                end = LocalTime.parse(saved.getString("end"));
                rest = saved.getString("rest");
            }
        }
        drawPage();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("month", month.toString());
        b.putInt("page", page);
        if (page == EDIT) {
            b.putInt("index", editing);
            b.putString("day", day.toString());
            b.putString("start", start.toString());
            b.putString("end", end.toString());
            b.putString("rest", rest);
        }
    }

    @Override public void onBackPressed() {
        if (page != JOURNAL) show(JOURNAL);
        else super.onBackPressed();
    }

    private void show(int target) {
        page = target;
        drawPage();
    }

    private void drawPage() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(color(R.color.surface));
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        LinearLayout column = stack();
        int width = Math.min(dp(620), getResources().getDisplayMetrics().widthPixels);
        root.addView(column, new FrameLayout.LayoutParams(width, -1, Gravity.CENTER_HORIZONTAL));
        column.setPadding(dp(18), dp(6), dp(18), 0);
        LinearLayout bar = row(column, 0);
        if (page != JOURNAL) add(bar, arrow(true, "Назад к журналу", v -> show(JOURNAL)), 0);
        TextView title = text(getString(R.string.app_name), 23, R.color.ink, true);
        bar.addView(title, weighted());
        TextView menu = button("Меню", R.color.white, R.color.primary, this::openMenu);
        bar.addView(menu);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = stack();
        body.setPadding(0, dp(6), 0, dp(28));
        scroll.addView(body);
        column.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        if (page == JOURNAL) journal();
        else if (page == EDIT) editor();
        else if (page == HELP) help();
        else about();
    }

    private void openMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, JOURNAL, 0, "Журнал");
        menu.getMenu().add(0, EDIT, 1, "Добавить смену");
        menu.getMenu().add(0, HELP, 2, "Справка");
        menu.getMenu().add(0, ABOUT, 3, "О программе");
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == EDIT) openEditor(-1);
            else show(item.getItemId());
            return true;
        });
        menu.show();
    }

    private void journal() {
        LinearLayout dates = row(body, 8);
        ImageButton previous = arrow(true, "Предыдущий месяц", v -> moveMonth(-1));
        previous.setEnabled(!month.equals(YearMonth.of(1900, 1)));
        dates.addView(previous);
        String label = month.format(MONTH);
        TextView current = text(label.substring(0, 1).toUpperCase(RU) + label.substring(1),
                18, R.color.ink, true);
        current.setGravity(Gravity.CENTER);
        dates.addView(current, weighted());
        ImageButton next = arrow(false, "Следующий месяц", v -> moveMonth(1));
        next.setEnabled(!month.equals(YearMonth.of(2100, 12)));
        dates.addView(next);
        List<Shift> entries = ledger.inMonth(month);
        int pauses = 0;
        for (Shift s : entries) pauses += s.breakMinutes;
        LinearLayout hero = card(R.color.deep);
        add(hero, text("РАБОЧЕЕ ВРЕМЯ", 13, R.color.mint, true), 0);
        add(hero, text(duration(Ledger.paidMinutes(entries)), 34, R.color.white, true), 3);
        add(hero, text("Смен: " + entries.size() + "    •    Перерывы: " + duration(pauses),
                15, R.color.mint, false), 8);
        add(hero, button("+   Добавить смену", R.color.accent, R.color.ink,
                v -> openEditor(-1)), 18);
        add(body, text("Журнал", 21, R.color.ink, true), 24);
        if (entries.isEmpty()) {
            LinearLayout empty = card(R.color.white);
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.ic_journal);
            empty.addView(icon, new LinearLayout.LayoutParams(dp(32), dp(32)));
            add(empty, text(getString(R.string.empty), 16, R.color.muted, false), 12);
        }
        for (Shift shift : entries) {
            LinearLayout tile = card(R.color.white);
            tile.setBackground(touch(R.color.white));
            tile.setOnClickListener(v -> openEditor(ledger.shifts.indexOf(shift)));
            tile.setFocusable(true);
            LinearLayout heading = row(tile, 0);
            heading.addView(text(shift.day.format(SHORT), 17, R.color.ink, true), weighted());
            heading.addView(text(duration(shift.minutes()), 17, R.color.primary, true));
            add(tile, text(shift.start + " – " + shift.end + (shift.overnight() ? " (+1)" : "")
                    + "   •   Перерыв " + shift.breakMinutes + " мин", 14, R.color.muted, false), 6);
        }
    }

    private void moveMonth(int by) {
        month = month.plusMonths(by);
        drawPage();
    }

    private void openEditor(int index) {
        editing = index;
        if (index == -1) {
            day = month.equals(YearMonth.now()) ? LocalDate.now() : month.atDay(1);
            start = LocalTime.of(9, 0);
            end = LocalTime.of(18, 0);
            rest = "60";
        } else {
            Shift value = ledger.shifts.get(index);
            day = value.day;
            start = value.start;
            end = value.end;
            rest = Integer.toString(value.breakMinutes);
        }
        show(EDIT);
    }

    private void editor() {
        add(body, text(editing < 0 ? "Новая смена" : "Изменить смену", 25, R.color.ink, true), 16);
        LinearLayout panel = card(R.color.white);
        add(panel, text("Дата начала", 14, R.color.muted, true), 0);
        add(panel, button(day.format(DATE), R.color.surface, R.color.ink, v -> {
            DatePickerDialog picker = new DatePickerDialog(this, (view, y, m, d) -> {
                day = LocalDate.of(y, m + 1, d);
                ((TextView) v).setText(day.format(DATE));
                preview();
            }, day.getYear(), day.getMonthValue() - 1, day.getDayOfMonth());
            picker.show();
        }), 6);
        LinearLayout times = row(panel, 16);
        for (boolean first : new boolean[]{true, false}) {
            LinearLayout half = stack();
            LinearLayout.LayoutParams params = weighted();
            if (first) params.rightMargin = dp(10);
            times.addView(half, params);
            add(half, text(first ? "Начало" : "Конец", 14, R.color.muted, true), 0);
            LocalTime initial = first ? start : end;
            TextView choice = button(initial.toString(), R.color.surface, R.color.ink, v -> {
                LocalTime selected = first ? start : end;
                new TimePickerDialog(this, (picker, h, m) -> {
                    LocalTime value = LocalTime.of(h, m);
                    if (first) start = value; else end = value;
                    ((TextView) v).setText(value.toString());
                    preview();
                }, selected.getHour(), selected.getMinute(), true).show();
            });
            add(half, choice, 6);
        }
        TextView label = text("Перерыв, мин", 14, R.color.muted, true);
        add(panel, label, 16);
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setSelectAllOnFocus(true);
        input.setText(rest);
        input.setHint("0");
        input.setTextColor(color(R.color.ink));
        input.setMinHeight(dp(48));
        input.setPadding(dp(14), dp(8), dp(14), dp(8));
        input.setBackground(round(R.color.surface));
        add(panel, input, 6);
        total = text("", 16, R.color.primary, true);
        total.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(panel, total, 16);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void afterTextChanged(Editable value) {
                rest = value.toString();
                preview();
            }
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) {}
        });
        preview();
        add(body, button("Сохранить", R.color.primary, R.color.white, v -> save()), 16);
        add(body, button("Отмена", R.color.white, R.color.primary, v -> show(JOURNAL)), 10);
        if (editing >= 0) {
            add(body, button("Удалить смену", R.color.surface, R.color.danger, v -> confirmDelete()), 10);
        }
    }

    private Shift draft() {
        try {
            return new Shift(day, start, end, Integer.parseInt(rest));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Введите перерыв в минутах, например 30 или 0.");
        }
    }

    private void preview() {
        try {
            Shift value = draft();
            total.setTextColor(color(R.color.primary));
            total.setText("Итого: " + duration(value.minutes()) +
                    (value.overnight() ? "\nОкончание на следующий день" : ""));
        } catch (IllegalArgumentException error) {
            showError(error.getMessage());
        }
    }

    private void showError(String message) {
        total.setTextColor(color(R.color.danger));
        total.setText(message);
    }

    private void save() {
        try {
            Shift value = draft();
            Ledger next = editing < 0 ? ledger.add(value) : ledger.edit(editing, value);
            persist(next, YearMonth.from(day));
        } catch (IllegalArgumentException error) {
            showError(error.getMessage());
        }
    }

    private void confirmDelete() {
        Shift s = ledger.shifts.get(editing);
        new AlertDialog.Builder(this).setTitle("Удалить смену?")
            .setMessage(getString(R.string.delete_prompt, s.day.format(DATE), s.start, s.end))
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить", (dialog, which) -> persist(ledger.delete(editing), month))
            .show();
    }

    private void persist(Ledger next, YearMonth target) {
        try {
            store.write(next);
        } catch (Exception e) {
            showError(getString(R.string.save_error));
            return;
        }
        ledger = next;
        month = target;
        show(JOURNAL);
    }

    private void help() {
        add(body, text(getString(R.string.help_title), 25, R.color.ink, true), 14);
        section("01   Новая смена", R.string.help_add);
        section("02   Ночная смена", R.string.help_night);
        section("03   Изменение и удаление", R.string.help_edit);
        section("04   Хранение", R.string.help_data);
    }

    private void section(String name, int description) {
        LinearLayout panel = card(R.color.white);
        add(panel, text(name, 18, R.color.primary, true), 0);
        add(panel, text(getString(description), 16, R.color.ink, false), 8);
    }

    private void about() {
        add(body, text("О программе", 25, R.color.ink, true), 16);
        LinearLayout panel = card(R.color.deep);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_app);
        panel.addView(icon, new LinearLayout.LayoutParams(dp(72), dp(72)));
        add(panel, text("Мои смены   /   1.0", 22, R.color.white, true), 8);
        add(panel, text(getString(R.string.about), 16, R.color.mint, false), 12);
        add(body, text(getString(R.string.author), 16, R.color.ink, true), 18);
        add(body, text("Учебный проект • ПП.01", 15, R.color.muted, false), 6);
    }

    private String duration(int minutes) {
        return String.format(RU, "%d ч %02d мин", minutes / 60, minutes % 60);
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private int color(int id) { return getColor(id); }

    private LinearLayout stack() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private LinearLayout row(LinearLayout parent, int margin) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        add(parent, box, margin);
        return box;
    }

    private LinearLayout card(int background) {
        LinearLayout box = stack();
        box.setBackground(round(background));
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        add(body, box, 12);
        return box;
    }

    private void add(LinearLayout parent, View child, int top) {
        int width = parent.getOrientation() == LinearLayout.VERTICAL ? -1 : -2;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, -2);
        p.topMargin = dp(top);
        parent.addView(child, p);
    }

    private LinearLayout.LayoutParams weighted() { return new LinearLayout.LayoutParams(0, -2, 1); }

    private GradientDrawable round(int fill) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color(fill));
        bg.setCornerRadius(dp(18));
        return bg;
    }

    private Drawable touch(int fill) {
        return new RippleDrawable(ColorStateList.valueOf(0x28000000), round(fill), null);
    }

    private TextView text(String value, int sp, int tint, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color(tint));
        t.setLineSpacing(0, 1.06f);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView button(String label, int fill, int tint, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setText(label);
        b.setTextSize(16);
        b.setTextColor(color(tint));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setMinHeight(dp(50));
        b.setMinimumWidth(dp(48));
        b.setBackground(touch(fill));
        b.setOnClickListener(onClick);
        return b;
    }

    private ImageButton arrow(boolean left, String label, View.OnClickListener onClick) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(left ? R.drawable.ic_left : R.drawable.ic_right);
        b.setMinimumWidth(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        b.setContentDescription(label);
        b.setBackground(touch(R.color.surface));
        b.setOnClickListener(onClick);
        return b;
    }
}
