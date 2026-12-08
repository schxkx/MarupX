package org.thunderdog.challegram.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.EditText;
import android.widget.Toast;
import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.telegram.Tdlib;
import org.json.JSONObject;
import org.json.JSONException;

/** Explicit, local, read-only snapshot. No raw RPC, sessions or authentication access. */
final class MarupXTdlibPluginBridge {
  private MarupXTdlibPluginBridge () {}

  static void request(Context c, Tdlib tdlib, String pluginName, String id, String source, String mode) {
    final long owner = tdlib.myUserId();
    if (owner <= 0) { unavailable(c); return; }
    if ("run_profile_ui".equals(mode)) {
      TdApi.User user = tdlib.myUser();
      if (user == null || user.id != owner) { unavailable(c); return; }
      try {
        JSONObject snapshot = new JSONObject().put("kind", "profile").put("id", Long.toString(user.id))
          .put("firstName", bounded(user.firstName)).put("lastName", bounded(user.lastName));
        review(c, tdlib, owner, pluginName, id, source, mode, snapshot);
      } catch (JSONException e) { unavailable(c); }
    } else if ("run_chat_ui".equals(mode)) {
      EditText field = new EditText(c);
      field.setSingleLine(true);
      field.setHint("Chat ID (including minus sign)");
      field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
      new AlertDialog.Builder(c).setTitle("Choose one cached chat")
        .setMessage("Enter a chat ID. Secret and protected chats are excluded.").setView(field)
        .setNegativeButton("Cancel", null).setPositiveButton("Review", (d, w) -> {
          if (owner != tdlib.myUserId()) { unavailable(c); return; }
          try {
            long chatId = Long.parseLong(field.getText().toString().trim());
            TdApi.Chat chat = tdlib.chat(chatId);
            if (chat == null || chat.type == null || chat.hasProtectedContent || chat.type.getConstructor() == TdApi.ChatTypeSecret.CONSTRUCTOR) {
              unavailable(c); return;
            }
            String kind;
            switch (chat.type.getConstructor()) {
              case TdApi.ChatTypePrivate.CONSTRUCTOR: kind = "private"; break;
              case TdApi.ChatTypeBasicGroup.CONSTRUCTOR: kind = "group"; break;
              case TdApi.ChatTypeSupergroup.CONSTRUCTOR: kind = ((TdApi.ChatTypeSupergroup) chat.type).isChannel ? "channel" : "supergroup"; break;
              default: unavailable(c); return;
            }
            JSONObject snapshot = new JSONObject().put("kind", "chat").put("id", Long.toString(chat.id))
              .put("title", bounded(chat.title)).put("chatType", kind);
            review(c, tdlib, owner, pluginName, id, source, mode, snapshot);
          } catch (NumberFormatException | JSONException e) { unavailable(c); }
        }).show();
    }
  }

  private static String bounded(String value) { return value == null ? "" : value.substring(0, Math.min(256, value.length())); }
  private static void unavailable(Context c) { Toast.makeText(c, "Data unavailable or chat not supported.", Toast.LENGTH_SHORT).show(); }
  private static void review(Context c, Tdlib tdlib, long owner, String name, String id, String source, String mode, JSONObject snapshot) {
    new AlertDialog.Builder(c).setTitle("Share local data with " + name + "?")
      .setMessage("Only the following snapshot is passed to the plugin. Snapshot state is temporary. No network or raw Telegram access.\n\n" + snapshot.toString())
      .setNegativeButton("Cancel", null).setPositiveButton("Allow this run", (d, w) -> {
        if (owner != tdlib.myUserId()) { unavailable(c); return; }
        try {
          Class.forName("org.thunderdog.challegram.ui.MarupXScriptRuntime")
            .getMethod("runTdlib", Context.class, String.class, String.class, String.class, String.class, String.class)
            .invoke(null, c, name, id, source, mode, snapshot.toString());
        } catch (ReflectiveOperationException | LinkageError e) { Toast.makeText(c, "Script runtime unavailable.", Toast.LENGTH_LONG).show(); }
      }).show();
  }
}
