package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

final class OpenTikTokShortcut {
    private static final String PACKAGE = "dev.yusuf.opentiktok";
    private static final String RELEASES = "https://github.com/y4z1c1/opentiktok/releases/latest";

    private OpenTikTokShortcut() {}

    static void open(Activity activity) {
        PackageManager packages = activity.getPackageManager();
        Intent launch = packages.getLeanbackLaunchIntentForPackage(PACKAGE);
        if (launch == null) launch = packages.getLaunchIntentForPackage(PACKAGE);
        if (launch != null) {
            try {
                activity.startActivity(launch);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // The external app may have been disabled or removed.
            }
        }
        new AlertDialog.Builder(activity)
            .setTitle("OpenTikTok")
            .setMessage("Instalá OpenTikTok desde GitHub para abrirlo en tu TV. También podés descargarlo en tu PC o celular y pasarlo al Streamer.")
            .setPositiveButton("Abrir GitHub", (dialog, which) -> openReleases(activity))
            .setNegativeButton("Cerrar", null)
            .show();
    }

    private static void openReleases(Activity activity) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES)));
        } catch (ActivityNotFoundException | SecurityException ignored) {
            Toast.makeText(activity, "Abrí github.com/y4z1c1/opentiktok en tu PC o celular.", Toast.LENGTH_LONG).show();
        }
    }
}
