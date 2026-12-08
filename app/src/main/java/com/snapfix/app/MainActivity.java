package com.snapfix.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Feature 1: snap a photo → AI identifies the problem. */
public class MainActivity extends AppCompatActivity {

    private ImageView imagePreview;
    private View placeholder, loadingView;
    private TextView loadingText;
    private TextInputEditText noteInput;
    private MaterialButton btnDiagnose, btnContinue;

    private Uri cameraUri, selectedUri;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private static final String[] LOADING_MSGS = {
            "Looking closely at your photo…",
            "Identifying the problem…",
            "Writing your fix guide…",
            "Almost there…"
    };
    private int loadingIndex = 0;
    private final Runnable loadingTicker = new Runnable() {
        @Override public void run() {
            loadingIndex = (loadingIndex + 1) % LOADING_MSGS.length;
            loadingText.setText(LOADING_MSGS[loadingIndex]);
            main.postDelayed(this, 2500);
        }
    };

    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (Boolean.TRUE.equals(ok)) setImage(cameraUri);
            });

    private final ActivityResultLauncher<String> pickImage =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) setImage(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        boolean light = getResources().getBoolean(R.bool.light_bars);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(light);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(light);

        imagePreview = findViewById(R.id.imagePreview);
        placeholder = findViewById(R.id.placeholder);
        loadingView = findViewById(R.id.loadingView);
        loadingText = findViewById(R.id.loadingText);
        noteInput = findViewById(R.id.noteInput);
        btnDiagnose = findViewById(R.id.btnDiagnose);
        btnContinue = findViewById(R.id.btnContinue);

        findViewById(R.id.btnCamera).setOnClickListener(v -> openCamera());
        findViewById(R.id.btnGallery).setOnClickListener(v -> pickImage.launch("image/*"));
        placeholder.setOnClickListener(v -> openCamera());
        findViewById(R.id.btnKey).setOnClickListener(v -> showKeyDialog());
        btnDiagnose.setOnClickListener(v -> diagnose());
        btnContinue.setOnClickListener(v -> startActivity(new Intent(this, ResultActivity.class)));

        if (savedInstanceState != null && savedInstanceState.getString("uri") != null) {
            setImage(Uri.parse(savedInstanceState.getString("uri")));
        }
        if (savedInstanceState != null && savedInstanceState.getString("camUri") != null) {
            cameraUri = Uri.parse(savedInstanceState.getString("camUri"));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        btnContinue.setVisibility(FixStore.lastFix(this) != null ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (selectedUri != null) out.putString("uri", selectedUri.toString());
        if (cameraUri != null) out.putString("camUri", cameraUri.toString());
    }

    private void openCamera() {
        try {
            File dir = new File(getCacheDir(), "images");
            if (!dir.exists()) dir.mkdirs();
            File photo = new File(dir, "snap_" + System.currentTimeMillis() + ".jpg");
            cameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
            takePicture.launch(cameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "No camera app found. Use Gallery instead.", Toast.LENGTH_LONG).show();
        }
    }

    private void setImage(Uri uri) {
        selectedUri = uri;
        imagePreview.setImageURI(null);
        imagePreview.setImageURI(uri);
        imagePreview.setVisibility(View.VISIBLE);
        placeholder.setVisibility(View.GONE);
        imagePreview.setOnClickListener(v -> openCamera());
        btnDiagnose.setEnabled(true);
    }

    private void diagnose() {
        if (selectedUri == null) return;
        String key = FixStore.apiKey(this);
        if (key == null || key.isEmpty()) {
            showKeyDialog();
            return;
        }
        String note = noteInput.getText() != null ? noteInput.getText().toString() : "";
        setLoading(true);

        executor.execute(() -> {
            try {
                String b64 = ImageUtils.prepare(this, selectedUri, 1024);
                String json = GeminiClient.diagnose(key, b64, note);
                FixStore.saveNewFix(this, json);
                main.post(() -> {
                    setLoading(false);
                    startActivity(new Intent(this, ResultActivity.class));
                });
            } catch (Exception e) {
                main.post(() -> {
                    setLoading(false);
                    showError(e);
                });
            }
        });
    }

    private void setLoading(boolean on) {
        loadingView.setVisibility(on ? View.VISIBLE : View.GONE);
        btnDiagnose.setEnabled(!on);
        main.removeCallbacks(loadingTicker);
        if (on) {
            loadingIndex = 0;
            loadingText.setText(LOADING_MSGS[0]);
            main.postDelayed(loadingTicker, 2500);
        }
    }

    private void showError(Exception e) {
        String msg = e.getMessage() != null ? e.getMessage() : e.toString();
        String title = "Couldn't diagnose";
        if (e instanceof java.net.UnknownHostException) {
            msg = "No internet connection. Check Wi-Fi or mobile data and try again.";
        } else if (e instanceof GeminiClient.ApiException) {
            int code = ((GeminiClient.ApiException) e).code;
            if (code == 400 && msg.toLowerCase().contains("api key")) {
                title = "API key problem";
                msg = "Your Gemini API key looks invalid. Tap the key icon to fix it.\n\n" + msg;
            } else if (code == 429) {
                title = "Free limit reached";
                msg = "You've hit the Gemini free-tier limit for now. Wait a minute and try again.\n\n" + msg;
            } else if (code == 503) {
                title = "AI is busy";
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("Retry", (d, w) -> diagnose())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showKeyDialog() {
        EditText input = new EditText(this);
        input.setHint("Paste key (starts with AIza…)");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        input.setText(FixStore.savedApiKey(this));
        FrameLayout box = new FrameLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Gemini API key")
                .setMessage("Get a free key at aistudio.google.com/apikey and paste it here. "
                        + "(Leave empty to use the key from local.properties.)")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    FixStore.saveApiKey(this, input.getText().toString());
                    Toast.makeText(this, "Key saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        main.removeCallbacks(loadingTicker);
        executor.shutdown();
    }
}
