package ru.moismeny;

import android.util.AtomicFile;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.json.JSONException;

/** All calls are serialized by the activity. No shared-storage permission is needed. */
final class ShiftStore {
    private final AtomicFile file;
    private final LedgerJson json = new LedgerJson();

    ShiftStore(File directory) {
        file = new AtomicFile(new File(directory, "shifts.json"));
    }

    Ledger read() throws IOException, JSONException {
        try {
            return json.decode(new String(file.readFully(), StandardCharsets.UTF_8));
        } catch (FileNotFoundException missing) {
            if (file.getBaseFile().exists()) throw missing;
            return new Ledger(Collections.emptyList());
        }
    }

    void write(Ledger value) throws IOException, JSONException {
        byte[] data = json.encode(value).getBytes(StandardCharsets.UTF_8);
        FileOutputStream stream = file.startWrite();
        try {
            stream.write(data);
            file.finishWrite(stream);
        } catch (IOException | RuntimeException error) {
            file.failWrite(stream);
            throw error;
        }
    }
}
