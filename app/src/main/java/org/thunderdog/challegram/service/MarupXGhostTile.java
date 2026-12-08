package org.thunderdog.challegram.service;
import android.annotation.TargetApi;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Android 7+ quick tile for automatic read suppression only. */
@TargetApi(24)
public final class MarupXGhostTile extends TileService {
  private SharedPreferences prefs() { return getSharedPreferences("marupx_settings", Context.MODE_PRIVATE); }
  private void update() {
    Tile tile = getQsTile(); if (tile == null) return;
    tile.setLabel("Ghost reads (risk)");
    tile.setState(prefs().getBoolean("ghost_tile_reads", false) ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
    tile.updateTile();
  }
  @Override public void onStartListening() { super.onStartListening(); update(); }
  @Override public void onClick() {
    super.onClick();
    unlockAndRun(() -> { SharedPreferences p = prefs(); p.edit().putBoolean("ghost_tile_reads", !p.getBoolean("ghost_tile_reads", false)).apply(); update(); });
  }
}
