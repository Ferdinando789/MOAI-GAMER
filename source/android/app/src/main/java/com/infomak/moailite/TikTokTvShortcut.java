package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

final class TikTokTvShortcut {
    private static final String PACKAGE = "com.tiktoktv.app";
    private static final String RELEASE = "https://github.com/1mJoker/TikTokTV/releases/tag/build-126";

    private TikTokTvShortcut() {}

    static void open(Activity activity) {
        PackageManager packages = activity.getPackageManager();
        Intent launch = packages.getLeanbackLaunchIntentForPackage(PACKAGE);
        if (launch == null) launch = packages.getLaunchIntentForPackage(PACKAGE);
        if (launch != null) {
            try {
                activity.startActivity(launch);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // The app may have been disabled or removed.
            }
        }
        new AlertDialog.Builder(activity)
            .setTitle("TikTokTV")
            .setMessage("Instalá TikTokTV build 126 desde GitHub para abrirla en tu TV. Si tu TV no tiene navegador, podés descargarla en tu PC y pasarla al Streamer.")
            .setPositiveButton("Abrir descarga", (dialog, which) -> openRelease(activity))
            .setNegativeButton("Volver", null)
            .show();
    }

    private static void openRelease(Activity activity) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASE)));
        } catch (ActivityNotFoundException | SecurityException ignored) {
            Toast.makeText(activity, "Abrí github.com/1mJoker/TikTokTV en tu PC o celular.", Toast.LENGTH_LONG).show();
        }
    }
}
