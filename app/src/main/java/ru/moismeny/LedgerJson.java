package ru.moismeny;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Only data, never derived monthly totals, is written to disk. */
public final class LedgerJson {
    public String encode(Ledger ledger) throws JSONException {
        JSONArray rows = new JSONArray();
        for (Shift s : ledger.shifts) {
            rows.put(new JSONObject().put("day", s.day.toString())
                .put("start", s.start.toString()).put("end", s.end.toString())
                .put("breakMinutes", s.breakMinutes));
        }
        return new JSONObject().put("version", 1).put("shifts", rows).toString();
    }

    public Ledger decode(String text) throws JSONException {
        JSONObject data = new JSONObject(text);
        if (!Integer.valueOf(1).equals(data.get("version")))
            throw new JSONException("Неподдерживаемая версия данных.");
        JSONArray rows = data.getJSONArray("shifts");
        List<Shift> entries = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            Object rest = row.get("breakMinutes");
            if (!(rest instanceof Integer)) throw new JSONException("Недопустимый перерыв.");
            entries.add(new Shift(LocalDate.parse(row.getString("day")),
                LocalTime.parse(row.getString("start")), LocalTime.parse(row.getString("end")),
                (Integer) rest));
        }
        return new Ledger(entries);
    }
}
