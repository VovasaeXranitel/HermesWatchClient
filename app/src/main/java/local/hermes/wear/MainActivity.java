package local.hermes.wear;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_VOICE = 7001;
    private static final int REQUEST_AUDIO_PERMISSION = 7002;
    private static final String PREFS = "hermes_watch";
    private static final String LAN_FALLBACK_URL = "http://192.168.137.1:18764";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ArrayList<JSONObject> history = new ArrayList<>();

    private LinearLayout content;
    private ScrollView scroll;
    private TextView status;
    private EditText input;
    private String baseUrl = BuildConfig.DEFAULT_HERMES_URL;
    private String token = BuildConfig.DEFAULT_HERMES_TOKEN;
    private String model = BuildConfig.DEFAULT_HERMES_MODEL;

    private final int bg = Color.rgb(7, 17, 15);
    private final int panel = Color.rgb(18, 34, 30);
    private final int panelStrong = Color.rgb(28, 48, 42);
    private final int text = Color.rgb(246, 241, 223);
    private final int muted = Color.rgb(174, 185, 170);
    private final int gold = Color.rgb(231, 185, 73);
    private final int mint = Color.rgb(126, 217, 184);
    private final int red = Color.rgb(255, 105, 125);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadSettings();
        applyIntentConfig(getIntent());
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        setContentView(buildUi());
        showHome();
        checkStatus();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        applyIntentConfig(intent);
        saveSettings();
        showHome();
        checkStatus();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_VOICE || resultCode != RESULT_OK || data == null) return;
        ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (results == null || results.isEmpty()) return;
        sendPrompt(results.get(0));
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setPadding(dp(10), dp(8), dp(10), dp(8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
                int bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                view.setPadding(dp(10), Math.max(dp(8), top + dp(2)), dp(10), Math.max(dp(8), bottom + dp(2)));
                return insets;
            });
        }

        TextView title = new TextView(this);
        title.setText("Hermes");
        title.setTextColor(text);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        status = new TextView(this);
        status.setTextColor(muted);
        status.setTextSize(10);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(1), 0, dp(3));
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(8));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        return root;
    }

    private void showHome() {
        clear();
        addAssistantHero("Чем помочь?", "Голосом или текстом.");
        addButton("Говорить", this::startVoiceInput, gold);
        addCompactActions();
        addPromptChip("Что сейчас происходит?");
        addPromptChip("Покажи активные задачи");
        addPromptChip("Проверь рабочую среду");
    }

    private void showTextInput() {
        clear();
        addAssistantHero("Напиши Hermes", "Короткий запрос удобнее читать на часах.");
        input = new EditText(this);
        input.setTextColor(text);
        input.setHintTextColor(muted);
        input.setHint("Задача для Hermes");
        input.setSingleLine(false);
        input.setMinLines(2);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setBackground(rounded(panelStrong, dp(18), Color.rgb(55, 75, 68)));
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        content.addView(input, new LinearLayout.LayoutParams(-1, -2));
        space(10);
        addButton("Отправить Hermes", () -> sendPrompt(input.getText().toString()), gold);
        addButton("Назад", this::showHome, panelStrong);
    }

    private void showSettings() {
        clear();
        addCard("Подключение", "Клиент универсальный: укажи публичный URL Hermes и bearer token своего сервера.", mint);
        EditText url = field("URL Hermes", baseUrl, false);
        EditText tokenField = field("Bearer token", token, true);
        EditText modelField = field("Модель", model, false);
        addButton("Сохранить", () -> {
            baseUrl = normalizeUrl(url.getText().toString());
            token = tokenField.getText().toString().trim();
            model = modelField.getText().toString().trim();
            if (model.isEmpty()) model = "gpt-5.4";
            saveSettings();
            showHome();
            checkStatus();
        }, gold);
        addButton("Назад", this::showHome, panelStrong);
    }

    private EditText field(String hint, String value, boolean password) {
        TextView label = label(hint);
        content.addView(label);
        EditText edit = new EditText(this);
        edit.setText(value == null ? "" : value);
        edit.setTextColor(text);
        edit.setHintTextColor(muted);
        edit.setSingleLine(true);
        edit.setTextSize(13);
        edit.setInputType(password ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        edit.setBackground(rounded(panelStrong, dp(16), Color.rgb(55, 75, 68)));
        edit.setPadding(dp(10), dp(8), dp(10), dp(8));
        content.addView(edit, new LinearLayout.LayoutParams(-1, -2));
        space(8);
        return edit;
    }

    private void loadSessions() {
        if (!hasConfig()) {
            showSettings();
            return;
        }
        setStatus("загружаю сессии", gold);
        io.execute(() -> {
            try {
                JSONObject json = new JSONObject(request("GET", endpoint("/mobile/sessions?limit=5"), null));
                JSONArray sessions = json.optJSONArray("sessions");
                main.post(() -> {
                    clear();
                    addCard("Последние сессии", sessions == null || sessions.length() == 0 ? "Сессии не найдены." : "Короткий список последних диалогов Hermes.", mint);
                    if (sessions != null) {
                        for (int i = 0; i < sessions.length(); i++) {
                            JSONObject item = sessions.optJSONObject(i);
                            if (item == null) continue;
                            addCard(item.optString("title", "Сессия"), item.optString("source", "") + " · " + item.optInt("messageCount", 0) + " сообщений", panelStrong);
                        }
                    }
                    addButton("Назад", this::showHome, panelStrong);
                    setStatus("онлайн", mint);
                });
            } catch (Exception e) {
                main.post(() -> showError("Сессии недоступны", e.getMessage()));
            }
        });
    }

    private void startVoiceInput() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_AUDIO_PERMISSION);
            return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажи задачу для Hermes");
        try {
            startActivityForResult(intent, REQUEST_VOICE);
        } catch (ActivityNotFoundException e) {
            showTextInput();
            setStatus("голосовой ввод недоступен", red);
        }
    }

    private void sendPrompt(String prompt) {
        String textValue = prompt == null ? "" : prompt.trim();
        if (textValue.isEmpty()) return;
        if (!hasConfig()) {
            showSettings();
            return;
        }
        clear();
        addConversationHeader("Думаю");
        addMessage("Вы", textValue, true);
        addMessage("Hermes", "Обрабатываю запрос через " + model + ".", false);
        setStatus("отправляю", gold);

        io.execute(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("model", model);
                JSONArray messages = new JSONArray();
                messages.put(new JSONObject()
                        .put("role", "system")
                        .put("content", "Ты Hermes Agent. Пользователь пишет с часов, отвечай кратко и сразу по делу. Если задача требует длительной работы, запусти её и верни короткий статус."));
                messages.put(new JSONObject().put("role", "user").put("content", textValue));
                payload.put("messages", messages);
                payload.put("stream", false);

                JSONObject response = new JSONObject(request("POST", endpoint("/v1/chat/completions"), payload.toString()));
                String answer = response.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .optString("content", response.toString());
                main.post(() -> {
                    clear();
                    addConversationHeader("Ответ");
                    addMessage("Вы", textValue, true);
                    addMessage("Hermes", answer, false);
                    addButton("Спросить ещё", this::startVoiceInput, gold);
                    addButton("Домой", this::showHome, panelStrong);
                    setStatus("онлайн", mint);
                });
            } catch (Exception e) {
                main.post(() -> showError("Ошибка отправки", e.getMessage()));
            }
        });
    }

    private void checkStatus() {
        if (!hasConfig()) {
            setStatus("нужно подключение", gold);
            return;
        }
        setStatus("проверяю", gold);
        io.execute(() -> {
            try {
                JSONObject json = new JSONObject(request("GET", endpoint("/mobile/status"), null));
                String hermes = json.optJSONObject("hermes") == null
                        ? "ok"
                        : json.optJSONObject("hermes").optJSONObject("health").optString("status", "ok");
                main.post(() -> setStatus("Hermes: " + hermes, mint));
            } catch (Exception e) {
                main.post(() -> setStatus("нет связи", red));
            }
        });
    }

    private void showError(String title, String message) {
        clear();
        addCard(title, message == null ? "Неизвестная ошибка" : message, red);
        addButton("Подключение", this::showSettings, panelStrong);
        addButton("Домой", this::showHome, panelStrong);
        setStatus("ошибка", red);
    }

    private void addQuick(String prompt) {
        addButton(prompt, () -> sendPrompt(prompt), panelStrong);
    }

    private void addAssistantHero(String headline, String subline) {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(4), dp(4), dp(4), dp(8));

        TextView orb = new TextView(this);
        orb.setText("✦");
        orb.setTextSize(24);
        orb.setGravity(Gravity.CENTER);
        orb.setTextColor(Color.rgb(7, 17, 15));
        orb.setBackground(orbBackground());
        LinearLayout.LayoutParams orbParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        orbParams.setMargins(0, dp(1), 0, dp(6));
        hero.addView(orb, orbParams);

        TextView title = new TextView(this);
        title.setText(headline);
        title.setTextColor(text);
        title.setTextSize(18);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLineSpacing(dp(1), 0.96f);
        hero.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView subtitle = new TextView(this);
        subtitle.setText(subline);
        subtitle.setTextColor(muted);
        subtitle.setTextSize(12);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(dp(8), dp(3), dp(8), 0);
        hero.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));

        content.addView(hero, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addConversationHeader(String value) {
        TextView header = new TextView(this);
        header.setText(value);
        header.setTextColor(muted);
        header.setTextSize(12);
        header.setGravity(Gravity.CENTER);
        header.setPadding(0, dp(4), 0, dp(8));
        content.addView(header, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addCompactActions() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(4), 0, dp(4));
        addRowButton(row, "Текст", this::showTextInput);
        addRowButton(row, "Сессии", this::loadSessions);
        addRowButton(row, "⚙", this::showSettings);
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addRowButton(LinearLayout row, String label, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setTextSize(12);
        button.setTextColor(text);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(rounded(panelStrong, dp(18), Color.rgb(55, 75, 68)));
        button.setPadding(dp(2), dp(4), dp(2), dp(4));
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(42), 1);
        params.setMargins(dp(3), dp(3), dp(3), dp(3));
        row.addView(button, params);
    }

    private void addPromptChip(String prompt) {
        TextView chip = new TextView(this);
        chip.setText(prompt);
        chip.setTextColor(text);
        chip.setTextSize(13);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setBackground(rounded(Color.rgb(14, 27, 24), dp(18), Color.rgb(45, 66, 60)));
        chip.setPadding(dp(12), dp(9), dp(12), dp(9));
        chip.setOnClickListener(v -> sendPrompt(prompt));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(6), dp(5), dp(6), dp(5));
        content.addView(chip, params);
    }

    private void addButton(String textValue, Runnable action, int color) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(textValue);
        button.setTextSize(color == gold ? 15 : 13);
        button.setTextColor(color == gold ? Color.rgb(7, 17, 15) : text);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(color == gold ? primaryButtonBackground() : rounded(color, dp(22), Color.rgb(55, 75, 68)));
        button.setPadding(dp(8), dp(7), dp(8), dp(7));
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, color == gold ? dp(44) : dp(40));
        params.setMargins(dp(10), dp(3), dp(10), dp(3));
        content.addView(button, params);
    }

    private void addMessage(String sender, String body, boolean user) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(user ? Color.rgb(64, 52, 24) : panel, dp(20), user ? Color.rgb(101, 82, 34) : Color.rgb(46, 66, 60)));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(user ? dp(30) : dp(4), dp(7), user ? dp(4) : dp(30), dp(7));

        TextView heading = new TextView(this);
        heading.setText(sender);
        heading.setTextColor(user ? gold : mint);
        heading.setTextSize(12);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(heading);

        TextView textView = new TextView(this);
        textView.setText(body == null ? "" : body);
        textView.setTextColor(text);
        textView.setTextSize(13);
        textView.setLineSpacing(dp(2), 1.0f);
        textView.setPadding(0, dp(5), 0, 0);
        card.addView(textView);

        content.addView(card, params);
    }

    private void addCard(String title, String body, int accent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(panel, dp(20), Color.rgb(46, 66, 60)));
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(7), 0, dp(7));

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(accent);
        heading.setTextSize(14);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(heading);

        TextView textView = new TextView(this);
        textView.setText(body == null ? "" : body);
        textView.setTextColor(text);
        textView.setTextSize(13);
        textView.setLineSpacing(dp(2), 1.0f);
        textView.setPadding(0, dp(5), 0, 0);
        card.addView(textView);

        content.addView(card, params);
    }

    private TextView label(String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextColor(muted);
        label.setTextSize(12);
        label.setPadding(dp(4), dp(4), 0, dp(4));
        return label;
    }

    private GradientDrawable rounded(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radius);
        if (stroke != Color.TRANSPARENT) drawable.setStroke(1, stroke);
        return drawable;
    }

    private GradientDrawable orbBackground() {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(126, 217, 184), Color.rgb(231, 185, 73), Color.rgb(94, 119, 255)});
        drawable.setShape(GradientDrawable.OVAL);
        return drawable;
    }

    private GradientDrawable primaryButtonBackground() {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(231, 185, 73), Color.rgb(250, 225, 132)});
        drawable.setCornerRadius(dp(28));
        return drawable;
    }

    private void clear() {
        input = null;
        content.removeAllViews();
    }

    private void space(int dp) {
        View view = new View(this);
        content.addView(view, new LinearLayout.LayoutParams(1, dp(dp)));
    }

    private boolean hasConfig() {
        return !normalizeUrl(baseUrl).isEmpty() && token != null && !token.trim().isEmpty();
    }

    private String endpoint(String path) {
        return normalizeUrl(baseUrl) + path;
    }

    private String normalizeUrl(String value) {
        String result = value == null ? "" : value.trim();
        while (result.endsWith("/")) result = result.substring(0, result.length() - 1);
        return result;
    }

    private String request(String method, String urlText, String body) throws Exception {
        try {
            return requestOnce(method, urlText, body);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception firstError) {
            String fallbackUrl = fallbackEndpoint(urlText);
            if (fallbackUrl == null || fallbackUrl.equals(urlText)) {
                throw firstError;
            }
            try {
                String response = requestOnce(method, fallbackUrl, body);
                baseUrl = endpointRoot(fallbackUrl);
                saveSettings();
                return response;
            } catch (Exception secondError) {
                firstError.addSuppressed(secondError);
                throw firstError;
            }
        }
    }

    private String requestOnce(String method, String urlText, String body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(180_000);
        connection.setRequestProperty("Accept", "application/json");
        if (token != null && !token.trim().isEmpty()) {
            connection.setRequestProperty("Authorization", "Bearer " + token.trim());
        }
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(connection.getOutputStream(), StandardCharsets.UTF_8))) {
                writer.write(body);
            }
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        String response = readAll(stream);
        if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code + ": " + response);
        return response;
    }

    private String fallbackEndpoint(String urlText) {
        try {
            URL url = new URL(urlText);
            String path = url.getFile();
            String currentRoot = endpointRoot(urlText);
            String fallbackRoot = isLanUrl(currentRoot) ? normalizeUrl(BuildConfig.DEFAULT_HERMES_URL) : LAN_FALLBACK_URL;
            if (fallbackRoot.isEmpty() || fallbackRoot.equals(currentRoot)) {
                return null;
            }
            return fallbackRoot + path;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String endpointRoot(String urlText) {
        try {
            URL url = new URL(urlText);
            int port = url.getPort();
            return normalizeUrl(url.getProtocol() + "://" + url.getHost() + (port >= 0 ? ":" + port : ""));
        } catch (Exception ignored) {
            return "";
        }
    }

    private boolean isLanUrl(String value) {
        String lower = value == null ? "" : value.trim().toLowerCase(Locale.US);
        return lower.contains("192.168.137.1")
                || lower.startsWith("http://192.168.")
                || lower.startsWith("https://192.168.")
                || lower.startsWith("http://10.")
                || lower.startsWith("https://10.")
                || lower.startsWith("http://172.16.")
                || lower.startsWith("https://172.16.");
    }

    private String readAll(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (builder.length() > 0) builder.append('\n');
                builder.append(line);
            }
        }
        return builder.toString();
    }

    private void loadSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        baseUrl = prefs.getString("base_url", baseUrl);
        token = prefs.getString("token", token);
        model = prefs.getString("model", model);
    }

    private void saveSettings() {
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putString("base_url", normalizeUrl(baseUrl))
                .putString("token", token == null ? "" : token.trim())
                .putString("model", model == null || model.trim().isEmpty() ? "gpt-5.4" : model.trim())
                .apply();
    }

    private void applyIntentConfig(Intent intent) {
        if (intent == null) return;
        String nextUrl = intent.getStringExtra("base_url");
        String nextToken = intent.getStringExtra("token");
        String nextModel = intent.getStringExtra("model");
        boolean changed = false;
        if (nextUrl != null && !nextUrl.trim().isEmpty()) {
            baseUrl = normalizeUrl(nextUrl);
            changed = true;
        }
        if (nextToken != null && !nextToken.trim().isEmpty()) {
            token = nextToken.trim();
            changed = true;
        }
        if (nextModel != null && !nextModel.trim().isEmpty()) {
            model = nextModel.trim();
            changed = true;
        }
        if (changed) saveSettings();
    }

    private void setStatus(String value, int color) {
        main.post(() -> {
            status.setText(value);
            status.setTextColor(color);
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
