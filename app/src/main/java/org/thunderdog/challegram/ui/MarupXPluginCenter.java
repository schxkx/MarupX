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
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local, declarative plugins. No executable code, networking or account access. */
final class MarupXPluginCenter {
  private static final String STORE = "marupx_plugins_v1";
  private static final int LIMIT = 32, MAX_SOURCE = 8192;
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

  private static JSONObject parse (String source) throws JSONException {
    if (source.length() > MAX_SOURCE) throw new JSONException("Plugin exceeds 8192 characters.");
    JSONObject input = new JSONObject(source);
    if (!(input.opt("api") instanceof Integer) || input.optInt("api") != 1)
      throw new JSONException("Only plugin API 1 is supported.");
    String id = input.getString("id"), name = input.getString("name");
    String button = input.getString("button"), action = input.getString("action");
    if (!id.matches("[a-zA-Z0-9._-]{1,48}") || name.trim().isEmpty() ||
        name.length() > 80 || button.trim().isEmpty() || button.length() > 80)
      throw new JSONException("Invalid ID, name or button label.");
    String value = input.optString("text", "");
    if (value.length() > 2048) throw new JSONException("Text is too long.");
    if (!"show_text".equals(action) && !"toggle_silent_send".equals(action) &&
        !"toggle_reaction_shortcut".equals(action))
      throw new JSONException("Unsupported action.");
    return new JSONObject().put("api", 1).put("id", id).put("name", name)
      .put("button", button).put("action", action).put("text", value).put("enabled", false);
  }

  private static String permission (JSONObject plugin) {
    switch (plugin.optString("action")) {
      case "toggle_silent_send": return "Change local silent-send preference";
      case "toggle_reaction_shortcut": return "Change local reaction shortcut preference";
      default: return "Display local text";
    }
  }

  private static void run (Context context, JSONObject plugin) {
    JSONArray current = installed(context);
    JSONObject active = null;
    for (int i = 0; i < current.length(); i++) {
      JSONObject item = current.optJSONObject(i);
      if (item != null && item.optString("id").equals(plugin.optString("id")) && item.optBoolean("enabled")) {
        active = item;
        break;
      }
    }
    if (active == null) return;
    final String action = active.optString("action");
    final String name = active.optString("name");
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
    button.setTextColor(0xff32fce2);
    button.setAllCaps(false);
    MarupXLoginArtwork.styleField(button);
    button.setOnClickListener(v -> action.run());
    panel.addView(button);
  }

  private static void importText (Context context, Dialog parent, Runnable back, boolean example) {
    EditText input = new EditText(context);
    input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE |
      android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setMinLines(6);
    input.setMaxLines(12);
    input.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(MAX_SOURCE)});
    input.setHint("Paste plugin JSON");
    if (example) input.setText(EXAMPLE);
    AlertDialog editor = new AlertDialog.Builder(context).setTitle(example ? "Create plugin" : "Import plugin JSON")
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
            show(context, back);
          }).show();
      } catch (JSONException e) {
        input.setError(e.getMessage());
      }
    }));
    editor.show();
  }

  static void show (Context context, Runnable back) {
    Dialog dialog = new Dialog(context);
    dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    ScrollView scroll = new ScrollView(context);
    LinearLayout panel = new LinearLayout(context);
    panel.setOrientation(LinearLayout.VERTICAL);
    int pad = Math.round(18 * context.getResources().getDisplayMetrics().density);
    panel.setPadding(pad, pad, pad, pad);
    GradientDrawable background = new GradientDrawable(
      GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xff102423, 0xff030707});
    background.setCornerRadius(pad);
    background.setStroke(Math.max(1, pad / 18), 0xaa32fce2);
    scroll.setBackground(background);
    scroll.addView(panel);
    panel.addView(text(context, "MarupX Plugin Center", 23));
    panel.addView(text(context, "Local API 1 · JSON only · No scripts or network access", 13));
    button(context, panel, "Import plugin JSON", () -> importText(context, dialog, back, false));
    button(context, panel, "Create plugin / example", () -> importText(context, dialog, back, true));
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
      toggle.setThumbTintList(android.content.res.ColorStateList.valueOf(0xff32fce2));
      panel.addView(toggle);
      panel.addView(text(context, permission(plugin), 12));
      Button action = new Button(context);
      action.setText(plugin.optString("button"));
      action.setAllCaps(false);
      action.setTextColor(0xff32fce2);
      MarupXLoginArtwork.styleField(action);
      action.setEnabled(toggle.isChecked());
      action.setOnClickListener(v -> run(context, plugin));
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
            dialog.dismiss();
            show(context, back);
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
