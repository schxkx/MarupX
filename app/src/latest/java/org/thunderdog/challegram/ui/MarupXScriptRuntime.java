package org.thunderdog.challegram.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import androidx.javascriptengine.IsolateStartupParameters;
import androidx.javascriptengine.JavaScriptIsolate;
import androidx.javascriptengine.JavaScriptSandbox;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Each explicit invocation runs in its own short-lived sandbox. No Java bridge. */
public final class MarupXScriptRuntime {
  private static final AtomicBoolean BUSY = new AtomicBoolean();
  private MarupXScriptRuntime () {}
  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("marupx_plugins_v1", Context.MODE_PRIVATE);
  }
  private static synchronized void log(Context c, String id, String stage) {
    // Store metadata only; never plugin output or Telegram snapshots.
    JSONArray entries;
    try { entries = new JSONArray(prefs(c).getString("runtime_log","[]")); }
    catch (JSONException e) { entries = new JSONArray(); }
    JSONArray next = new JSONArray();
    for(int i=Math.max(0,entries.length()-49);i<entries.length();i++) next.put(entries.opt(i));
    next.put(System.currentTimeMillis()+" · "+id+" · "+stage);
    prefs(c).edit().putString("runtime_log",next.toString()).apply();
  }
  private static boolean enabled(Context c, String id, String source, String mode) {
    if (prefs(c).getBoolean("safe_mode", false)) return false;
    try {
      JSONArray all = new JSONArray(prefs(c).getString("installed", "[]"));
      for (int i = 0; i < all.length(); i++) {
        JSONObject p = all.optJSONObject(i);
        if (p != null && id.equals(p.optString("id")) && p.optBoolean("enabled") &&
            source.equals(p.optString("text")) && mode.equals(p.optString("action"))) return true;
      }
    } catch (JSONException ignored) {}
    return false;
  }
  public static void run(Context c, String name, String id, String source, boolean ui) {
    invoke(c, name, id, source, ui, "open", ui ? "run_ui" : "run_js", "null", null);
  }
  public static void runTdlib(Context c, String name, String id, String source, String mode, String snapshot) {
    if (!("run_profile_ui".equals(mode) || "run_chat_ui".equals(mode)) || snapshot.length() > 4096) return;
    invoke(c, name, id, source, true, "open", mode, snapshot, "null");
  }
  private static void invoke(Context c, String name, String id, String source, boolean ui, String event, String mode, String snapshot, String temporaryState) {
    if (source.length() > 24576 || source.trim().isEmpty() || !enabled(c, id, source, mode)) {
      log(c,id,"Invocation rejected");
      Toast.makeText(c,"Plugin disabled or invalid.",Toast.LENGTH_SHORT).show();
      return;
    }
    if (!BUSY.compareAndSet(false, true)) {
      log(c,id,"Busy: invocation rejected");
      Toast.makeText(c, "Another plugin is running.", Toast.LENGTH_SHORT).show(); return;
    }
    log(c,id,"Started");
    String state = temporaryState == null ? prefs(c).getString("state:" + id, "null") : temporaryState;
    String script = ui ? "JSON.stringify((function(input){\n\"use strict\";\n" + source +
      "\n})({event:" + JSONObject.quote(event) + ",state:JSON.parse(" + JSONObject.quote(state) + "),telegram:JSON.parse(" + JSONObject.quote(snapshot) + ")}))" : source;
    Handler main = new Handler(Looper.getMainLooper());
    new Thread(() -> {
      JavaScriptSandbox sandbox = null;
      ListenableFuture<JavaScriptSandbox> connection = null;
      String output = ""; boolean success = false;
      try {
        if (!JavaScriptSandbox.isSupported()) throw new IllegalStateException("Update Android System WebView; sandbox unavailable.");
        connection = JavaScriptSandbox.createConnectedInstanceAsync(c.getApplicationContext());
        sandbox = connection.get(10, TimeUnit.SECONDS);
        if (!sandbox.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_ISOLATE_MAX_HEAP_SIZE) ||
            !sandbox.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_EVALUATE_WITHOUT_TRANSACTION_LIMIT))
          throw new IllegalStateException("Required sandbox limits unavailable.");
        IsolateStartupParameters limits = new IsolateStartupParameters();
        limits.setMaxHeapSizeBytes(32L * 1024 * 1024);
        limits.setMaxEvaluationReturnSizeBytes(8192);
        JavaScriptIsolate isolate = sandbox.createIsolate(limits);
        output = isolate.evaluateJavaScriptAsync(script).get(2, TimeUnit.SECONDS);
        success = true;
        log(c,id,"Evaluation completed");
      } catch (Exception | LinkageError e) {
        log(c,id,"Evaluation failed: "+e.getClass().getSimpleName());
        output = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
      } finally {
        if (sandbox != null) {
          try { sandbox.close(); } catch (Exception ignored) {} finally { BUSY.set(false); }
        } else if (connection != null) {
          final ListenableFuture<JavaScriptSandbox> late = connection;
          late.addListener(() -> {
            try { late.get().close(); } catch (Exception ignored) {} finally { BUSY.set(false); }
          }, Runnable::run);
        } else BUSY.set(false);
      }
      final String result = output == null ? "" : output;
      final boolean ok = success;
      main.post(() -> {
        if (!(c instanceof Activity) || ((Activity)c).isFinishing() || ((Activity)c).isDestroyed() || !enabled(c,id,source,mode)) return;
        try {
          if (!ok) throw new IllegalStateException(result);
          if (ui) showUi(c, name, id, source, result, mode, snapshot, temporaryState);
          else new AlertDialog.Builder(c).setTitle(name + " · Result").setMessage(cut(result,2048)).setPositiveButton("OK",null).show();
          prefs(c).edit().putString("last_run", name + ": JavaScript completed").apply();
        } catch (Exception e) {
          log(c,id,"UI/result failed: "+e.getClass().getSimpleName());
          String error = cut(String.valueOf(e.getMessage()), 512);
          prefs(c).edit().putString("last_run", name + ": JavaScript failed").putString("last_error", name + ": " + e.getClass().getSimpleName()).apply();
          new AlertDialog.Builder(c).setTitle(name + " · Error").setMessage(error).setPositiveButton("OK",null).show();
        }
      });
    }, "MarupX-JavaScript").start();
  }
  private static String serialize(Object value) { String a = new JSONArray().put(value).toString(); return a.substring(1,a.length()-1); }
  private static String cut(String s, int max) { return s.substring(0, Math.min(max,s.length())); }
  private static void showUi(Context c, String name, String id, String source, String result, String mode, String snapshot, String temporaryState) throws JSONException {
    if (result.length() > 8192) throw new JSONException("Output exceeds limit.");
    JSONObject screen = new JSONObject(result);
    Object rawTitle = screen.opt("title"), rawText = screen.opt("text");
    if (!(rawTitle instanceof String) || !(rawText instanceof String)) throw new JSONException("title and text must be strings.");
    JSONArray elements = screen.optJSONArray("elements");
    if (screen.has("elements") && elements == null) throw new JSONException("elements must be an array.");
    if (elements != null && elements.length()>12) throw new JSONException("Maximum twelve layout elements.");
    if (elements != null) for(int i=0;i<elements.length();i++){
      JSONObject el=elements.getJSONObject(i);
      String type=el.getString("type");
      if (!("heading".equals(type)||"text".equals(type)||"divider".equals(type)||"progress".equals(type))) throw new JSONException("Unsupported layout element.");
      if ("progress".equals(type) && (el.getInt("value")<0||el.getInt("value")>100)) throw new JSONException("Progress must be 0–100.");
      if (("heading".equals(type)||"text".equals(type)) && el.getString("text").length()>1024) throw new JSONException("Layout text too long.");
    }
    JSONArray buttons = screen.optJSONArray("buttons");
    if (screen.has("buttons") && buttons == null) throw new JSONException("buttons must be an array.");
    int n = buttons == null ? 0 : buttons.length();
    if (n > 6) throw new JSONException("Maximum six buttons.");
    String[] labels = new String[n], events = new String[n];
    for (int i=0;i<n;i++) {
      JSONObject b = buttons.getJSONObject(i);
      if (!(b.opt("label") instanceof String) || !(b.opt("event") instanceof String)) throw new JSONException("Invalid button fields.");
      labels[i] = b.getString("label"); events[i] = b.getString("event");
      if (labels[i].trim().isEmpty() || labels[i].length() > 60 || !events[i].matches("[a-zA-Z0-9._-]{1,48}") || "open".equals(events[i]))
        throw new JSONException("Invalid button.");
    }
    String next = screen.has("state") ? serialize(screen.get("state")) : (temporaryState == null ? prefs(c).getString("state:"+id,"null") : temporaryState);
    if (next.length() > 2048) throw new JSONException("State too large.");
    if (temporaryState == null) prefs(c).edit().putString("state:"+id,next).apply();
    AlertDialog.Builder builder = new AlertDialog.Builder(c).setTitle(name + " · " + cut((String)rawTitle,80)).setNegativeButton("Close",null);
    if (n == 0 && elements == null) builder.setMessage(cut((String)rawText,2048));
    if (n > 0 || elements != null) {
      android.widget.LinearLayout panel = new android.widget.LinearLayout(c);
      panel.setOrientation(android.widget.LinearLayout.VERTICAL);
      int pad = Math.round(16*c.getResources().getDisplayMetrics().density); panel.setPadding(pad,pad,pad,pad);
      android.widget.TextView body = new android.widget.TextView(c); body.setText(cut((String)rawText,2048)); panel.addView(body);
      if(elements!=null) for(int i=0;i<elements.length();i++){
        JSONObject el=elements.getJSONObject(i);
        switch(el.getString("type")){
          case "divider": android.view.View line=new android.view.View(c);line.setBackgroundColor(0xff4a535b);panel.addView(line,new android.widget.LinearLayout.LayoutParams(-1,Math.max(1,pad/16)));break;
          case "progress": android.widget.ProgressBar progress=new android.widget.ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(el.getInt("value"));panel.addView(progress);break;
          default: android.widget.TextView text=new android.widget.TextView(c);text.setText(el.getString("text"));text.setTextSize("heading".equals(el.getString("type"))?20:15);text.setPadding(0,pad/2,0,pad/2);panel.addView(text);
        }
      }
      android.widget.ScrollView scroll = new android.widget.ScrollView(c); scroll.addView(panel);
      AlertDialog dialog = new AlertDialog.Builder(c).setTitle(name + " · " + cut((String)rawTitle,80)).setView(scroll).setNegativeButton("Close",null).create();
      for (int i=0;i<n;i++) { final int index=i; android.widget.Button b=new android.widget.Button(c); b.setText(labels[i]); b.setAllCaps(false); b.setOnClickListener(v->{dialog.dismiss();invoke(c,name,id,source,true,events[index],mode,snapshot,temporaryState == null ? null : next);}); panel.addView(b); }
      dialog.show();
    } else builder.show();
  }
}
