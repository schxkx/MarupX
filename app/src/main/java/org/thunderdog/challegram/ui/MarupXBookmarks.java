/* MarupX local bookmarks, inspired by XGram. GPL-3.0-or-later. */
package org.thunderdog.challegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class MarupXBookmarks {
  private MarupXBookmarks () {}
  private static SharedPreferences prefs(Context context) {
    return context.getSharedPreferences("marupx_bookmarks_v1", Context.MODE_PRIVATE);
  }
  private static String key(long account) { return "account_" + account; }
  private static String entry(long chatId, long messageId) { return chatId + ":" + messageId; }
  static long[] parse(String value) {
    if (value == null) return null;
    String[] parts = value.split(":", -1);
    if (parts.length != 2) return null;
    try {
      long chat = Long.parseLong(parts[0]), message = Long.parseLong(parts[1]);
      return chat != 0 && message > 0 ? new long[] {chat, message} : null;
    } catch (NumberFormatException invalid) { return null; }
  }
  static synchronized boolean contains(Context context, long account, long chat, long message) {
    if (account <= 0) return false;
    return prefs(context).getStringSet(key(account), Collections.emptySet()).contains(entry(chat, message));
  }
  static synchronized boolean toggle(Context context, long account, long chat, long message) {
    if (account <= 0) return false;
    String value = entry(chat, message);
    if (parse(value) == null) return false;
    SharedPreferences p = prefs(context);
    Set<String> copy = new HashSet<>(p.getStringSet(key(account), Collections.emptySet()));
    boolean added = !copy.remove(value);
    if (added) copy.add(value);
    p.edit().putStringSet(key(account), copy).apply();
    return added;
  }
  static synchronized void remove(Context context, long account, String value) {
    if (account <= 0) return;
    SharedPreferences p = prefs(context);
    Set<String> copy = new HashSet<>(p.getStringSet(key(account), Collections.emptySet()));
    copy.remove(value);
    p.edit().putStringSet(key(account), copy).apply();
  }
  static synchronized List<String> list(Context context, long account) {
    List<String> result = new ArrayList<>();
    if (account <= 0) return result;
    for (String value : prefs(context).getStringSet(key(account), Collections.emptySet())) {
      if (parse(value) != null) result.add(value);
    }
    Collections.sort(result);
    return result;
  }
}
