package com.snapfix.app;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** The diagnosis + fix guide returned by Gemini, parsed from JSON. */
public class FixResult {

    public static class Step {
        public final String title;
        public final String detail;
        Step(String title, String detail) { this.title = title; this.detail = detail; }
    }

    public boolean identified;
    public String title;
    public String category;
    public String diagnosis;
    public String severity;        // low | medium | high
    public int confidence;         // 0-100
    public String safetyWarning;
    public List<String> tools = new ArrayList<>();
    public List<Step> steps = new ArrayList<>();
    public String proTip;
    public String callProfessional;

    public static FixResult parse(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        FixResult r = new FixResult();
        r.identified = o.optBoolean("identified", true);
        r.title = o.optString("problem_title", "Unknown problem");
        r.category = o.optString("category", "General");
        r.diagnosis = o.optString("diagnosis", "");
        r.severity = o.optString("severity", "medium").toLowerCase();
        r.confidence = Math.max(0, Math.min(100, o.optInt("confidence", 70)));
        r.safetyWarning = o.optString("safety_warning", "");
        r.proTip = o.optString("pro_tip", "");
        r.callProfessional = o.optString("call_professional_if", "");

        JSONArray tools = o.optJSONArray("tools_needed");
        if (tools != null) {
            for (int i = 0; i < tools.length(); i++) {
                String t = tools.optString(i, "").trim();
                if (!t.isEmpty()) r.tools.add(t);
            }
        }
        JSONArray steps = o.optJSONArray("steps");
        if (steps != null) {
            for (int i = 0; i < steps.length(); i++) {
                JSONObject s = steps.optJSONObject(i);
                if (s != null) r.steps.add(new Step(s.optString("title", "Step " + (i + 1)), s.optString("detail", "")));
            }
        }
        return r;
    }
}
