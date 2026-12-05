package com.nexo.editor;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.audio.SpeedProvider;
import androidx.media3.common.Effect;
import androidx.media3.effect.Crop;
import androidx.media3.effect.ScaleAndRotateTransformation;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;

import com.getcapacitor.ActivityResult;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.unity3d.mediation.LevelPlay;
import com.unity3d.mediation.LevelPlayAdError;
import com.unity3d.mediation.LevelPlayAdInfo;
import com.unity3d.mediation.LevelPlayAdSize;
import com.unity3d.mediation.banner.LevelPlayBannerAdView;
import com.unity3d.mediation.banner.LevelPlayBannerAdViewListener;
import com.unity3d.mediation.LevelPlayInitError;
import com.unity3d.mediation.LevelPlayInitListener;
import com.unity3d.mediation.LevelPlayInitRequest;
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAd;
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAdListener;
import com.unity3d.mediation.rewarded.LevelPlayReward;
import com.unity3d.mediation.rewarded.LevelPlayRewardedAd;
import com.unity3d.mediation.rewarded.LevelPlayRewardedAdListener;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@UnstableApi
@CapacitorPlugin(name = "NexoNative")
public class NexoNativePlugin extends Plugin {
    private static final String APP_KEY = "2a3acdf3d";
    private static final String REWARDED_ID = "6a99pcsz6hc4gsir";
    private static final String INTERSTITIAL_ID = "vj91268guy0zrs6d";
    private static final String BANNER_ID = "y11mcmu8mmj6hw0p";
    private static final int EXPORT_COST = 5;
    private static final int REWARD_CREDITS = 5;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private LevelPlayRewardedAd rewardedAd;
    private LevelPlayInterstitialAd interstitialAd;
    private LevelPlayBannerAdView bannerAd;
    private boolean adsInitialized = false;
    private PluginCall initCall;
    private PluginCall exportCall;
    private Transformer transformer;
    private File exportTemp;
    private boolean exportInProgress = false;

    private int credits() {
        return getContext().getSharedPreferences("nexo_wallet", Context.MODE_PRIVATE)
                .getInt("credits", 0);
    }

    private void setCredits(int value) {
        getContext().getSharedPreferences("nexo_wallet", Context.MODE_PRIVATE)
                .edit().putInt("credits", Math.max(0, value)).apply();
    }

    private JSObject obj(Object... pairs) {
        JSObject value = new JSObject();
        try { for (int i = 0; i + 1 < pairs.length; i += 2) value.put(String.valueOf(pairs[i]), pairs[i + 1]); }
        catch (Exception ignored) { }
        return value;
    }

    private JSObject creditsResult() { return obj("credits", credits()); }

    @PluginMethod
    public void getCredits(PluginCall call) {
        call.resolve(creditsResult());
    }

    @PluginMethod
    public void initializeAds(PluginCall call) {
        if (adsInitialized) {
            call.resolve(obj("initialized", true));
            return;
        }
        if (initCall != null) {
            call.reject("LevelPlay initialization is already in progress.");
            return;
        }
        initCall = call;
        call.setKeepAlive(true);
        LevelPlayInitRequest request = new LevelPlayInitRequest.Builder(APP_KEY).build();
        LevelPlay.init(getContext(), request, new LevelPlayInitListener() {
            @Override
            public void onInitSuccess(com.unity3d.mediation.LevelPlayConfiguration configuration) {
                adsInitialized = true;
                createAdUnits();
                PluginCall saved = initCall;
                initCall = null;
                if (saved != null) {
                    saved.setKeepAlive(false);
                    saved.resolve(obj("initialized", true));
                }
            }

            @Override
            public void onInitFailed(@NonNull LevelPlayInitError error) {
                PluginCall saved = initCall;
                initCall = null;
                if (saved != null) {
                    saved.setKeepAlive(false);
                    saved.reject("LevelPlay init failed: " + error.getErrorMessage());
                }
            }
        });
    }

    private void createAdUnits() {
        rewardedAd = new LevelPlayRewardedAd(REWARDED_ID);
        rewardedAd.setListener(new LevelPlayRewardedAdListener() {
            @Override public void onAdLoaded(@NonNull LevelPlayAdInfo info) {
                notifyListeners("rewardedReady", obj("ready", true));
            }
            @Override public void onAdLoadFailed(@NonNull LevelPlayAdError error) {
                notifyListeners("rewardedUnavailable", obj("message", error.getErrorMessage()));
            }
            @Override public void onAdDisplayed(@NonNull LevelPlayAdInfo info) { }
            @Override public void onAdDisplayFailed(@NonNull LevelPlayAdError error, @NonNull LevelPlayAdInfo info) {
                notifyListeners("rewardedUnavailable", obj("message", error.getErrorMessage()));
            }
            @Override public void onAdClosed(@NonNull LevelPlayAdInfo info) { rewardedAd.loadAd(); }
            @Override public void onAdClicked(@NonNull LevelPlayAdInfo info) { }
            @Override public void onAdInfoChanged(@NonNull LevelPlayAdInfo info) { }
            @Override public void onAdRewarded(@NonNull LevelPlayReward reward, @NonNull LevelPlayAdInfo info) {
                int updated = credits() + REWARD_CREDITS;
                setCredits(updated);
                notifyListeners("rewardEarned", obj("credits", updated, "amount", REWARD_CREDITS));
            }
        });
        rewardedAd.loadAd();

        interstitialAd = new LevelPlayInterstitialAd(INTERSTITIAL_ID);
        interstitialAd.setListener(new LevelPlayInterstitialAdListener() {
            @Override public void onAdLoaded(@NonNull LevelPlayAdInfo info) { }
            @Override public void onAdLoadFailed(@NonNull LevelPlayAdError error) { }
            @Override public void onAdDisplayed(@NonNull LevelPlayAdInfo info) { }
            @Override public void onAdDisplayFailed(@NonNull LevelPlayAdError error, @NonNull LevelPlayAdInfo info) { interstitialAd.loadAd(); }
            @Override public void onAdClicked(@NonNull LevelPlayAdInfo info) { }
            @Override public void onAdClosed(@NonNull LevelPlayAdInfo info) { interstitialAd.loadAd(); }
            @Override public void onAdInfoChanged(@NonNull LevelPlayAdInfo info) { }
        });
        interstitialAd.loadAd();
        createBanner();
    }

    @PluginMethod
    public void showRewarded(PluginCall call) {
        if (!adsInitialized || rewardedAd == null) {
            call.reject("Rewarded ads are not initialized yet.");
            return;
        }
        if (!rewardedAd.isAdReady()) {
            rewardedAd.loadAd();
            call.reject("Rewarded video is not ready yet. Please try again shortly.");
            return;
        }
        rewardedAd.showAd(getActivity());
        call.resolve(obj("shown", true));
    }

    @PluginMethod
    public void showInterstitial(PluginCall call) {
        if (!adsInitialized || interstitialAd == null || !interstitialAd.isAdReady()) {
            call.resolve(obj("shown", false));
            return;
        }
        interstitialAd.showAd(getActivity());
        call.resolve(obj("shown", true));
    }

    private int dp(float value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    private void createBanner() {
        mainHandler.post(() -> {
            if (bannerAd != null || getActivity() == null) return;
            try {
                LevelPlayBannerAdView.Config config = new LevelPlayBannerAdView.Config.Builder()
                        .setAdSize(LevelPlayAdSize.BANNER)
                        .build();
                bannerAd = new LevelPlayBannerAdView(getActivity(), BANNER_ID, config);
                bannerAd.setBannerListener(new LevelPlayBannerAdViewListener() {
                    @Override public void onAdLoaded(@NonNull LevelPlayAdInfo info) {
                        notifyListeners("bannerLoaded", obj("loaded", true));
                    }
                    @Override public void onAdLoadFailed(@NonNull LevelPlayAdError error) {
                        notifyListeners("bannerUnavailable", obj("message", error.getErrorMessage()));
                    }
                    @Override public void onAdDisplayed(@NonNull LevelPlayAdInfo info) { }
                    @Override public void onAdDisplayFailed(@NonNull LevelPlayAdInfo info, @NonNull LevelPlayAdError error) { }
                    @Override public void onAdClicked(@NonNull LevelPlayAdInfo info) { }
                    @Override public void onAdExpanded(@NonNull LevelPlayAdInfo info) { }
                    @Override public void onAdCollapsed(@NonNull LevelPlayAdInfo info) { }
                    @Override public void onAdLeftApplication(@NonNull LevelPlayAdInfo info) { }
                });
                ViewGroup root = getActivity().findViewById(android.R.id.content);
                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        dp(320), dp(50), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                root.addView(bannerAd, params);
                bannerAd.loadAd();
            } catch (Exception e) {
                notifyListeners("bannerUnavailable", obj("message", e.getMessage()));
            }
        });
    }

    @PluginMethod
    public void pickMedia(PluginCall call) {
        JSArray types = call.getArray("types", new JSArray());
        ArrayList<String> mimeTypes = new ArrayList<>();
        for (int i = 0; i < types.length(); i++) {
            String type = types.optString(i, "");
            if ("video".equals(type)) mimeTypes.add("video/*");
            if ("image".equals(type)) mimeTypes.add("image/*");
            if ("audio".equals(type)) mimeTypes.add("audio/*");
        }
        if (mimeTypes.isEmpty()) mimeTypes.add("video/*");
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toArray(new String[0]));
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(call, intent, "handleMediaPicked");
    }

    @ActivityCallback
    private void handleMediaPicked(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != android.app.Activity.RESULT_OK || result.getData() == null) {
            call.resolve(obj("files", new JSArray()));
            return;
        }
        Intent data = result.getData();
        ArrayList<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                if (uri != null) uris.add(uri);
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        JSArray files = new JSArray();
        for (Uri uri : uris) {
            try {
                File copied = copyUriToApp(uri);
                String mime = getContext().getContentResolver().getType(uri);
                JSObject item = new JSObject();
                item.put("path", copied.getAbsolutePath());
                item.put("name", copied.getName());
                item.put("mime", mime == null ? "application/octet-stream" : mime);
                item.put("kind", kindForMime(mime));
                files.put(item);
            } catch (Exception e) {
                // Skip inaccessible items while keeping the rest of the selection.
            }
        }
        call.resolve(obj("files", files));
    }

    private String kindForMime(String mime) {
        if (mime == null) return "video";
        if (mime.startsWith("image/")) return "image";
        if (mime.startsWith("audio/")) return "audio";
        return "video";
    }

    private File copyUriToApp(Uri uri) throws Exception {
        String name = "media_" + UUID.randomUUID();
        Cursor cursor = getContext().getContentResolver().query(uri, null, null, null, null);
        if (cursor != null) {
            try {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (cursor.moveToFirst() && index >= 0) {
                    String found = cursor.getString(index);
                    if (found != null && !found.trim().isEmpty()) name = found;
                }
            } finally { cursor.close(); }
        }
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        File dir = new File(getContext().getFilesDir(), "nexo-media");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Cannot create media folder.");
        String ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { ext = name.substring(dot); name = name.substring(0, dot); }
        File dest = new File(dir, name + "_" + UUID.randomUUID().toString().substring(0, 8) + ext);
        try (InputStream in = getContext().getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new IllegalStateException("Cannot open selected media.");
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) > 0) out.write(buffer, 0, count);
        }
        return dest;
    }

    @PluginMethod
    public void exportMp4(PluginCall call) {
        if (exportInProgress) { call.reject("An export is already running."); return; }
        if (credits() < EXPORT_COST) { call.reject("5 credits are required. Watch a rewarded video to earn 5 credits."); return; }
        JSArray inputItems = call.getArray("items", new JSArray());
        if (inputItems.length() == 0) { call.reject("There are no clips to export."); return; }
        try {
            List<EditedMediaItem> editedItems = new ArrayList<>();
            for (int i = 0; i < inputItems.length(); i++) {
                JSObject item = inputItems.getJSONObject(i);
                String path = item.getString("path", "");
                if (path.isEmpty() || !new File(path).exists()) throw new IllegalArgumentException("A source media file is missing. Reimport the clip.");
                String kind = item.getString("kind", "video");
                long durationMs = Math.max(300, item.getLong("durationMs", 3000L));
                MediaItem.Builder mediaBuilder = new MediaItem.Builder().setUri(Uri.fromFile(new File(path)));
                if ("image".equals(kind)) {
                    mediaBuilder.setImageDurationMs(durationMs);
                } else {
                    long startMs = Math.max(0, item.getLong("startMs", 0L));
                    mediaBuilder.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(startMs)
                            .setEndPositionMs(startMs + durationMs)
                            .build());
                }
                EditedMediaItem.Builder editBuilder = new EditedMediaItem.Builder(mediaBuilder.build());
                List<Effect> videoEffects = new ArrayList<>();
                if (!"image".equals(kind)) {
                    final float speed = Math.max(0.25f, Math.min(4.0f, (float) item.getDouble("speed", 1.0)));
                    if (Math.abs(speed - 1.0f) > 0.001f) {
                        editBuilder.setSpeed(new SpeedProvider() {
                            @Override public float getSpeed(long presentationTimeUs) { return speed; }
                            @Override public long getNextSpeedChangeTimeUs(long timeUs) { return C.TIME_UNSET; }
                        });
                    }
                    if (item.getBoolean("muted", false)) editBuilder.setRemoveAudio(true);
                }
                JSObject crop = item.getJSObject("crop");
                if (crop != null) {
                    double x = crop.getDouble("x", 0.0);
                    double y = crop.getDouble("y", 0.0);
                    double w = crop.getDouble("w", 1.0);
                    double h = crop.getDouble("h", 1.0);
                    x = Math.max(0.0, Math.min(0.999, x));
                    y = Math.max(0.0, Math.min(0.999, y));
                    w = Math.max(0.001, Math.min(1.0 - x, w));
                    h = Math.max(0.001, Math.min(1.0 - y, h));
                    if (x > 0.001 || y > 0.001 || w < 0.999 || h < 0.999) {
                        float left = (float) (2.0 * x - 1.0);
                        float right = (float) (2.0 * (x + w) - 1.0);
                        float bottom = (float) (1.0 - 2.0 * (y + h));
                        float top = (float) (1.0 - 2.0 * y);
                        videoEffects.add(new Crop(left, right, bottom, top));
                    }
                    double rotation = crop.getDouble("rot", 0.0);
                    if (Math.abs(rotation) > 0.01) {
                        videoEffects.add(new ScaleAndRotateTransformation.Builder()
                                .setRotationDegrees((float) -rotation).build());
                    }
                }
                if (!videoEffects.isEmpty()) {
                    editBuilder.setEffects(new Effects(Collections.emptyList(), videoEffects));
                }
                editedItems.add(editBuilder.build());
            }
            EditedMediaItemSequence videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(editedItems);
            Composition composition;
            JSArray audioInputs = call.getArray("audioItems", new JSArray());
            if (audioInputs.length() > 0) {
                List<JSObject> audioSorted = new ArrayList<>();
                for (int i = 0; i < audioInputs.length(); i++) audioSorted.add(audioInputs.getJSONObject(i));
                Collections.sort(audioSorted, (a, b) -> Long.compare(a.getLong("startMs", 0L), b.getLong("startMs", 0L)));
                List<EditedMediaItem> audioEdits = new ArrayList<>();
                long cursorMs = 0L;
                long videoDurationMs = 0L;
                for (int i = 0; i < inputItems.length(); i++) {
                    JSObject v = inputItems.getJSONObject(i);
                    videoDurationMs += Math.max(300, v.getLong("timelineDurationMs", v.getLong("durationMs", 3000L)));
                }
                File silenceDir = new File(getContext().getCacheDir(), "nexo-export-silence");
                if (!silenceDir.exists() && !silenceDir.mkdirs()) throw new IllegalStateException("Cannot create audio gap cache.");
                for (JSObject audio : audioSorted) {
                    String audioPath = audio.getString("path", "");
                    long startMs = Math.max(cursorMs, audio.getLong("startMs", 0L));
                    long sourceStartMs = Math.max(0, audio.getLong("sourceStartMs", 0L));
                    long durationMs = Math.max(300, audio.getLong("durationMs", 3000L));
                    if (audioPath.isEmpty() || !new File(audioPath).exists()) continue;
                    if (startMs > cursorMs) {
                        File silence = createSilenceWav(silenceDir, startMs - cursorMs);
                        audioEdits.add(new EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silence))).setRemoveVideo(true).build());
                    }
                    MediaItem audioMedia = new MediaItem.Builder().setUri(Uri.fromFile(new File(audioPath)))
                            .setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(sourceStartMs)
                                    .setEndPositionMs(sourceStartMs + durationMs)
                                    .build()).build();
                    audioEdits.add(new EditedMediaItem.Builder(audioMedia).setRemoveVideo(true).build());
                    cursorMs = startMs + durationMs;
                }
                if (!audioEdits.isEmpty()) {
                    if (videoDurationMs > cursorMs) {
                        File silence = createSilenceWav(silenceDir, videoDurationMs - cursorMs);
                        audioEdits.add(new EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silence))).setRemoveVideo(true).build());
                    }
                    EditedMediaItemSequence audioSequence = EditedMediaItemSequence.withAudioFrom(audioEdits);
                    composition = new Composition.Builder(videoSequence, audioSequence).build();
                } else {
                    composition = new Composition.Builder(videoSequence).build();
                }
            } else {
                composition = new Composition.Builder(videoSequence).build();
            }
            File outDir = new File(getContext().getCacheDir(), "nexo-export");
            if (!outDir.exists() && !outDir.mkdirs()) throw new IllegalStateException("Cannot create export cache.");
            exportTemp = new File(outDir, "nexo_" + System.currentTimeMillis() + ".mp4");
            exportCall = call;
            call.setKeepAlive(true);
            exportInProgress = true;
            transformer = new Transformer.Builder(getContext())
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(new Transformer.Listener() {
                        @Override public void onCompleted(Composition done, ExportResult exportResult) {
                            finishSuccessfulExport();
                        }
                        @Override public void onError(Composition failed, ExportResult exportResult, ExportException exception) {
                            finishFailedExport(exception.getMessage());
                        }
                    }).build();
            transformer.start(composition, exportTemp.getAbsolutePath());
            startProgressUpdates();
        } catch (Exception e) {
            exportInProgress = false;
            call.setKeepAlive(false);
            call.reject("Could not start MP4 export: " + e.getMessage(), "EXPORT_START_FAILED", e);
        }
    }

    private void startProgressUpdates() {
        final ProgressHolder holder = new ProgressHolder();
        Runnable tick = new Runnable() {
            @Override public void run() {
                if (!exportInProgress || transformer == null) return;
                try {
                    int state = transformer.getProgress(holder);
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        notifyListeners("exportProgress", obj("progress", holder.progress));
                    }
                    mainHandler.postDelayed(this, 500);
                } catch (Exception ignored) { }
            }
        };
        mainHandler.post(tick);
    }

    private void finishSuccessfulExport() {
        try {
            Uri saved = saveToMovies(exportTemp);
            int remaining = credits() - EXPORT_COST;
            setCredits(remaining);
            JSObject response = new JSObject();
            response.put("saved", true);
            response.put("uri", saved.toString());
            response.put("creditsRemaining", remaining);
            PluginCall savedCall = exportCall;
            exportCall = null;
            exportInProgress = false;
            transformer = null;
            if (exportTemp != null) exportTemp.delete();
            notifyListeners("exportCompleted", obj("uri", saved.toString(), "creditsRemaining", remaining));
            if (savedCall != null) {
                savedCall.setKeepAlive(false);
                savedCall.resolve(response);
            }
        } catch (Exception e) {
            finishFailedExport("Export finished but could not save to Movies: " + e.getMessage());
        }
    }

    private void finishFailedExport(String message) {
        exportInProgress = false;
        transformer = null;
        if (exportTemp != null) exportTemp.delete();
        PluginCall savedCall = exportCall;
        exportCall = null;
        if (savedCall != null) {
            savedCall.setKeepAlive(false);
            savedCall.reject(message == null ? "MP4 export failed." : message);
        }
        notifyListeners("exportFailed", obj("message", message == null ? "MP4 export failed." : message));
    }

    private File createSilenceWav(File directory, long durationMs) throws IOException {
        int sampleRate = 44100;
        int channels = 2;
        int bitsPerSample = 16;
        long sampleCount = Math.max(1, sampleRate * Math.max(1, durationMs) / 1000L);
        long dataBytes = sampleCount * channels * (bitsPerSample / 8);
        File file = new File(directory, "silence_" + UUID.randomUUID() + ".wav");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(new byte[]{'R','I','F','F'});
            writeLeInt(out, (int) (36 + dataBytes));
            out.write(new byte[]{'W','A','V','E','f','m','t',' '});
            writeLeInt(out, 16);
            writeLeShort(out, 1);
            writeLeShort(out, channels);
            writeLeInt(out, sampleRate);
            writeLeInt(out, sampleRate * channels * bitsPerSample / 8);
            writeLeShort(out, channels * bitsPerSample / 8);
            writeLeShort(out, bitsPerSample);
            out.write(new byte[]{'d','a','t','a'});
            writeLeInt(out, (int) dataBytes);
            byte[] zeros = new byte[8192];
            long remaining = dataBytes;
            while (remaining > 0) {
                int n = (int) Math.min(zeros.length, remaining);
                out.write(zeros, 0, n);
                remaining -= n;
            }
        }
        return file;
    }

    private void writeLeInt(OutputStream out, int value) throws IOException {
        out.write(value & 0xff); out.write((value >> 8) & 0xff); out.write((value >> 16) & 0xff); out.write((value >> 24) & 0xff);
    }
    private void writeLeShort(OutputStream out, int value) throws IOException {
        out.write(value & 0xff); out.write((value >> 8) & 0xff);
    }

    private Uri saveToMovies(File source) throws Exception {
        String fileName = "Nexo_" + System.currentTimeMillis() + ".mp4";
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Nexo Editor");
            values.put(MediaStore.Video.Media.IS_PENDING, 1);
        }
        Uri collection = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                : MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        Uri output = getContext().getContentResolver().insert(collection, values);
        if (output == null) throw new IllegalStateException("MediaStore refused the output file.");
        try (InputStream in = new FileInputStream(source);
             OutputStream out = getContext().getContentResolver().openOutputStream(output, "w")) {
            if (out == null) throw new IllegalStateException("Cannot open output destination.");
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) > 0) out.write(buffer, 0, count);
        } catch (Exception e) {
            getContext().getContentResolver().delete(output, null, null);
            throw e;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Video.Media.IS_PENDING, 0);
            getContext().getContentResolver().update(output, ready, null, null);
        }
        return output;
    }

    @PluginMethod
    public void cancelExport(PluginCall call) {
        if (transformer != null && exportInProgress) {
            transformer.cancel();
            finishFailedExport("Export cancelled. Credits were not deducted.");
        }
        call.resolve(obj("cancelled", true));
    }

    @Override
    protected void handleOnDestroy() {
        if (bannerAd != null) {
            try { bannerAd.destroy(); } catch (Exception ignored) { }
            bannerAd = null;
        }
        super.handleOnDestroy();
    }
}
