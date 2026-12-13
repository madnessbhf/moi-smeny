package ru.moismeny;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Immutable snapshots: a storage failure cannot mutate the displayed journal. */
public final class Ledger {
    public final List<Shift> shifts;

    public Ledger(List<Shift> source) {
        ArrayList<Shift> copy = new ArrayList<>(source);
        copy.sort(Comparator.comparing(Shift::startsAt).reversed());
        for (int i = 1; i < copy.size(); i++) {
            if (copy.get(i).overlaps(copy.get(i - 1)))
                throw new IllegalArgumentException("Это время уже занято другой сменой.");
        }
        shifts = Collections.unmodifiableList(copy);
    }

    public Ledger add(Shift value) {
        List<Shift> copy = new ArrayList<>(shifts);
        copy.add(value);
        return new Ledger(copy);
    }

    public Ledger edit(int index, Shift value) {
        List<Shift> copy = new ArrayList<>(shifts);
        copy.set(index, value);
        return new Ledger(copy);
    }

    public Ledger delete(int index) {
        List<Shift> copy = new ArrayList<>(shifts);
        copy.remove(index);
        return new Ledger(copy);
    }

    public List<Shift> inMonth(YearMonth month) {
        List<Shift> result = new ArrayList<>();
        for (Shift s : shifts) if (YearMonth.from(s.day).equals(month)) result.add(s);
        return result;
    }

    public static int paidMinutes(List<Shift> entries) {
        int total = 0;
        for (Shift s : entries) total += s.minutes();
        return total;
    }
}
