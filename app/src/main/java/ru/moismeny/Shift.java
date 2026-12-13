package ru.moismeny;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** One completed shift in local wall time, with minute precision. */
public final class Shift {
    public final LocalDate day;
    public final LocalTime start;
    public final LocalTime end;
    public final int breakMinutes;

    public Shift(LocalDate day, LocalTime start, LocalTime end, int breakMinutes) {
        this.day = Objects.requireNonNull(day);
        this.start = Objects.requireNonNull(start);
        this.end = Objects.requireNonNull(end);
        this.breakMinutes = breakMinutes;
        if (day.getYear() < 1900 || day.getYear() > 2100)
            throw new IllegalArgumentException("Выберите дату с 1900 по 2100 год.");
        if (!start.equals(start.truncatedTo(ChronoUnit.MINUTES))
                || !end.equals(end.truncatedTo(ChronoUnit.MINUTES)))
            throw new IllegalArgumentException("Укажите время без секунд.");
        if (start.equals(end))
            throw new IllegalArgumentException("Начало и конец смены должны отличаться.");
        if (breakMinutes < 0 || minutes() <= 0)
            throw new IllegalArgumentException("Перерыв должен быть короче смены и не меньше нуля.");
    }

    public boolean overnight() { return end.isBefore(start); }

    public LocalDateTime startsAt() { return day.atTime(start); }

    public LocalDateTime endsAt() {
        return (overnight() ? day.plusDays(1) : day).atTime(end);
    }

    public int minutes() {
        return (int) ChronoUnit.MINUTES.between(startsAt(), endsAt()) - breakMinutes;
    }

    public boolean overlaps(Shift other) {
        // Adjacent intervals [start, end) do not conflict.
        return startsAt().isBefore(other.endsAt()) && other.startsAt().isBefore(endsAt());
    }
}
