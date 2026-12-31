package id.epin.app;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/** Tombol Start/Stop asisten suara di panel notifikasi. */
public class SuaraTile extends TileService {
    private void gambar() {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(SuaraService.jalan(this) ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Asisten Epin");
        t.updateTile();
    }

    @Override
    public void onStartListening() {
        gambar();
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @SuppressWarnings("deprecation")
    @Override
    public void onClick() {
        if (SuaraService.jalan(this)) {
            SuaraService.matikan(this);
            gambar();
            return;
        }
        // Mikrofon hanya boleh dinyalakan dari layar, jadi aplikasinya dibuka
        Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(i);
        }
    }
}
