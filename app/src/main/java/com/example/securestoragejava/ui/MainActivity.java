package com.example.securestoragejava.ui;

/*
 * Auteur: Lemghili Mohammed Amine
 * Ecran principal du lab: preferences, token chiffre, fichiers, cache et export.
 */

import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SwitchCompat;

import com.example.securestoragejava.R;
import com.example.securestoragejava.cache.CacheStore;
import com.example.securestoragejava.external.ExternalAppFilesStore;
import com.example.securestoragejava.files.InternalTextStore;
import com.example.securestoragejava.files.StudentsJsonStore;
import com.example.securestoragejava.model.Student;
import com.example.securestoragejava.prefs.AppPrefs;
import com.example.securestoragejava.prefs.SecurePrefs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "SecureStorageJava";
    private final List<String> langs = Arrays.asList("fr", "en", "ar");

    private EditText etName;
    private EditText etToken;
    private Spinner spLang;
    private SwitchCompat swDark;
    private TextView tvResult;
    private boolean syncingUi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyTheme(AppPrefs.load(this).theme);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etName = findViewById(R.id.etName);
        etToken = findViewById(R.id.etToken);
        spLang = findViewById(R.id.spLang);
        swDark = findViewById(R.id.swDark);
        tvResult = findViewById(R.id.tvResult);

        setupLangSpinner();

        Button btnSavePrefs = findViewById(R.id.btnSavePrefs);
        Button btnLoadPrefs = findViewById(R.id.btnLoadPrefs);
        Button btnSaveJson = findViewById(R.id.btnSaveJson);
        Button btnLoadJson = findViewById(R.id.btnLoadJson);
        Button btnExportExternal = findViewById(R.id.btnExportExternal);
        Button btnClear = findViewById(R.id.btnClear);

        btnSavePrefs.setOnClickListener(v -> savePrefs());
        btnLoadPrefs.setOnClickListener(v -> loadPrefsToUi());
        btnSaveJson.setOnClickListener(v -> saveJsonFile());
        btnLoadJson.setOnClickListener(v -> loadJsonFile());
        btnExportExternal.setOnClickListener(v -> exportExternalFile());
        btnClear.setOnClickListener(v -> clearAll());
        swDark.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (syncingUi) return;
            saveThemeFromSwitch(isChecked);
        });

        loadPrefsToUi();
    }

    private void setupLangSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                langs
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spLang.setAdapter(adapter);
    }

    private void saveThemeFromSwitch(boolean isDark) {
        String name = etName.getText().toString().trim();
        String lang = langs.get(Math.max(0, spLang.getSelectedItemPosition()));
        String theme = isDark ? "dark" : "light";

        AppPrefs.save(this, name, lang, theme, false);
        tvResult.setText("Thème appliqué : " + theme);
        Log.d(TAG, "Theme applique: " + theme);
        applyTheme(theme);
    }

    private void applyTheme(String theme) {
        int mode;
        if ("dark".equals(theme)) {
            mode = AppCompatDelegate.MODE_NIGHT_YES;
        } else if ("light".equals(theme)) {
            mode = AppCompatDelegate.MODE_NIGHT_NO;
        } else {
            mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    private void savePrefs() {
        String name = etName.getText().toString().trim();
        String lang = langs.get(Math.max(0, spLang.getSelectedItemPosition()));
        String theme = swDark.isChecked() ? "dark" : "light";

        boolean ok = AppPrefs.save(this, name, lang, theme, false);

        String token = etToken.getText().toString();
        if (!token.trim().isEmpty()) {
            try {
                SecurePrefs.saveToken(this, token);
            } catch (Exception e) {
                tvResult.setText("Erreur chiffrement token.");
                Log.e(TAG, "Erreur chiffrement token", e);
                return;
            }
        }

        Log.d(TAG, "Prefs sauvegardees ok=" + ok + ", name=" + name + ", lang=" + lang + ", theme=" + theme);

        try {
            CacheStore.write(this, "last_ui.txt", "name=" + name + ", lang=" + lang + ", theme=" + theme);
        } catch (Exception ignored) {
        }

        tvResult.setText(
                "Sauvegarde prefs terminée.\n" +
                        "name=" + name + "\n" +
                        "lang=" + lang + "\n" +
                        "theme=" + theme + "\n" +
                        "token: stocké chiffré si non vide (non affiché)."
        );
        applyTheme(theme);
    }

    private void loadPrefsToUi() {
        AppPrefs.Triple triple = AppPrefs.load(this);

        syncingUi = true;
        etName.setText(triple.name);
        swDark.setChecked("dark".equals(triple.theme));

        int idx = langs.indexOf(triple.lang);
        spLang.setSelection(idx >= 0 ? idx : 0);
        syncingUi = false;

        int tokenLen = 0;
        boolean hasToken = false;
        try {
            String token = SecurePrefs.loadToken(this);
            tokenLen = token == null ? 0 : token.length();
            hasToken = SecurePrefs.hasValidToken(this);
        } catch (Exception ignored) {
        }

        tvResult.setText(
                "Chargement prefs terminé.\n" +
                        "name=" + triple.name + "\n" +
                        "lang=" + triple.lang + "\n" +
                        "theme=" + triple.theme + "\n" +
                        "tokenLength=" + tokenLen + "\n" +
                        "tokenStatus=" + (hasToken ? "présent et non expiré" : "absent ou expiré")
        );

        Log.d(TAG, "Prefs chargees name=" + triple.name + ", lang=" + triple.lang + ", theme=" + triple.theme + ", tokenLength=" + tokenLen + ", tokenPresent=" + hasToken);
    }

    private void saveJsonFile() {
        String name = etName.getText().toString().trim();
        List<Student> students = new ArrayList<>(StudentsJsonStore.load(this));
        if (students.isEmpty()) {
            students.addAll(defaultStudents());
        }

        boolean added = false;
        if (!name.isEmpty() && !containsStudentName(students, name)) {
            students.add(new Student(nextStudentId(students), name, 20));
            added = true;
        }

        try {
            StudentsJsonStore.save(this, students);
            InternalTextStore.writeUtf8(this, "note.txt", "Sauvegarde JSON effectuée (UTF-8).");
        } catch (Exception e) {
            tvResult.setText("Erreur sauvegarde JSON.");
            Log.e(TAG, "Erreur sauvegarde JSON", e);
            return;
        }

        Log.d(TAG, "Fichiers internes ecrits: students.json, note.txt");
        tvResult.setText(
                "Sauvegarde fichier JSON terminée.\n" +
                        "students=" + students.size() + "\n" +
                        "nom saisi=" + (name.isEmpty() ? "(aucun)" : name) + "\n" +
                        "ajout=" + (added ? "oui" : "non")
        );
    }

    private List<Student> defaultStudents() {
        return Arrays.asList(
                new Student(1, "Amina", 20),
                new Student(2, "Omar", 21),
                new Student(3, "Sara", 19)
        );
    }

    private boolean containsStudentName(List<Student> students, String name) {
        for (Student student : students) {
            if (student.name.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private int nextStudentId(List<Student> students) {
        int maxId = 0;
        for (Student student : students) {
            if (student.id > maxId) {
                maxId = student.id;
            }
        }
        return maxId + 1;
    }

    private void loadJsonFile() {
        List<Student> students = StudentsJsonStore.load(this);

        String note;
        try {
            note = InternalTextStore.readUtf8(this, "note.txt");
        } catch (Exception e) {
            note = "(note.txt absent)";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Chargement fichier JSON terminé.\n");
        sb.append("note=").append(note).append("\n");
        sb.append("students=").append(students.size()).append("\n");
        for (Student s : students) {
            sb.append(" - id=").append(s.id)
                    .append(", name=").append(s.name)
                    .append(", age=").append(s.age)
                    .append("\n");
        }

        tvResult.setText(sb.toString());
        Log.d(TAG, "Fichier JSON charge: students=" + students.size());
    }

    private void exportExternalFile() {
        String content = "Export app-specific externe\n" +
                "Aucune permission runtime n'est nécessaire pour getExternalFilesDir().\n";

        try {
            String path = ExternalAppFilesStore.write(this, "export.txt", content);
            tvResult.setText(
                    "Export externe terminé.\n" +
                            "Chemin=" + (path == null ? "(stockage externe indisponible)" : path)
            );
            Log.d(TAG, "Export externe app-specific ecrit: " + (path == null ? "indisponible" : "ok"));
        } catch (Exception e) {
            tvResult.setText("Erreur export externe.");
            Log.e(TAG, "Erreur export externe", e);
        }
    }

    private void clearAll() {
        AppPrefs.clear(this);

        try {
            SecurePrefs.clear(this);
        } catch (Exception ignored) {
        }

        StudentsJsonStore.delete(this);
        InternalTextStore.delete(this, "note.txt");
        ExternalAppFilesStore.delete(this, "export.txt");

        int purged = CacheStore.purge(this);

        etName.setText("");
        etToken.setText("");
        syncingUi = true;
        swDark.setChecked(false);
        spLang.setSelection(0);
        syncingUi = false;
        applyTheme("light");

        tvResult.setText(
                "Nettoyage terminé.\n" +
                        "prefs: clear()\n" +
                        "secure_prefs: clear()\n" +
                        "students.json: delete\n" +
                        "note.txt: delete\n" +
                        "export.txt: delete\n" +
                        "cache purgé: " + purged + " fichier(s)"
        );

        Log.d(TAG, "Nettoyage termine (aucune donnee sensible loggee).");
    }
}
