package com.snapfix.app;

import android.content.res.ColorStateList;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;

/** Shows the diagnosis and the step-by-step fix checklist. */
public class ResultActivity extends AppCompatActivity {

    private boolean[] checked;
    private TextView txtProgress;
    private LinearProgressIndicator stepsProgress;
    private boolean celebrated = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnNew).setOnClickListener(v -> finish());

        String json = FixStore.lastFix(this);
        FixResult r;
        try {
            r = FixResult.parse(json);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open the fix guide.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Photo
        File img = ImageUtils.savedImage(this);
        if (img.exists()) {
            ((ImageView) findViewById(R.id.resultImage)).setImageBitmap(BitmapFactory.decodeFile(img.getAbsolutePath()));
        }

        // Header
        ((TextView) findViewById(R.id.txtTitle)).setText(r.title);
        ((TextView) findViewById(R.id.txtCategory)).setText(r.category);
        TextView sev = findViewById(R.id.txtSeverity);
        int sevColor;
        switch (r.severity) {
            case "low": sevColor = R.color.sev_low; sev.setText("EASY FIX"); break;
            case "high": sevColor = R.color.sev_high; sev.setText("SERIOUS"); break;
            default: sevColor = R.color.sev_medium; sev.setText("MODERATE");
        }
        sev.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, sevColor)));
        if (!r.identified) {
            sev.setText("NOT SURE");
            sev.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_secondary)));
        }

        // Diagnosis
        ((TextView) findViewById(R.id.txtDiagnosis)).setText(r.diagnosis);
        ((TextView) findViewById(R.id.txtConfidence)).setText("AI confidence: " + r.confidence + "%");
        ((LinearProgressIndicator) findViewById(R.id.confidenceBar)).setProgressCompat(r.confidence, true);

        // Safety
        TextView safety = findViewById(R.id.txtSafety);
        if (!r.safetyWarning.trim().isEmpty()) {
            safety.setText("⚠️  " + r.safetyWarning);
            safety.setVisibility(View.VISIBLE);
        }

        // Tools
        ChipGroup tools = findViewById(R.id.toolsGroup);
        if (r.tools.isEmpty()) {
            findViewById(R.id.lblTools).setVisibility(View.GONE);
            tools.setVisibility(View.GONE);
        } else {
            for (String t : r.tools) {
                Chip c = new Chip(this);
                c.setText(t);
                c.setClickable(false);
                c.setChipBackgroundColorResource(R.color.brand_soft);
                c.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
                c.setChipStrokeWidth(0);
                tools.addView(c);
            }
        }

        // Checklist (Feature 2)
        txtProgress = findViewById(R.id.txtProgress);
        stepsProgress = findViewById(R.id.stepsProgress);
        checked = FixStore.checked(this, r.steps.size());
        celebrated = allDone();
        RecyclerView list = findViewById(R.id.stepsList);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(new StepAdapter(r.steps, checked, this::onStepChanged));
        if (r.steps.isEmpty()) {
            txtProgress.setVisibility(View.GONE);
            stepsProgress.setVisibility(View.GONE);
        }
        updateProgress(false);

        // Tip & pro
        setOptional(R.id.lblTip, R.id.txtTip, r.proTip);
        setOptional(R.id.lblPro, R.id.txtPro, r.callProfessional);
    }

    private void setOptional(int labelId, int textId, String value) {
        if (value == null || value.trim().isEmpty()) {
            findViewById(labelId).setVisibility(View.GONE);
            findViewById(textId).setVisibility(View.GONE);
        } else {
            ((TextView) findViewById(textId)).setText(value);
        }
    }

    private void onStepChanged() {
        FixStore.saveChecked(this, checked);
        updateProgress(true);
        if (allDone() && !celebrated) {
            celebrated = true;
            Snackbar.make(findViewById(android.R.id.content), "🎉 All steps done — nice work!", Snackbar.LENGTH_LONG).show();
        } else if (!allDone()) {
            celebrated = false;
        }
    }

    private boolean allDone() {
        if (checked.length == 0) return false;
        for (boolean b : checked) if (!b) return false;
        return true;
    }

    private void updateProgress(boolean animate) {
        int done = 0;
        for (boolean b : checked) if (b) done++;
        int total = checked.length;
        txtProgress.setText(done + " / " + total + " done");
        stepsProgress.setProgressCompat(total == 0 ? 0 : done * 100 / total, animate);
    }
}
