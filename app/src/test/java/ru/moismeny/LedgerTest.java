package ru.moismeny;

import org.json.JSONException;
import org.junit.Test;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class LedgerTest {
    private final LocalDate day = LocalDate.of(2024, 2, 29);
    private final Shift regular = new Shift(day, LocalTime.of(9, 0), LocalTime.of(18, 0), 60);
    private final Shift night = new Shift(day, LocalTime.of(22, 0), LocalTime.of(6, 0), 30);
    private final Shift march = new Shift(day.plusDays(1), LocalTime.of(6, 0), LocalTime.of(8, 0), 0);
    private final Ledger empty = new Ledger(Collections.emptyList());
    private final LedgerJson json = new LedgerJson();

    @Test public void ordinaryDay() {
        assertEquals(480, regular.minutes());
        assertFalse(regular.overnight());
        assertEquals(day, regular.endsAt().toLocalDate());
    }

    @Test public void nightAcrossMonths() {
        assertTrue(night.overnight());
        assertEquals(450, night.minutes());
        assertEquals(LocalDate.of(2024, 3, 1), night.endsAt().toLocalDate());
    }

    @Test public void shortestAndLongestShift() {
        assertEquals(1, new Shift(day, LocalTime.of(23, 59), LocalTime.MIDNIGHT, 0).minutes());
        assertEquals(1439, new Shift(day, LocalTime.MIDNIGHT, LocalTime.of(23, 59), 0).minutes());
        assertEquals(1, new Shift(day, regular.start, regular.end, 539).minutes());
    }

    @Test public void rejectsZeroDuration() {
        assertThrows(IllegalArgumentException.class, () -> new Shift(day, regular.start, regular.start, 0));
    }

    @Test public void rejectsNegativeEqualAndGreaterBreak() {
        for (int rest : new int[]{-1, 540, 541, Integer.MAX_VALUE})
            assertThrows(IllegalArgumentException.class, () -> new Shift(day, regular.start, regular.end, rest));
    }

    @Test public void supportedYears() {
        for (int year : new int[]{1900, 2100})
            assertEquals(540, new Shift(LocalDate.of(year, 1, 1), regular.start, regular.end, 0).minutes());
        for (int year : new int[]{1899, 2101})
            assertThrows(IllegalArgumentException.class,
                () -> new Shift(LocalDate.of(year, 1, 1), regular.start, regular.end, 0));
    }

    @Test public void rejectsSecondsAndNull() {
        assertThrows(IllegalArgumentException.class, () -> new Shift(day, regular.start.plusSeconds(1), regular.end, 0));
        assertThrows(IllegalArgumentException.class, () -> new Shift(day, regular.start, regular.end.plusNanos(1), 0));
        assertThrows(NullPointerException.class, () -> new Shift(null, regular.start, regular.end, 0));
    }

    @Test public void adjacentIntervals() {
        assertFalse(night.overlaps(march));
        assertFalse(march.overlaps(night));
        assertEquals(2, empty.add(night).add(march).shifts.size());
    }

    @Test public void overlappingIntervals() {
        Shift conflict = new Shift(march.day, march.start.minusMinutes(1), march.end, 0);
        assertTrue(conflict.overlaps(night));
        assertTrue(night.overlaps(conflict));
        assertThrows(IllegalArgumentException.class, () -> empty.add(night).add(conflict));
        assertThrows(IllegalArgumentException.class, () -> empty.add(night).add(night));
    }

    @Test public void monthByStartDateNewestFirst() {
        Ledger book = new Ledger(Arrays.asList(regular, march, night));
        assertEquals(Arrays.asList(march, night, regular), book.shifts);
        assertEquals(930, Ledger.paidMinutes(book.inMonth(YearMonth.of(2024, 2))));
        assertEquals(120, Ledger.paidMinutes(book.inMonth(YearMonth.of(2024, 3))));
        assertEquals(0, Ledger.paidMinutes(book.inMonth(YearMonth.of(2025, 2))));
        assertTrue(empty.inMonth(YearMonth.of(2024, 2)).isEmpty());
    }

    @Test public void editDeleteAndSnapshot() {
        Ledger before = empty.add(regular).add(night);
        Ledger after = before.edit(1, march);
        assertEquals(Arrays.asList(march, night), after.shifts);
        assertEquals(Collections.singletonList(night), after.delete(0).shifts);
        assertEquals(Arrays.asList(night, regular), before.shifts);
        assertThrows(IllegalArgumentException.class, () -> before.edit(0, regular));
        assertThrows(IndexOutOfBoundsException.class, () -> empty.delete(0));
        assertThrows(IndexOutOfBoundsException.class, () -> empty.edit(-1, regular));
        assertThrows(UnsupportedOperationException.class, () -> before.shifts.clear());
    }

    @Test public void fileRoundTrip() throws Exception {
        assertTrue(json.decode(json.encode(empty)).shifts.isEmpty());
        Ledger book = empty.add(regular).add(night).add(march);
        Ledger copy = json.decode(json.encode(book));
        assertEquals(book.shifts.size(), copy.shifts.size());
        for (int i = 0; i < book.shifts.size(); i++) {
            Shift a = book.shifts.get(i), b = copy.shifts.get(i);
            assertEquals(a.day, b.day);
            assertEquals(a.start, b.start);
            assertEquals(a.end, b.end);
            assertEquals(a.breakMinutes, b.breakMinutes);
        }
    }

    @Test public void rejectsUnsupportedAndDamagedFiles() throws Exception {
        assertThrows(JSONException.class, () -> json.decode("not-json"));
        assertThrows(JSONException.class, () -> json.decode("{\"version\":2,\"shifts\":[]}"));
        assertThrows(JSONException.class, () -> json.decode("{\"version\":1}"));
        String valid = json.encode(empty.add(regular));
        assertThrows(JSONException.class, () -> json.decode(valid.replace(":60", ":1.5")));
        assertThrows(DateTimeParseException.class, () -> json.decode(valid.replace("2024-02-29", "2024-02-31")));
    }
}
