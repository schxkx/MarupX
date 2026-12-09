package org.thunderdog.challegram.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import org.thunderdog.challegram.telegram.Tdlib;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local plugins with explicit sandbox execution and consent-bound read-only snapshots. */
final class MarupXPluginCenter {
  private static final String STORE = "marupx_plugins_v1";
  private static final int LIMIT = 32, MAX_SOURCE = 49152;
  private static final String EXAMPLE = "{\n  \"api\": 1,\n  \"id\": \"hello\",\n  \"name\": \"Hello MarupX\",\n  \"button\": \"Show greeting\",\n  \"action\": \"show_text\",\n  \"text\": \"Welcome to MarupX!\"\n}";

  private MarupXPluginCenter () {}

  private static SharedPreferences store (Context context) {
    return context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
  }

  private static JSONArray installed (Context context) {
    try {
      return new JSONArray(store(context).getString("installed", "[]"));
    } catch (JSONException e) {
      return new JSONArray();
    }
  }

  private static void save (Context context, JSONArray list) {
    store(context).edit().putString("installed", list.toString()).apply();
  }

  static JSONObject parse (String source) throws JSONException {
    if (source.length() > MAX_SOURCE) throw new JSONException("Plugin exceeds 49152 characters.");
    JSONObject input = new JSONObject(source);
    if (!(input.opt("api") instanceof Integer) || input.optInt("api") != 1)
      throw new JSONException("Only plugin API 1 is supported.");
    for (String key : new String[]{"id","name","button","action","text"}) {
      if (!(input.opt(key) instanceof String)) throw new JSONException("Invalid string field: " + key);
    }
    String id = input.getString("id"), name = input.getString("name");
    String button = input.getString("button"), action = input.getString("action");
    if (!id.matches("[a-zA-Z0-9._-]{1,48}") || name.trim().isEmpty() ||
        name.length() > 80 || button.trim().isEmpty() || button.length() > 80)
      throw new JSONException("Invalid ID, name or button label.");
    String value = input.optString("text", "");
    boolean script = "run_js".equals(action) || "run_ui".equals(action) || "run_profile_ui".equals(action) || "run_chat_ui".equals(action);
    if ((script || "show_text".equals(action)) && value.trim().isEmpty()) throw new JSONException("Empty script.");
    if (value.length() > (script ? 24576 : 2048)) throw new JSONException("Text is too long.");
    if (!script && !"show_text".equals(action) && !"toggle_silent_send".equals(action) &&
        !"toggle_reaction_shortcut".equals(action))
      throw new JSONException("Unsupported action.");
    return new JSONObject().put("api", 1).put("id", id).put("name", name)
      .put("button", button).put("action", action).put("text", value).put("enabled", false);
  }

  private static String permission (JSONObject plugin) {
    switch (plugin.optString("action")) {
      case "run_profile_ui": return "Read own profile ID and name with per-run confirmation";
      case "run_chat_ui": return "Read one selected cached chat ID, title and type with confirmation";
      case "run_ui": return "Execute isolated JavaScript; local UI and plugin state";
      case "run_js": return "Execute isolated JavaScript; display result only";
      case "toggle_silent_send": return "Change local silent-send preference";
      case "toggle_reaction_shortcut": return "Change local reaction shortcut preference";
      default: return "Display local text";
    }
  }

  private static void run (Context context, Tdlib tdlib, JSONObject plugin) {
    JSONArray current = installed(context);
    JSONObject active = null;
    for (int i = 0; i < current.length(); i++) {
      JSONObject item = current.optJSONObject(i);
      if (item != null && item.optString("id").equals(plugin.optString("id")) && item.optBoolean("enabled")) {
        active = item;
        break;
      }
    }
    if (active == null || store(context).getBoolean("safe_mode", false)) return;
    final String action = active.optString("action");
    final String name = active.optString("name");
    if ("run_profile_ui".equals(action) || "run_chat_ui".equals(action)) {
      MarupXTdlibPluginBridge.request(context, tdlib, name, active.optString("id"), active.optString("text"), action);
      return;
    }
    if ("run_js".equals(action) || "run_ui".equals(action)) {
      final String pluginId = active.optString("id");
      final boolean uiMode = "run_ui".equals(action);
      final String script = active.optString("text");
      new AlertDialog.Builder(context).setTitle("Run " + name + "?")
        .setMessage("Run this local JavaScript in a separate sandbox. No Telegram API access.")
        .setNegativeButton("Cancel", null).setPositiveButton("Run", (d, w) -> {
          try {
            Class.forName("org.thunderdog.challegram.ui.MarupXScriptRuntime")
              .getMethod("run", Context.class, String.class, String.class, String.class, boolean.class)
              .invoke(null, context, name, pluginId, script, uiMode);
          } catch (ReflectiveOperationException | LinkageError e) {
            store(context).edit().putString("last_error", name + ": runtime unavailable (" + e.getClass().getSimpleName() + ")").apply();
            Toast.makeText(context, "JavaScript runtime unavailable in this build.", Toast.LENGTH_LONG).show();
          }
        }).show();
      return;
    }
    if ("show_text".equals(action)) {
      new AlertDialog.Builder(context).setTitle(name).setMessage(active.optString("text"))
        .setPositiveButton("OK", null).show();
      store(context).edit().putString("last_run", name + ": displayed text").apply();
      return;
    }
    final String key;
    if ("toggle_silent_send".equals(action)) key = "silent_send_default";
    else if ("toggle_reaction_shortcut".equals(action)) key = "hide_reaction_shortcut";
    else return;
    SharedPreferences prefs = context.getSharedPreferences("marupx_settings", Context.MODE_PRIVATE);
    boolean next = !prefs.getBoolean(key, false);
    new AlertDialog.Builder(context).setTitle(name)
      .setMessage(permission(active) + ": " + (next ? "ON" : "OFF"))
      .setNegativeButton("Cancel", null).setPositiveButton("Apply", (d, w) -> {
        if (store(context).getBoolean("safe_mode", false)) return;
        prefs.edit().putBoolean(key, next).apply();
        store(context).edit().putString("last_run", name + ": " + key + " = " + next).apply();
        Toast.makeText(context, "Saved. Reopen chats if needed.", Toast.LENGTH_SHORT).show();
      }).show();
  }

  private static TextView text (Context context, String value, int size) {
    TextView view = new TextView(context);
    view.setText(value);
    view.setTextSize(size);
    view.setTextColor(0xffd5eeee);
    return view;
  }

  private static void button (Context context, LinearLayout panel, String title, Runnable action) {
    Button button = new Button(context);
    button.setText(title);
    button.setTextColor(org.thunderdog.challegram.theme.MarupXGlass.accent());
    button.setAllCaps(false);
    MarupXLoginArtwork.styleField(button);
    button.setOnClickListener(v -> action.run());
    panel.addView(button);
  }

  private static void importText (Context context, Tdlib tdlib, Dialog parent, Runnable back, String seed) {
    EditText input = new EditText(context);
    input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE |
      android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setMinLines(6);
    input.setMaxLines(12);
    input.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(MAX_SOURCE)});
    input.setHint("Paste plugin JSON");
    if (seed != null) input.setText(seed);
    AlertDialog editor = new AlertDialog.Builder(context).setTitle(seed != null ? "Review plugin" : "Import plugin JSON")
      .setView(input).setNegativeButton("Cancel", null).setPositiveButton("Review", null).create();
    editor.setOnShowListener(d -> editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
      try {
        JSONObject plugin = parse(input.getText().toString());
        JSONArray list = installed(context);
        if (list.length() >= LIMIT) throw new JSONException("Maximum 32 plugins.");
        for (int i = 0; i < list.length(); i++) {
          JSONObject item = list.optJSONObject(i);
          if (item != null && item.optString("id").equals(plugin.optString("id")))
            throw new JSONException("Plugin ID already installed. Remove it first.");
        }
        new AlertDialog.Builder(context).setTitle("Install " + plugin.optString("name") + "?")
          .setMessage("API 1 · Disabled by default\nPermission: " + permission(plugin))
          .setNegativeButton("Cancel", null).setPositiveButton("Install", (confirm, which) -> {
            JSONArray fresh = installed(context);
            if (fresh.length() >= LIMIT) return;
            for (int i = 0; i < fresh.length(); i++) {
              JSONObject item = fresh.optJSONObject(i);
              if (item != null && item.optString("id").equals(plugin.optString("id"))) return;
            }
            fresh.put(plugin);
            save(context, fresh);
            editor.dismiss();
            parent.dismiss();
            show(context, tdlib, back);
          }).show();
      } catch (JSONException e) {
        store(context).edit().putString("last_error", "Import: " + e.getMessage()).apply();
        input.setError(e.getMessage());
      }
    }));
    editor.show();
  }

  static void show (Context context, Tdlib tdlib, Runnable back) {
    Dialog dialog = new Dialog(context);
    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    ScrollView scroll = new ScrollView(context);
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    int pad = Math.round(18 * context.getResources().getDisplayMetrics().density);
    panel.setPadding(pad, pad, pad, pad);
    GradientDrawable background = org.thunderdog.challegram.theme.MarupXGlass.surface(context.getResources().getDisplayMetrics().density, 26f, true);
    scroll.setBackground(background);
    scroll.addView(panel);
    panel.addView(text(context, "MarupX Plugin Center", 23));
    panel.addView(text(context, "Local API 1 · JSON manifests · Experimental JavaScript on latest builds", 13));
    button(context, panel, "Import plugin JSON", () -> importText(context, tdlib, dialog, back, null));
    button(context, panel, "Create plugin / example", () -> importText(context, tdlib, dialog, back, EXAMPLE));
    button(context, panel, "Online Plugin Marketplace (risk)", () ->
      MarupXOnlineCatalog.open(context, json -> { if (dialog.isShowing()) importText(context, tdlib, dialog, back, json); }));
    button(context, panel, "Plugin Catalog (offline)", () -> {
      final String[] entries = {"{\"api\":1,\"id\":\"catalog.hello\",\"name\":\"Hello MarupX\",\"button\":\"Show greeting\",\"action\":\"show_text\",\"text\":\"Welcome to MarupX!\"}",
        "{\"api\":1,\"id\":\"catalog.silent\",\"name\":\"Silent Send\",\"button\":\"Change silent send\",\"action\":\"toggle_silent_send\",\"text\":\"\"}",
        "{\"api\":1,\"id\":\"catalog.reactions\",\"name\":\"Reaction Shortcut\",\"button\":\"Change reaction shortcut\",\"action\":\"toggle_reaction_shortcut\",\"text\":\"\"}",
        "{\"api\":1,\"id\":\"catalog.calc\",\"name\":\"Calculator demo\",\"button\":\"Calculate 1–10\",\"action\":\"run_js\",\"text\":\"String(Array.from({length:10},(_,i)=>i+1).reduce((a,b)=>a+b,0))\"}",
        "{\"api\":1,\"id\":\"catalog.ui\",\"name\":\"Counter · custom plugin page\",\"button\":\"Open plugin page\",\"action\":\"run_ui\",\"text\":\"let count = typeof input.state === 'number' ? input.state : 0; if (input.event === 'increment') count++; if(input.event === 'reset') count=0; return {title:'My counter',text:'Count: '+count,state:count,buttons:[{label:'Add 1',event:'increment'},{label:'Reset',event:'reset'}]};\"}",
        "{\"api\":1,\"id\":\"catalog.profile\",\"name\":\"Own profile snapshot\",\"button\":\"Review profile data\",\"action\":\"run_profile_ui\",\"text\":\"return {title:'Profile',text:input.telegram.firstName+' '+input.telegram.lastName+' · '+input.telegram.id,buttons:[]};\"}",
        "{\"api\":1,\"id\":\"catalog.chat\",\"name\":\"Chat snapshot\",\"button\":\"Review chat data\",\"action\":\"run_chat_ui\",\"text\":\"return {title:'Chat',text:input.telegram.title+' · '+input.telegram.id+' · '+input.telegram.chatType,buttons:[]};\"}"};
      new AlertDialog.Builder(context).setTitle("Bundled plugins").setItems(new String[] {"Hello MarupX", "Silent Send", "Reaction Shortcut", "Calculator demo", "Counter · custom plugin page", "Own profile snapshot", "Chat snapshot"},
        (d, which) -> importText(context, tdlib, dialog, back, entries[which])).setNegativeButton("Close", null).show();
    });
    Switch developer = new Switch(context);
    developer.setText("Developer mode · local tools");
    developer.setTextColor(Color.WHITE);
    developer.setChecked(store(context).getBoolean("developer_mode", false));
    panel.addView(developer);
    developer.setOnCheckedChangeListener((v, checked) -> {
      store(context).edit().putBoolean("developer_mode", checked).apply();
      dialog.dismiss();
      show(context, tdlib, back);
    });
    if (developer.isChecked()) {
      panel.addView(text(context, "Developer tools retain sandbox and permission checks.", 13));
      button(context, panel, "SDK · API 1 reference", () -> new AlertDialog.Builder(context)
        .setTitle("MarupX SDK API 1")
        .setMessage("JSON fields: api, id, name, button, action, text. Actions: show_text, run_js, run_ui, run_profile_ui, run_chat_ui, toggle_silent_send, toggle_reaction_shortcut. Imported plugins start disabled. No unrestricted Telegram or Java access.")
        .setPositiveButton("OK", null).show());
      button(context, panel, "Reload installed plugin list", () -> {
        dialog.dismiss();
        show(context, tdlib, back);
      });
      button(context, panel, "Debug log · last error", () -> new AlertDialog.Builder(context)
        .setTitle("Plugin diagnostics")
        .setMessage("Last error: " + store(context).getString("last_error", "None") + "\nLast action: " + store(context).getString("last_run", "None"))
        .setNeutralButton("Clear", (d,w) -> store(context).edit().remove("last_error").remove("last_run").apply())
        .setPositiveButton("OK", null).show());
      button(context, panel, "Runtime history", () -> {
        StringBuilder history = new StringBuilder();
        try {
          JSONArray entries = new JSONArray(store(context).getString("runtime_log", "[]"));
          for (int j=entries.length()-1;j>=0;j--) history.append(entries.optString(j)).append("\n\n");
        } catch (JSONException ignored) {}
        new AlertDialog.Builder(context).setTitle("Runtime history · last 50 events")
          .setMessage(history.length()==0?"No runtime events.":history.toString())
          .setNeutralButton("Clear",(d,w)->store(context).edit().remove("runtime_log").apply())
          .setPositiveButton("OK",null).show();
      });
      button(context, panel, "Layout SDK example", () -> importText(context, tdlib, dialog, back,
        "{\"api\":1,\"id\":\"layout.demo\",\"name\":\"Layout demo\",\"button\":\"Open layout\",\"action\":\"run_ui\",\"text\":\"return {title:'Layout',text:'Native controls',elements:[{type:'heading',text:'Progress'},{type:'progress',value:75},{type:'divider'},{type:'text',text:'Example'}],buttons:[]};\"}"));
      button(context, panel, "Plugin permissions", () -> {
        JSONArray plugins = installed(context);
        StringBuilder report = new StringBuilder();
        for (int j = 0; j < plugins.length(); j++) {
          JSONObject item = plugins.optJSONObject(j);
          if (item != null) report.append(item.optString("name")).append(": ").append(permission(item)).append("\n\n");
        }
        new AlertDialog.Builder(context).setTitle("Declared permissions")
          .setMessage(report.length() == 0 ? "No installed plugins." : report.toString())
          .setPositiveButton("OK", null).show();
      });
    }
    Switch safeMode = new Switch(context);
    safeMode.setText("Safe mode · block plugin actions");
    safeMode.setTextColor(Color.WHITE);
    safeMode.setChecked(store(context).getBoolean("safe_mode", false));
    safeMode.setOnCheckedChangeListener((v, checked) -> store(context).edit().putBoolean("safe_mode", checked).apply());
    panel.addView(safeMode);
    JSONArray list = installed(context);
    panel.addView(text(context, "Installed plugins (" + list.length() + ")", 17));
    for (int i = 0; i < list.length(); i++) {
      final int index = i;
      JSONObject plugin = list.optJSONObject(i);
      if (plugin == null) continue;
      Switch toggle = new Switch(context);
      toggle.setText(plugin.optString("name"));
      toggle.setTextColor(Color.WHITE);
      toggle.setChecked(plugin.optBoolean("enabled"));
      toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(org.thunderdog.challegram.theme.MarupXGlass.accent()));
      panel.addView(toggle);
      panel.addView(text(context, permission(plugin), 12));
      Button action = new Button(context);
      action.setText(plugin.optString("button"));
      action.setAllCaps(false);
      action.setTextColor(org.thunderdog.challegram.theme.MarupXGlass.accent());
      MarupXLoginArtwork.styleField(action);
      action.setEnabled(toggle.isChecked());
      action.setOnClickListener(v -> run(context, tdlib, plugin));
      panel.addView(action);
      toggle.setOnCheckedChangeListener((v, checked) -> {
        try {
          plugin.put("enabled", checked);
          save(context, list);
          action.setEnabled(checked);
        } catch (JSONException e) {
          Toast.makeText(context, "Could not save plugin.", Toast.LENGTH_SHORT).show();
        }
      });
      button(context, panel, "Remove " + plugin.optString("name"), () ->
        new AlertDialog.Builder(context).setTitle("Remove plugin?")
          .setNegativeButton("Cancel", null).setPositiveButton("Remove", (d, w) -> {
            JSONArray remaining = new JSONArray();
            for (int j = 0; j < list.length(); j++) if (j != index) remaining.put(list.opt(j));
            save(context, remaining);
            store(context).edit().remove("state:" + plugin.optString("id")).apply();
            dialog.dismiss();
            show(context, tdlib, back);
          }).show());
    }
    panel.addView(text(context, "Last action: " + store(context).getString("last_run", "None"), 12));
    button(context, panel, "Back to MarupX", () -> { dialog.dismiss(); back.run(); });
    dialog.setOnCancelListener(d -> back.run());
    dialog.setContentView(scroll);
    dialog.show();
    if (dialog.getWindow() != null) {
      dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
      android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
      dialog.getWindow().setLayout(Math.min(metrics.widthPixels - 2 * pad, pad * 25),
        Math.min(metrics.heightPixels - 2 * pad, pad * 42));
    }
  }
}
