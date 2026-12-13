package com.infomak.moailite;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

/** Android system installation result for an optional split of MOAI itself. */
public final class MoaiFlycastInstallReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!"com.infomak.moailite.FLYCAST_CORE_INSTALL_RESULT".equals(intent.getAction()))
            return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmation;
            if (Build.VERSION.SDK_INT >= 33)
                confirmation = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            else
                confirmation = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirmation != null) {
                confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { context.startActivity(confirmation); }
                catch (RuntimeException e) {
                    Toast.makeText(context, "Habilitá la confirmación de instalación desde Ajustes.", Toast.LENGTH_LONG).show();
                }
            }
            return;
        }
        if (status == PackageInstaller.STATUS_SUCCESS) {
            context.sendBroadcast(new Intent("com.infomak.moailite.FLYCAST_CORE_CHANGED")
                    .setPackage(context.getPackageName()));
            Toast.makeText(context,
                    MoaiFlycastCoreInstaller.isInstalled(context)
                        ? "Núcleo Flycast instalado. Ya podés elegir un juego en MOAI."
                        : "Núcleo Flycast desinstalado.",
                    Toast.LENGTH_LONG).show();
        } else {
            String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Toast.makeText(context, "No se instaló el núcleo: " +
                    (message == null ? "error " + status : message),
                    Toast.LENGTH_LONG).show();
        }
    }
}

