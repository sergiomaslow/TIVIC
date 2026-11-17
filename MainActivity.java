package mx.carrusel.sonoro;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Carga la página incluida en assets/index.html dentro de un WebView.
 * La música que eliges se guarda en el teléfono (permiso persistente) y se
 * vuelve a cargar cada vez que abres la app.
 */
public class MainActivity extends Activity {

    private static final int REQ_PICK_AUDIO = 1;
    private static final String HOST = "appassets.local";
    private static final int BG = Color.parseColor("#0D1016");

    private WebView web;
    private SharedPreferences prefs;
    /** Cada elemento: {uri, nombre}. */
    private final ArrayList<String[]> lib = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("biblioteca", MODE_PRIVATE);
        loadLib();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        web = new WebView(this);
        web.setBackgroundColor(BG);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        // Deja la página fuera de la barra de estado y la de navegación.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom());
            return insets;
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (!HOST.equals(u.getHost())) return null;
                String path = u.getPath();
                if (path == null || path.equals("/")) path = "/index.html";
                if (path.startsWith("/media/")) {
                    return serveMedia(request, path.substring(7));
                }
                try {
                    InputStream in = getAssets().open(path.substring(1));
                    String mime = path.endsWith(".html") ? "text/html" : "application/octet-stream";
                    return new WebResourceResponse(mime, "utf-8", in);
                } catch (IOException e) {
                    return null;
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // La app no navega fuera de su propia página.
                return !HOST.equals(request.getUrl().getHost());
            }
        });

        web.loadUrl("https://" + HOST + "/index.html");
    }

    // ---------------------------------------------------------------
    // Puente entre la página y la app
    // ---------------------------------------------------------------
    private class Bridge {
        @JavascriptInterface
        public String getLibrary() {
            return libJson(0);
        }

        @JavascriptInterface
        public void pickMusic() {
            runOnUiThread(() -> {
                Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("audio/*");
                pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try {
                    startActivityForResult(pick, REQ_PICK_AUDIO);
                } catch (Exception e) {
                    // No hay selector de archivos disponible.
                }
            });
        }

        @JavascriptInterface
        public void clearLibrary() {
            runOnUiThread(() -> {
                synchronized (lib) {
                    for (String[] e : lib) {
                        try {
                            getContentResolver().releasePersistableUriPermission(
                                    Uri.parse(e[0]), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (Exception ignored) {
                        }
                    }
                    lib.clear();
                }
                saveLib();
            });
        }
    }

    // ---------------------------------------------------------------
    // Biblioteca guardada
    // ---------------------------------------------------------------
    private void loadLib() {
        synchronized (lib) {
            lib.clear();
            try {
                JSONArray arr = new JSONArray(prefs.getString("items", "[]"));
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    lib.add(new String[]{o.getString("uri"), o.getString("name")});
                }
            } catch (JSONException e) {
                lib.clear();
            }
        }
    }

    private void saveLib() {
        JSONArray arr = new JSONArray();
        synchronized (lib) {
            for (String[] e : lib) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("uri", e[0]);
                    o.put("name", e[1]);
                    arr.put(o);
                } catch (JSONException ignored) {
                }
            }
        }
        prefs.edit().putString("items", arr.toString()).apply();
    }

    private String libJson(int from) {
        JSONArray arr = new JSONArray();
        synchronized (lib) {
            for (int i = from; i < lib.size(); i++) {
                try {
                    JSONObject o = new JSONObject();
                    o.put("id", i);
                    o.put("name", lib.get(i)[1]);
                    arr.put(o);
                } catch (JSONException ignored) {
                }
            }
        }
        return arr.toString();
    }

    private String displayName(Uri u) {
        String name = null;
        try (Cursor c = getContentResolver().query(
                u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Exception ignored) {
        }
        if (name == null) name = u.getLastPathSegment();
        if (name == null) name = "Canción";
        return name;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_PICK_AUDIO) {
            if (resultCode == RESULT_OK && data != null) {
                ArrayList<Uri> uris = new ArrayList<>();
                ClipData clip = data.getClipData();
                if (clip != null) {
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        uris.add(clip.getItemAt(i).getUri());
                    }
                } else if (data.getData() != null) {
                    uris.add(data.getData());
                }

                int before;
                int after;
                synchronized (lib) {
                    before = lib.size();
                    for (Uri u : uris) {
                        String s = u.toString();
                        boolean dup = false;
                        for (String[] e : lib) {
                            if (e[0].equals(s)) dup = true;
                        }
                        if (dup) continue;
                        try {
                            getContentResolver().takePersistableUriPermission(
                                    u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } catch (Exception ignored) {
                        }
                        lib.add(new String[]{s, displayName(u)});
                    }
                    after = lib.size();
                }
                saveLib();

                // Si la página ya está cargada, le avisa; si no, las leerá al iniciar.
                if (after > before && web != null) {
                    web.evaluateJavascript(
                            "window.__musicAdded&&window.__musicAdded(" + libJson(before) + ")", null);
                }
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    // ---------------------------------------------------------------
    // Sirve los archivos de música a la página (con soporte para saltar
    // a cualquier punto de la canción)
    // ---------------------------------------------------------------
    private WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
    }

    private WebResourceResponse serveMedia(WebResourceRequest req, String idStr) {
        try {
            int id = Integer.parseInt(idStr);
            String uriStr;
            synchronized (lib) {
                if (id < 0 || id >= lib.size()) return notFound();
                uriStr = lib.get(id)[0];
            }
            Uri uri = Uri.parse(uriStr);
            ContentResolver cr = getContentResolver();

            String mime = cr.getType(uri);
            if (mime == null || !mime.startsWith("audio/")) mime = "audio/mpeg";

            ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "r");
            if (pfd == null) return notFound();
            long size = pfd.getStatSize();
            InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd);

            Map<String, String> h = new HashMap<>();
            h.put("Accept-Ranges", "bytes");
            h.put("Access-Control-Allow-Origin", "*");

            if (size <= 0) {
                // Tamaño desconocido: se envía completo, sin saltos.
                return new WebResourceResponse(mime, null, 200, "OK", h, in);
            }

            long start = 0;
            long end = size - 1;
            boolean partial = false;
            String range = req.getRequestHeaders().get("Range");
            if (range != null && range.startsWith("bytes=")) {
                String[] p = range.substring(6).split("-", 2);
                try {
                    if (p[0].trim().isEmpty() && p.length > 1) {
                        long n = Long.parseLong(p[1].trim());
                        start = Math.max(0, size - n);
                    } else {
                        start = Long.parseLong(p[0].trim());
                        if (p.length > 1 && !p[1].trim().isEmpty()) {
                            end = Long.parseLong(p[1].trim());
                        }
                    }
                } catch (NumberFormatException e) {
                    start = 0;
                    end = size - 1;
                }
                if (start >= size) start = 0;
                if (end >= size) end = size - 1;
                if (end < start) end = size - 1;
                partial = true;
            }

            long skipped = 0;
            while (skipped < start) {
                long s = in.skip(start - skipped);
                if (s <= 0) break;
                skipped += s;
            }

            long len = end - start + 1;
            h.put("Content-Length", String.valueOf(len));
            InputStream body = new LimitStream(in, len);
            if (partial) {
                h.put("Content-Range", "bytes " + start + "-" + end + "/" + size);
                return new WebResourceResponse(mime, null, 206, "Partial Content", h, body);
            }
            return new WebResourceResponse(mime, null, 200, "OK", h, body);
        } catch (Exception e) {
            return notFound();
        }
    }

    /** Lee como máximo "left" bytes del flujo original. */
    private static class LimitStream extends FilterInputStream {
        private long left;

        LimitStream(InputStream in, long left) {
            super(in);
            this.left = left;
        }

        @Override
        public int read() throws IOException {
            if (left <= 0) return -1;
            int r = super.read();
            if (r >= 0) left--;
            return r;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (left <= 0) return -1;
            int r = super.read(b, off, (int) Math.min(len, left));
            if (r > 0) left -= r;
            return r;
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
