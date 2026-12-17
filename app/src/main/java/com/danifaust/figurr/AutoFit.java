package com.danifaust.figurr;

import android.graphics.Bitmap;
import android.os.SystemClock;
import org.json.*;
import java.io.*;
import java.util.*;

/** Samples fixed and scene-based quality profiles, then verifies the complete incrementally fitted WebP. */
final class AutoFit {
    private static final int LIMIT = Rules.ANIMATED_IMAGE_LIMIT_BYTES;
    private static final int SAMPLE_TARGET = LIMIT * 96 / 100;
    private final PackStore store;
    private final FitCache cache;

    AutoFit(PackStore store, FitCache cache) {
        this.store = store;
        this.cache = cache;
    }

    private static final class Candidate {
        final JSONObject options;
        final long predicted;
        final double score;

        Candidate(JSONObject options, long predicted, double score) {
            this.options = options;
            this.predicted = predicted;
            this.score = score;
        }

        boolean adaptive() { return SceneQuality.activeChanges(options) != null; }
    }

    private static final class Verified {
        final JSONObject options;
        final byte[] bytes;

        Verified(JSONObject options, byte[] bytes) {
            this.options = options;
            this.bytes = bytes;
        }
    }

    private static final class Samples implements AutoCloseable {
        final int duration, frames, length;
        final int[] starts;
        final Map<Integer, Bitmap> images = new HashMap<>();
        JSONObject scenePlan;

        Samples(int duration, int fps) {
            this.duration = duration;
            frames = Math.max(2, (int) Math.ceil(duration * fps / 1000.0));
            length = Math.min(4, frames);
            starts = SizeProbe.starts(frames, length, frames <= length ? 1 : 3);
        }

        int at(int index) { return (int) Math.round(index * duration / (double) frames); }

        @Override public void close() {
            for (Bitmap bitmap : images.values()) bitmap.recycle();
        }
    }

    JSONObject fit(JSONObject item, JSONObject settings, MediaEngine.Progress progress) throws Exception {
        return fit(item, settings, progress, 0);
    }

    JSONObject fit(JSONObject item, JSONObject settings, MediaEngine.Progress progress, long measuredBytes) throws Exception {
        MediaEngine.checkSettings(settings);
        JSONObject info = item.getJSONObject("info");
        if (info.optString("kind").equals("image")) throw new IOException(UiText.t("O ajuste automático é para animações."));
        int start = MediaPlan.startMs(settings), duration = MediaPlan.durationMs(item, settings);
        if (duration < 500) throw new IOException(UiText.t("Escolha pelo menos meio segundo."));

        long began = SystemClock.elapsedRealtime();
        int requestedFps = settings.optInt("fps", 12);
        JSONArray trials = new JSONArray();
        MediaEngine engine = new MediaEngine(store);
        try (Samples samples = new Samples(duration, requestedFps)) {
            collect(item, settings, progress, info, start, samples);
            List<Candidate> candidates = profiles(settings, progress, samples, trials, measuredBytes);
            Verified best = verify(item, settings, progress, engine, requestedFps, samples, candidates, trials);
            progress.checkCancelled();
            String key = cache.put(item.getString("source"), best.options, best.bytes);
            return new JSONObject().put("settings", best.options).put("bytes", best.bytes.length)
                    .put("preview", key).put("elapsedMs", SystemClock.elapsedRealtime() - began)
                    .put("sceneProfilesCompared", samples.scenePlan != null).put("trials", trials);
        }
    }

    private void collect(JSONObject item, JSONObject settings, MediaEngine.Progress progress,
                         JSONObject info, int start, Samples samples) throws Exception {
        Set<Integer> references = new HashSet<>();
        for (int window : samples.starts) {
            for (int i = 0; i < samples.length; i++) references.add(samples.at(window + i));
        }
        TreeSet<Integer> timeline = new TreeSet<>(references);
        for (int timestamp = 0; timestamp < samples.duration; timestamp += 400) timeline.add(timestamp);

        String name = item.getString("originalName");
        File file = store.source(item.getString("source"));
        JSONObject original = new JSONObject(settings.toString()).put("detailSize", 512);
        SceneQuality.Detector detector = new SceneQuality.Detector();
        progress.update(UiText.t("Analisando as cenas para manter a taxa de quadros…"));
        try (Composition composition = new MediaEngine(store).composition(file, name, info, original, false);
             MediaEngine.FrameSource source = new MediaEngine.FrameSource(file, name, info, start, samples.duration, progress)) {
            for (int timestamp : timeline) {
                progress.checkCancelled();
                Bitmap frame = MediaEngine.renderFrame(source, original, composition, start, timestamp);
                try {
                    detector.observe(frame, timestamp, samples.duration);
                    if (references.contains(timestamp)) {
                        samples.images.put(timestamp, frame);
                        frame = null;
                    }
                } finally {
                    if (frame != null) frame.recycle();
                }
            }
        }
        samples.scenePlan = detector.plan(settings, samples.duration);
    }

    private List<Candidate> profiles(JSONObject settings, MediaEngine.Progress progress,
                                     Samples samples, JSONArray trials, long measuredBytes) throws Exception {
        List<Candidate> candidates = new ArrayList<>();
        int initial = settings.optInt("imageQuality", 50);
        double calibration = 1;
        for (int size : new int[]{512, 448, 384, 320, 256, 128}) {
            Candidate first = sample(profile(settings, size, initial, false, null), samples, progress, trials);
            if (size == 512 && measuredBytes > 0 && settings.optInt("detailSize", 512) == 512
                    && !settings.optBoolean("compact") && SceneQuality.activeChanges(settings) == null) {
                calibration = Math.max(.6, Math.min(1.5, measuredBytes / (double) Math.max(1, first.predicted)));
            }
            candidates.add(calibrated(first, calibration));
            int adjusted = Math.max(20, Math.min(90, (int) Math.round(
                    (initial + 10) * Math.pow(SAMPLE_TARGET / Math.max(1, first.predicted * calibration), 1.15) - 10)));
            if (adjusted != initial) {
                Candidate reduced = sample(profile(settings, size, adjusted, false, null), samples, progress, trials);
                candidates.add(calibrated(reduced, calibration));
                if (size >= 320 && adjusted > 20 && reduced.predicted * calibration > LIMIT) {
                    candidates.add(calibrated(sample(profile(settings, size, 20, false, null), samples, progress, trials), calibration));
                }
            }
            if (samples.scenePlan != null) {
                candidates.add(calibrated(sample(profile(settings, size, adjusted, false, samples.scenePlan), samples, progress, trials), calibration));
            }
            if (size == 512) {
                candidates.add(calibrated(sample(profile(settings, size, adjusted, true, null), samples, progress, trials), calibration));
            }
            if (size <= 320 && candidates.stream().filter(c -> c.predicted <= SAMPLE_TARGET).count() >= 2) break;
        }
        return candidates;
    }

    private static Candidate calibrated(Candidate candidate, double factor) {
        return new Candidate(candidate.options, Math.round(candidate.predicted * factor), candidate.score);
    }

    private static JSONObject profile(JSONObject settings, int detail, int quality, boolean compact, JSONObject scenePlan) throws JSONException {
        JSONObject options = new JSONObject(settings.toString()).put("detailSize", detail)
                .put("imageQuality", quality).put("compact", compact);
        if (scenePlan == null) options.remove(SceneQuality.FIELD);
        else options.put(SceneQuality.FIELD, scenePlan);
        return options;
    }

    private Candidate sample(JSONObject options, Samples samples, MediaEngine.Progress progress, JSONArray trials) throws Exception {
        int detail = options.getInt("detailSize"), quality = options.getInt("imageQuality");
        boolean adaptive = SceneQuality.activeChanges(options) != null, compact = options.optBoolean("compact");
        progress.checkCancelled();
        progress.update(adaptive ? UiText.t("Comparando qualidade fixa e por cena…") :
                UiText.t("Comparando detalhe ") + detail + UiText.t(" px · qualidade ") + quality + "…");
        SizeProbe.Window[] windows = new SizeProbe.Window[samples.starts.length];
        SceneQuality.Encoder sceneQuality = new SceneQuality.Encoder(options);
        double score = 0;
        int[] pixels = new int[512 * 512];
        for (int w = 0; w < windows.length; w++) {
            int window = samples.starts[w], from = samples.at(window);
            long handle = NativeMedia.beginConfigured(quality, compact);
            byte[] bytes;
            try {
                for (int i = 0; i < samples.length; i++) {
                    progress.checkCancelled();
                    int timestamp = samples.at(window + i);
                    Bitmap original = samples.images.get(timestamp), frame = MediaEngine.detailFrame(original, detail);
                    try { sceneQuality.frame(handle, frame, timestamp - from, timestamp); }
                    finally { if (frame != original) frame.recycle(); }
                }
                long done = handle;
                handle = 0;
                bytes = NativeMedia.finish(done, samples.at(window + samples.length) - from);
            } finally {
                if (handle != 0) NativeMedia.abandon(handle);
            }
            windows[w] = SizeProbe.inspect(bytes, samples.length);
            // Include a delta frame as well as the first image when comparing quality.
            for (int offset : new int[]{0, samples.length - 1}) {
                int timestamp = samples.at(window + offset);
                samples.images.get(timestamp).getPixels(pixels, 0, 512, 0, 0, 512, 512);
                score += QualityScore.compare(pixels, NativeMedia.webpFrame(bytes, timestamp - from)) / (2 * windows.length);
            }
        }
        long predicted = SizeProbe.predict(windows, samples.frames);
        trials.put(new JSONObject().put("detailSize", detail).put("quality", quality)
                .put("predicted", predicted).put("score", score).put("compact", compact).put("sceneQuality", adaptive));
        return new Candidate(options, predicted, score);
    }

    private Verified verify(JSONObject item, JSONObject settings, MediaEngine.Progress progress,
                            MediaEngine engine, int requestedFps, Samples samples, List<Candidate> candidates,
                            JSONArray trials) throws Exception {
        Set<Integer> rates = new LinkedHashSet<>(Arrays.asList(requestedFps,
                Math.max(1, requestedFps * 3 / 4), Math.max(1, requestedFps / 2), Math.max(1, requestedFps / 3), 1));
        for (int fps : rates) {
            // Finish verification at this rate, including a small full encode, before lowering FPS.
            double rateFactor = Math.pow(fps / (double) requestedFps, .85);
            // Samples can overestimate full animations with sustained motion. An optimistic
            // first budget is safe because every candidate is checked against the exact limit.
            long target = Math.round(LIMIT * 1.18);
            Set<Candidate> attempted = new HashSet<>();
            for (int attempt = 0; attempt < (fps == requestedFps ? 3 : 2); attempt++) {
                long budget = target;
                Candidate candidate = candidates.stream().filter(c -> !attempted.contains(c) && c.predicted * rateFactor <= budget)
                        .max(Comparator.<Candidate>comparingDouble(c -> c.score).thenComparingLong(c -> -c.predicted)).orElse(null);
                if (candidate == null) break;
                attempted.add(candidate);
                JSONObject options = new JSONObject(candidate.options.toString()).put("fps", fps);
                byte[] bytes = measure(item, options, progress, engine, trials);
                if (accepted(bytes, samples.duration)) {
                    Verified verified=compareModes(item, progress, engine, fps, samples, candidates, trials,
                            attempted, rateFactor, candidate, new Verified(options, bytes));
                    if(fps==requestedFps)verified=verifyOriginalDetail(item,settings,progress,engine,samples,trials,attempted,verified);
                    return verified;
                }
                if (bytes.length > LIMIT) target = Math.min(target, Math.round(candidate.predicted * rateFactor * SAMPLE_TARGET / bytes.length));
            }
            for (int detail : fps == requestedFps ? new int[]{320, 256, 128} : new int[]{128}) {
                JSONObject small = profile(settings, detail, 20, false, null).put("fps", fps);
                byte[] bytes = measure(item, small, progress, engine, trials);
                if (accepted(bytes, samples.duration)) {
                    Verified verified=new Verified(small,bytes);
                    return fps==requestedFps?verifyOriginalDetail(item,settings,progress,engine,samples,trials,attempted,verified):verified;
                }
            }
        }
        throw new IOException(UiText.t("Não foi possível criar uma animação em 512 KB. Escolha um trecho menor ou com mais movimento."));
    }

    private Verified verifyOriginalDetail(JSONObject item,JSONObject settings,MediaEngine.Progress progress,
                                          MediaEngine engine,Samples samples,JSONArray trials,Set<Candidate> attempted,
                                          Verified fitted)throws Exception {
        int detail=settings.optInt("detailSize",512);
        if(fitted.options.optInt("detailSize")>=detail)return fitted;
        JSONObject original=profile(settings,detail,20,false,null);
        String key=MediaPlan.encodingKey(original);
        for(Candidate candidate:attempted)if(MediaPlan.encodingKey(candidate.options).equals(key))return fitted;
        // Small samples may overestimate a detailed animation. Verify its lowest quality
        // at the requested frame rate before accepting unnecessary downscaling.
        byte[] bytes=measure(item,original,progress,engine,trials);
        if(!accepted(bytes,samples.duration))return fitted;
        double full=scoreVerified(bytes,samples,progress),reduced=scoreVerified(fitted.bytes,samples,progress);
        return full>=reduced-.001?new Verified(original,bytes):fitted;
    }

    private Verified compareModes(JSONObject item, MediaEngine.Progress progress, MediaEngine engine, int fps,
                                  Samples samples, List<Candidate> candidates, JSONArray trials, Set<Candidate> attempted,
                                  double rateFactor, Candidate selected, Verified result) throws Exception {
        Candidate alternate = candidates.stream().filter(c -> !attempted.contains(c)
                && c.adaptive() != selected.adaptive()
                && c.options.optInt("detailSize") == selected.options.optInt("detailSize")
                && c.predicted * rateFactor <= LIMIT * 1.08 && c.score >= selected.score - .015)
                .max(Comparator.comparingDouble(c -> c.score)).orElse(null);
        if (alternate == null) return result;

        JSONObject options = new JSONObject(alternate.options.toString()).put("fps", fps);
        byte[] bytes = measure(item, options, progress, engine, trials);
        if (!accepted(bytes, samples.duration)) return result;
        double currentScore = scoreVerified(result.bytes, samples, progress), alternateScore = scoreVerified(bytes, samples, progress);
        if (alternateScore > currentScore + .001 || Math.abs(alternateScore - currentScore) <= .001 && bytes.length < result.bytes.length) {
            return new Verified(options, bytes);
        }
        return result;
    }

    private static double scoreVerified(byte[] bytes, Samples samples, MediaEngine.Progress progress) throws Exception {
        double score = 0;
        int[] pixels = new int[512 * 512];
        for (int start : samples.starts) {
            progress.checkCancelled();
            int timestamp = samples.at(start + samples.length / 2);
            samples.images.get(timestamp).getPixels(pixels, 0, 512, 0, 0, 512, 512);
            score += QualityScore.compare(pixels, NativeMedia.webpFrame(bytes, timestamp)) / samples.starts.length;
        }
        return score;
    }

    private static byte[] measure(JSONObject item, JSONObject options, MediaEngine.Progress progress,
                                  MediaEngine engine, JSONArray trials) throws Exception {
        progress.checkCancelled();
        progress.update(UiText.t("Verificando os 512 KB no trecho completo…"));
        byte[] bytes = engine.encodeForFit(item, options, progress);
        trials.put(new JSONObject().put("verifiedBytes", bytes.length).put("fps", options.getInt("fps"))
                .put("quality", options.getInt("imageQuality")).put("detailSize", options.getInt("detailSize"))
                .put("sceneQuality", SceneQuality.activeChanges(options) != null));
        return bytes;
    }

    private static boolean accepted(byte[] bytes, int duration) {
        if (bytes.length > LIMIT) return false;
        int[] header = NativeMedia.webpInfo(bytes);
        return header[0] == 512 && header[1] == 512 && header[2] >= 2 && header[3] == duration;
    }
}
