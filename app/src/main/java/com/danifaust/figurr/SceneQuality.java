package com.danifaust.figurr;

import android.graphics.Bitmap;
import org.json.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** A bounded quality offset per scene, relative to the selected cut. */
final class SceneQuality {
    static final String FIELD = "sceneQuality";
    private static final int GRID = 24, MAX_SCENES = 12, MAX_OFFSET = 8;
    private static final int MIN_SCENE_MS = 650;

    static int requestedDuration(JSONObject settings) {
        return (int) Math.min(9990, Math.round(settings.optDouble("duration", 5) * 1000));
    }

    static JSONArray activeChanges(JSONObject settings) {
        if (settings == null) return null;
        JSONObject plan = settings.optJSONObject(FIELD);
        if (plan == null || plan.optInt("startMs", -1) != MediaPlan.startMs(settings)
                || plan.optInt("durationMs", -1) != requestedDuration(settings)) return null;
        return plan.optJSONArray("changes");
    }

    static String key(JSONObject settings) {
        JSONArray changes = activeChanges(settings);
        return changes == null ? "" : changes.toString();
    }

    static void validate(JSONObject settings) throws Exception {
        if (!settings.has(FIELD)) return;
        JSONObject plan = settings.getJSONObject(FIELD);
        int start = plan.getInt("startMs"), duration = plan.getInt("durationMs");
        JSONArray changes = plan.getJSONArray("changes");
        if (start < 0 || duration < 500 || duration > 9990
                || changes.length() < 2 || changes.length() > MAX_SCENES) throw invalidPlan();
        int previous = -1;
        for (int i = 0; i < changes.length(); i++) {
            JSONArray change = changes.getJSONArray(i);
            if (change.length() != 2) throw invalidPlan();
            int at = change.getInt(0), offset = change.getInt(1);
            if (at <= previous || at >= duration || i == 0 && at != 0
                    || offset < -MAX_OFFSET || offset > MAX_OFFSET) throw invalidPlan();
            previous = at;
        }
    }

    private static IOException invalidPlan() {
        return new IOException(UiText.t("O ajuste de qualidade por cena é inválido."));
    }

    static final class Encoder {
        private final JSONArray changes;
        private final int base;

        Encoder(JSONObject settings) {
            changes = activeChanges(settings);
            base = settings.optInt("imageQuality", 50);
        }

        int qualityAt(int elapsedMs) {
            if (changes == null) return base;
            for (int i = changes.length() - 1; i >= 0; i--) {
                JSONArray change = changes.optJSONArray(i);
                if (change != null && elapsedMs >= change.optInt(0)) {
                    return Math.max(20, Math.min(90, base + change.optInt(1)));
                }
            }
            return base;
        }

        void frame(long handle, Bitmap bitmap, int timestamp, int elapsedMs) throws IOException {
            int quality = qualityAt(elapsedMs);
            if (quality == base) NativeMedia.frame(handle, bitmap, timestamp);
            else NativeMedia.frameAtQuality(handle, bitmap, timestamp, quality);
        }
    }

    private static final class Scene {
        final int start;
        double detail, motion;
        int samples, motionSamples;

        Scene(int start) { this.start = start; }

        double priority() {
            return detail / Math.max(1, samples) - .38 * motion / Math.max(1, motionSamples);
        }

        void merge(Scene tail) {
            detail += tail.detail;
            motion += tail.motion;
            samples += tail.samples;
            motionSamples += tail.motionSamples;
        }
    }

    /** Finds coarse scene boundaries and gives relatively more quality to detailed, slower scenes. */
    static final class Detector {
        private final List<Scene> scenes = new ArrayList<>();
        private final int[] pixels = new int[GRID * GRID];
        private int[] previous;
        private Scene scene = new Scene(0);

        Detector() { scenes.add(scene); }

        void observe(Bitmap frame, int elapsedMs, int durationMs) {
            Bitmap small = Bitmap.createScaledBitmap(frame, GRID, GRID, true);
            try { small.getPixels(pixels, 0, GRID, 0, 0, GRID, GRID); }
            finally { if (small != frame) small.recycle(); }

            int[] luma = new int[pixels.length];
            int[] histogram = new int[16];
            int[] lastHistogram = new int[16];
            double motion = 0, detail = 0;
            int visible = 0;
            for (int y = 0, i = 0; y < GRID; y++) for (int x = 0; x < GRID; x++, i++) {
                int argb = pixels[i], alpha = argb >>> 24;
                int gray = (54 * ((argb >> 16) & 255) + 183 * ((argb >> 8) & 255) + 19 * (argb & 255)) >> 8;
                int value = gray * alpha / 255;
                luma[i] = value;
                histogram[value >> 4]++;
                if (previous != null) {
                    motion += Math.abs(value - previous[i]);
                    lastHistogram[previous[i] >> 4]++;
                }
                if (alpha < 32) continue;
                visible++;
                if (x > 0) detail += Math.abs(value - luma[i - 1]);
                if (y > 0) detail += Math.abs(value - luma[i - GRID]);
            }
            motion /= luma.length;
            int histogramDistance = 0;
            for (int i = 0; i < histogram.length; i++) histogramDistance += Math.abs(histogram[i] - lastHistogram[i]);
            boolean cut = previous != null && motion >= 29
                    && (motion >= 57 || histogramDistance > luma.length * .40)
                    && elapsedMs - scene.start >= MIN_SCENE_MS && durationMs - elapsedMs >= MIN_SCENE_MS
                    && scenes.size() < MAX_SCENES;
            if (cut) {
                scene = new Scene(elapsedMs);
                scenes.add(scene);
            } else if (previous != null) {
                scene.motion += motion;
                scene.motionSamples++;
            }
            scene.detail += detail / Math.max(1, 2 * visible);
            scene.samples++;
            previous = luma;
        }

        JSONObject plan(JSONObject settings, int durationMs) throws JSONException {
            if (scenes.size() < 2) return null;
            Scene last = scenes.get(scenes.size() - 1);
            if (last.samples < 2) {
                scenes.remove(scenes.size() - 1);
                scenes.get(scenes.size() - 1).merge(last);
            }
            if (scenes.size() < 2) return null;
            double average = 0;
            for (int i = 0; i < scenes.size(); i++) {
                Scene value = scenes.get(i);
                int end = i + 1 == scenes.size() ? durationMs : scenes.get(i + 1).start;
                average += value.priority() * (end - value.start) / durationMs;
            }
            JSONArray changes = new JSONArray();
            int lastOffset = Integer.MIN_VALUE;
            for (Scene value : scenes) {
                int offset = (int) Math.round((value.priority() - average) * 1.25);
                offset = Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, offset));
                if (offset == lastOffset) continue;
                changes.put(new JSONArray().put(value.start).put(offset));
                lastOffset = offset;
            }
            if (changes.length() < 2) return null;
            return new JSONObject().put("startMs", MediaPlan.startMs(settings))
                    .put("durationMs", requestedDuration(settings)).put("changes", changes);
        }
    }
}
