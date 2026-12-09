package org.thunderdog.challegram.ui;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONObject;

/** Explicit fetch of this project's public catalog, never automatic installation. */
final class MarupXOnlineCatalog {
  private static final String URL_STRING = "https://raw.githubusercontent.com/schxkx/MarupX/main/tools/marupx-plugins/catalog.json";
  private static final int LIMIT = 131072;
  interface Selected { void review(String json); }
  private MarupXOnlineCatalog() {}
  static void open(Context c, Selected selected) {
    new AlertDialog.Builder(c).setTitle("Online Plugin Marketplace (risk)")
      .setMessage("Fetch the public MarupX catalog from GitHub? GitHub receives your IP address. Catalog contents may change. Plugins are reviewed manually and installed disabled; no automatic execution.")
      .setNegativeButton("Cancel", null).setPositiveButton("Fetch", (d,w) -> fetch(c, selected)).show();
  }
  private static final java.util.concurrent.atomic.AtomicBoolean FETCHING = new java.util.concurrent.atomic.AtomicBoolean();
  private static void fetch(Context c, Selected selected) {
    if (!FETCHING.compareAndSet(false,true)) { android.widget.Toast.makeText(c,"Catalog is loading",android.widget.Toast.LENGTH_SHORT).show(); return; }
    Handler main = new Handler(Looper.getMainLooper());
    new Thread(() -> {
      HttpsURLConnection conn = null;
      try {
        conn = (HttpsURLConnection)new URL(URL_STRING).openConnection();
        conn.setInstanceFollowRedirects(false); conn.setConnectTimeout(8000); conn.setReadTimeout(8000);
        conn.setUseCaches(false); conn.setRequestProperty("Accept", "application/json");
        if (conn.getResponseCode() != 200) throw new IllegalStateException("Catalog unavailable");
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (InputStream in = conn.getInputStream()) {
          byte[] chunk = new byte[4096]; int n;
          while ((n = in.read(chunk)) != -1) { if (data.size() + n > LIMIT) throw new IllegalStateException("Catalog too large"); data.write(chunk,0,n); }
        }
        JSONArray catalog = new JSONArray(data.toString("UTF-8"));
        if (catalog.length() == 0 || catalog.length() > 32) throw new IllegalStateException("Invalid catalog size");
        final String[] names = new String[catalog.length()], entries = new String[catalog.length()];
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        for (int i=0;i<catalog.length();i++) {
          JSONObject item=MarupXPluginCenter.parse(catalog.getJSONObject(i).toString());
          String id=item.getString("id"), name=item.getString("name");
          if (!id.matches("[a-zA-Z0-9._-]{1,48}") || !ids.add(id) || name.trim().isEmpty() || name.length()>80 || item.optInt("api")!=1) throw new IllegalStateException("Invalid catalog entry");
          entries[i]=item.toString(); if(entries[i].length()>49152) throw new IllegalStateException("Plugin too large");
          names[i]=name+" · "+id;
        }
        main.post(() -> { if (!active(c)) return; new AlertDialog.Builder(c).setTitle("MarupX online catalog · review required").setItems(names,(d,w)->selected.review(entries[w])).setNegativeButton("Close",null).show(); });
      } catch(Exception e) {
        main.post(() -> { if(active(c)) new AlertDialog.Builder(c).setTitle("Catalog unavailable").setMessage("Unable to load or validate the catalog. No plugin was installed.").setPositiveButton("OK",null).show(); });
      } finally { if(conn!=null)conn.disconnect(); FETCHING.set(false); }
    },"MarupX-Catalog").start();
  }
  private static boolean active(Context c) { return c instanceof Activity && !((Activity)c).isFinishing() && !((Activity)c).isDestroyed(); }
}
