package id.epin.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

public class MainActivity extends Activity {
    private static final String HOST = "epin.local";
    private static final String OTA_URL = "https://api.tenclass.net/xiaozhi/ota/";
    private static final String EPIN_URL = "https://script.google.com/macros/s/AKfycbwiEMT1QRTMPeMtyNt89DXOxEIlyc9bz1OM0K1yLNoSPfcyf0n3gnugJNhCXTFksuXr/exec";
    private static final String VERSION = "2.6.1";

    private final OkHttpClient http = new OkHttpClient.Builder()
            .readTimeout(40, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS).build();
    private WebView web;
    private SharedPreferences prefs;
    private PermissionRequest pendingPermission;
    private PermissionRequest izinKamera;
    private volatile boolean tampak;
    private WebSocket socket;
    private volatile int socketId;
    private MediaPlayer player;
    private String deviceId = "", clientId = "";
    private static MainActivity layar;
    private boolean bicaraNanti;
    private HpBangun bangun;

    static boolean hidup() {
        return layar != null;
    }

    static void bicara() {
        if (layar != null) layar.js("window.epinBicara && epinBicara()");
    }

    static void jeda() {
        MainActivity m = layar;
        if (m == null) return;
        m.runOnUiThread(() -> m.bangun.berhenti());
        m.js("window.epinPause && epinPause()");
    }

    static void tutup() {
        MainActivity m = layar;
        if (m != null) m.runOnUiThread(m::finishAndRemoveTask);
    }

    /** WebView yang tetap dianggap terlihat, agar percakapan tidak terhenti saat pindah aplikasi. */
    private static final class Web extends WebView {
        Web(Context c) {
            super(c);
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(View.VISIBLE);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams jendela = getWindow().getAttributes();
        jendela.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(jendela);
        // Isi aplikasi digambar sampai ke belakang status bar dan area kamera
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        prefs = getSharedPreferences("epin", MODE_PRIVATE);
        layar = this;
        bangun = new HpBangun(this, new HpBangun.Pendengar() {
            @Override
            public void dipanggil() {
                js("window.epinBangun && epinBangun()");
            }

            @Override
            public void gagal(String pesan) {
                js("window.epinBangunGagal && epinBangunGagal(" + JSONObject.quote(pesan) + ")");
            }
        });
        bicaraNanti = getIntent().getBooleanExtra("bicara", false);
        web = new Web(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return asset(request.getUrl());
            }

            // Halaman lain tidak boleh dibuka, supaya jembatan Android tidak bisa dipakai situs luar
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !HOST.equals(request.getUrl().getHost());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    if (!HOST.equals(request.getOrigin().getHost())) {
                        request.deny();
                    } else if (java.util.Arrays.asList(request.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                        // Izin kamera baru diminta saat pertama kali memotret
                        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            request.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                        } else {
                            izinKamera = request;
                            requestPermissions(new String[]{Manifest.permission.CAMERA}, 2);
                        }
                    } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                    } else {
                        pendingPermission = request;
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
                    }
                });
            }
        });
        setContentView(web);
        if (Build.VERSION.SDK_INT >= 30) {
            // Hanya keyboard yang boleh mengecilkan tampilan, agar kolom isian tidak tertutup
            findViewById(android.R.id.content).setOnApplyWindowInsetsListener((v, insets) -> {
                v.setPadding(0, 0, 0, insets.getInsets(WindowInsets.Type.ime()).bottom);
                return insets;
            });
        }
        layarPenuh();
        web.loadUrl("https://" + HOST + "/index.html");
        boolean perluNotif = Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
        if (perluNotif || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(perluNotif ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS}
                    : new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean fokus) {
        super.onWindowFocusChanged(fokus);
        if (fokus) layarPenuh();
    }

    /** Layar penuh: bilah status dan navigasi disembunyikan; geser dari tepi layar untuk memunculkannya sebentar. */
    @SuppressWarnings("deprecation")
    private void layarPenuh() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController k = getWindow().getInsetsController();
            if (k == null) return;
            k.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            k.hide(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Membuka aplikasi berarti menyalakannya lagi setelah Stop
        SuaraService.mulaiDariLayar(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("bicara", false)) bicara();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        moveTaskToBack(true); // tetap jalan di latar; matikan lewat tombol Stop
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == 2) {
            if (izinKamera == null) return;
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                izinKamera.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
            } else {
                izinKamera.deny();
            }
            izinKamera = null;
            return;
        }
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) SuaraService.mulaiDariLayar(this);
        if (pendingPermission == null) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            pendingPermission.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
        } else {
            pendingPermission.deny();
        }
        pendingPermission = null;
    }

    private WebResourceResponse asset(Uri url) {
        if (!HOST.equals(url.getHost())) return null;
        String name = url.getLastPathSegment() == null ? "index.html" : url.getLastPathSegment();
        String type = name.endsWith(".js") ? "text/javascript" : "text/html";
        try {
            return new WebResourceResponse(type, "utf-8", getAssets().open("www/" + name));
        } catch (IOException e) {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                    new HashMap<>(), new ByteArrayInputStream(new byte[0]));
        }
    }

    private void js(String code) {
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); });
    }

    private static String b64(byte[] data) {
        return Base64.encodeToString(data, Base64.NO_WRAP);
    }

    private void done(int id, int status, byte[] body) {
        js("__native.done(" + id + "," + status + ",'" + b64(body) + "')");
    }

    private void event(int id, String type, byte[] data) {
        js("__native.ws(" + id + ",'" + type + "','" + b64(data) + "')");
    }

    private Request.Builder otaRequest(String url) {
        return new Request.Builder().url(url)
                .header("Activation-Version", "1")
                .header("Device-Id", deviceId)
                .header("Client-Id", clientId)
                .header("User-Agent", "epin/" + VERSION)
                .header("Accept-Language", "en-US");
    }

    private String otaBody() throws Exception {
        return new JSONObject()
                .put("version", 2).put("language", "en-US")
                .put("mac_address", deviceId).put("uuid", clientId).put("chip_model_name", "esp32")
                .put("application", new JSONObject().put("name", "xiaozhi").put("version", VERSION))
                .put("board", new JSONObject().put("type", "bread-compact-esp32").put("name", "epin").put("mac", deviceId))
                .put("display", new JSONObject().put("monochrome", false).put("width", 240).put("height", 240))
                .toString();
    }

    private void stopRadio() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private final class Bridge {
        @JavascriptInterface
        public void request(int id, String path, String headers, String body) {
            try {
                Request request;
                final boolean isOta = path.equals("api/ota");
                if (path.equals("api/epin")) {
                    request = new Request.Builder().url(EPIN_URL)
                            .post(RequestBody.create(MediaType.get("text/plain"), body)).build();
                } else {
                    JSONObject h = new JSONObject(headers);
                    deviceId = h.getString("Device-Id");
                    clientId = h.getString("Client-Id");
                    String url = isOta ? OTA_URL : OTA_URL + "activate";
                    request = otaRequest(url)
                            .post(RequestBody.create(MediaType.get("application/json"), isOta ? otaBody() : "{}")).build();
                }
                http.newCall(request).enqueue(new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        done(id, 0, new byte[0]);
                    }

                    @Override
                    public void onResponse(Call call, Response response) {
                        try (Response r = response) {
                            byte[] data = r.body().bytes();
                            if (isOta && r.isSuccessful()) {
                                // Token disimpan di sisi Android dan tidak diberikan ke halaman
                                JSONObject json = new JSONObject(new String(data, StandardCharsets.UTF_8));
                                JSONObject ws = json.optJSONObject("websocket");
                                if (ws != null) prefs.edit().putString("websocket", ws.toString()).apply();
                                JSONObject safe = new JSONObject();
                                if (json.has("activation")) safe.put("activation", json.get("activation"));
                                data = safe.toString().getBytes(StandardCharsets.UTF_8);
                            }
                            done(id, r.code(), data);
                        } catch (Exception e) {
                            done(id, 0, new byte[0]);
                        }
                    }
                });
            } catch (Exception e) {
                done(id, 0, new byte[0]);
            }
        }

        /** Apakah layar aplikasi sedang terbuka; kamera tidak dipakai dari latar belakang. */
        @JavascriptInterface
        public boolean terlihat() {
            return tampak;
        }

        /** Kirim foto ke layanan penglihatan Xiaozhi, dengan format yang sama seperti perangkat ESP32. */
        @JavascriptInterface
        public void vision(int id, String url, String token, String question, String jpeg) {
            try {
                Request.Builder b = new Request.Builder().url(url)
                        .header("Device-Id", deviceId)
                        .header("Client-Id", clientId);
                if (!token.isEmpty()) b.header("Authorization", "Bearer " + token);
                RequestBody isi = new okhttp3.MultipartBody.Builder()
                        .setType(okhttp3.MultipartBody.FORM)
                        .addFormDataPart("question", question)
                        .addFormDataPart("file", "camera.jpg", RequestBody.create(
                                MediaType.get("image/jpeg"), Base64.decode(jpeg, Base64.DEFAULT)))
                        .build();
                http.newCall(b.post(isi).build()).enqueue(new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        done(id, 0, new byte[0]);
                    }

                    @Override
                    public void onResponse(Call call, Response response) {
                        try (Response r = response) {
                            done(id, r.code(), r.body().bytes());
                        } catch (Exception e) {
                            done(id, 0, new byte[0]);
                        }
                    }
                });
            } catch (Exception e) {
                done(id, 0, new byte[0]);
            }
        }

        @JavascriptInterface
        public void wsOpen(final int id) {
            try {
                if (socket != null) socket.cancel();
                socketId = id;
                JSONObject cfg = new JSONObject(prefs.getString("websocket", "{}"));
                final int version = cfg.optInt("version", 1);
                Request.Builder b = new Request.Builder().url(cfg.getString("url"))
                        .header("Protocol-Version", String.valueOf(version))
                        .header("Device-Id", deviceId)
                        .header("Client-Id", clientId);
                String token = cfg.optString("token");
                if (!token.isEmpty()) b.header("Authorization", token.contains(" ") ? token : "Bearer " + token);
                socket = http.newWebSocket(b.build(), new WebSocketListener() {
                    @Override
                    public void onOpen(WebSocket ws, Response response) {
                        event(id, "open", new byte[0]);
                    }

                    @Override
                    public void onMessage(WebSocket ws, String text) {
                        event(id, "text", text.getBytes(StandardCharsets.UTF_8));
                    }

                    @Override
                    public void onMessage(WebSocket ws, ByteString bytes) {
                        int skip = version == 3 ? 4 : version == 2 ? 16 : 0;
                        if (bytes.size() > skip) event(id, "binary", bytes.substring(skip).toByteArray());
                    }

                    @Override
                    public void onClosing(WebSocket ws, int code, String reason) {
                        ws.close(1000, null);
                        event(id, "close", new byte[0]);
                    }

                    @Override
                    public void onFailure(WebSocket ws, Throwable t, Response response) {
                        event(id, "close", new byte[0]);
                    }
                });
            } catch (Exception e) {
                event(id, "close", new byte[0]);
            }
        }

        @JavascriptInterface
        public void wsText(int id, String text) {
            if (socket != null && id == socketId) socket.send(text);
        }

        @JavascriptInterface
        public void wsBinary(int id, String data) {
            if (socket == null || id != socketId) return;
            byte[] audio = Base64.decode(data, Base64.NO_WRAP);
            int version = 1;
            try {
                version = new JSONObject(prefs.getString("websocket", "{}")).optInt("version", 1);
            } catch (Exception ignored) {
                // konfigurasi rusak: pakai versi 1
            }
            if (version == 3) {
                audio = ByteBuffer.allocate(4 + audio.length).put((byte) 0).put((byte) 0)
                        .putShort((short) audio.length).put(audio).array();
            } else if (version == 2) {
                audio = ByteBuffer.allocate(16 + audio.length).putShort((short) 2).putShort((short) 0)
                        .putInt(0).putInt(0).putInt(audio.length).put(audio).array();
            }
            socket.send(ByteString.of(audio));
        }

        @JavascriptInterface
        public void wsClose(int id) {
            if (socket != null && id == socketId) socket.close(1000, null);
        }

        @JavascriptInterface
        public void radioPlay(final String url, final double volume) {
            runOnUiThread(() -> {
                stopRadio();
                try {
                    player = new MediaPlayer();
                    player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
                    player.setVolume((float) volume, (float) volume);
                    player.setDataSource(url);
                    player.setOnPreparedListener(p -> {
                        p.start();
                        js("__native.radio('playing')");
                    });
                    player.setOnErrorListener((p, what, extra) -> {
                        js("__native.radio('error')");
                        return true;
                    });
                    player.setOnCompletionListener(p -> js("__native.radio('ended')"));
                    player.prepareAsync();
                } catch (Exception e) {
                    js("__native.radio('error')");
                }
            });
        }

        @JavascriptInterface
        public void radioVolume(final double volume) {
            runOnUiThread(() -> { if (player != null) player.setVolume((float) volume, (float) volume); });
        }

        @JavascriptInterface
        public void wake(final boolean on, final String name, final boolean redam) {
            runOnUiThread(() -> {
                if (web == null) return;
                if (on && SuaraService.jalan(MainActivity.this) && !SuaraService.dijeda(MainActivity.this)) {
                    bangun.mulai(name, redam);
                } else {
                    bangun.berhenti();
                }
            });
        }

        @JavascriptInterface
        public void ready() {
            if (bicaraNanti) {
                bicaraNanti = false;
                bicara();
            }
        }

        @JavascriptInterface
        public void radioStop() {
            runOnUiThread(MainActivity.this::stopRadio);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        tampak = true;
    }

    @Override
    protected void onStop() {
        tampak = false;
        // Percakapan hanya dihentikan jika tidak diizinkan berjalan di latar
        if (!SuaraService.jalan(this) || SuaraService.dijeda(this)) jeda();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (layar == this) layar = null;
        bangun.berhenti();
        stopRadio();
        if (socket != null) socket.cancel();
        web.destroy();
        web = null;
        super.onDestroy();
    }
}
