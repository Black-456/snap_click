package com.snapfix.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Talks to the Google Gemini API (generateContent) with an image + prompt.
 * Tries several models in order, so if one is busy, retired or out of quota the next is used.
 */
public class GeminiClient {

    // Change the order here if you want a different default model.
    private static final String[] MODELS = {
            "gemini-3.5-flash-lite",
            "gemini-3.1-flash-lite",
            "gemini-3.8-flash",
            "gemini-3.7-flash",
            "gemini-3.6-flash"
    };

    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private static final OkHttpClient http = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

    private static final String PROMPT =
            "You are SnapFix, a friendly expert repair technician, gardener and IT helper.\n" +
                    "Look at the photo and identify what is broken, damaged, sick or wrong " +
                    "(plumbing, electrical, appliances, furniture, vehicles, plants, phones/computers, error screens, etc.).\n" +
                    "Then write a practical step-by-step fix guide a beginner can follow at home.\n\n" +
                    "Rules:\n" +
                    "- Be specific to what you actually see in the photo, not generic.\n" +
                    "- 4 to 8 steps. Each step: a short action title (max 8 words) and a clear detail (1-3 sentences).\n" +
                    "- Put any safety step (switch off power/water, unplug, wear gloves) FIRST.\n" +
                    "- If it involves gas, mains wiring inside walls, or structural damage, severity is high and say to call a professional.\n" +
                    "- If the photo does not show a fixable problem, set identified=false and explain in diagnosis what to photograph instead; steps can be empty.\n" +
                    "- Use simple English.\n\n" +
                    "Reply with ONLY this JSON object:\n" +
                    "{\"identified\": true, \"problem_title\": \"\", \"category\": \"Plumbing|Electrical|Appliance|Plant|Tech|Furniture|Vehicle|Other\", " +
                    "\"diagnosis\": \"2-3 sentences: what the problem is and its likely cause\", \"severity\": \"low|medium|high\", " +
                    "\"confidence\": 0-100, \"safety_warning\": \"empty string if none\", \"tools_needed\": [\"\"], " +
                    "\"steps\": [{\"title\": \"\", \"detail\": \"\"}], \"pro_tip\": \"\", \"call_professional_if\": \"\"}";

    /** Blocking call — run it on a background thread. Returns the JSON text of the fix guide. */
    public static String diagnose(String apiKey, String base64Jpeg, String userNote) throws Exception {
        String text = PROMPT;
        if (userNote != null && !userNote.trim().isEmpty()) {
            text += "\n\nExtra details from the user: " + userNote.trim();
        }

        JSONObject body = new JSONObject()
                .put("contents", new JSONArray().put(new JSONObject()
                        .put("parts", new JSONArray()
                                .put(new JSONObject().put("text", text))
                                .put(new JSONObject().put("inline_data", new JSONObject()
                                        .put("mime_type", "image/jpeg")
                                        .put("data", base64Jpeg))))))
                .put("generationConfig", new JSONObject()
                        .put("temperature", 0.4)
                        .put("responseMimeType", "application/json"));

        Exception last = null;
        for (int round = 0; round < 2; round++) {          // try all models twice
            for (String model : MODELS) {
                try {
                    return callModel(model, apiKey, body.toString());
                } catch (ApiException e) {
                    last = e;
                    // Bad key or bad request: switching models won't help
                    if (e.code == 400 || e.code == 401 || e.code == 403) throw e;
                } catch (IOException e) {
                    last = e;
                }
            }
            if (round == 0) Thread.sleep(4000);             // short wait before 2nd round
        }
        if (last instanceof ApiException) {
            int code = ((ApiException) last).code;
            if (code == 503 || code == 429) {
                throw new ApiException(503, "Google's AI servers are busy right now. Please wait a minute and tap Retry.");
            }
        }
        throw last != null ? last : new Exception("No model available");
    }

    private static String callModel(String model, String apiKey, String jsonBody) throws Exception {
        Request req = new Request.Builder()
                .url(BASE + model + ":generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .post(RequestBody.create(jsonBody, JSON))
                .build();

        try (Response res = http.newCall(req).execute()) {
            String raw = res.body() != null ? res.body().string() : "";
            if (!res.isSuccessful()) {
                String msg = "HTTP " + res.code();
                try {
                    msg = new JSONObject(raw).getJSONObject("error").optString("message", msg);
                } catch (Exception ignored) { }
                throw new ApiException(res.code(), msg);
            }

            JSONObject root = new JSONObject(raw);
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                throw new ApiException(500, "The AI returned no answer. Try a clearer photo.");
            }
            JSONArray parts = candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) sb.append(parts.getJSONObject(i).optString("text", ""));

            String out = sb.toString().trim()
                    .replaceAll("^```(json)?", "")
                    .replaceAll("```$", "")
                    .trim();
            FixResult.parse(out); // validate now so bad JSON triggers the next model
            return out;
        }
    }

    public static class ApiException extends Exception {
        public final int code;
        ApiException(int code, String message) { super(message); this.code = code; }
    }
}
