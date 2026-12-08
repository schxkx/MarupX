package org.thunderdog.challegram.telegram;

/** Pure local policy. No changes to server-side privacy or explicit read actions. */
public final class MarupXGhostPolicy {
  private MarupXGhostPolicy() {}
  public static boolean suppress(boolean eligible, boolean tile, boolean perChat, boolean globalScope) {
    return eligible && (tile || perChat || globalScope);
  }
  public static String chatKey(long owner, long chatId) {
    if (owner <= 0 || chatId == 0) throw new IllegalArgumentException("Invalid account or chat");
    return "read_" + owner + "_" + chatId;
  }
}
