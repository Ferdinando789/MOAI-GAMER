package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Launches PPSSPP in MOAI's own :psp process once its verified runtime is ready. */
public final class MoaiPspActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView status;
    private Button open, back;
    private ProgressBar progress;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Appearance.theme(this);
        ScreenCalibration.fullscreen(this);

        LinearLayout root = MoaiArcadeUi.screen(this);
        int horizontal = u(30) + ScreenCalibration.horizontal(this);
        int vertical = u(24) + ScreenCalibration.vertical(this);
        root.setPadding(horizontal, vertical, horizontal, vertical);
        root.addView(MoaiArcadeUi.brand(this, "ARCADE / PSP", null), -1, u(54));
        root.addView(MoaiArcadeUi.text(this, "PPSSPP", 36, 0xfff4f9ff), -1, u(57));
        status = MoaiArcadeUi.text(this, "Abrí tu biblioteca o elegí tus juegos de PSP desde PPSSPP.", 18, 0xffb3c9de);
        root.addView(status, -1, -2);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        root.addView(progress, -1, u(24));

        open = MoaiArcadeUi.button(this, "Abrir PPSSPP");
        open.setOnClickListener(view -> checkRuntime());
        root.addView(open, u(240), u(47));
        back = MoaiArcadeUi.button(this, "Volver a Arcade");
        back.setOnClickListener(view -> finish());
        root.addView(back, u(240), u(47));

        setContentView(root);
        open.requestFocus();
    }

    private int u(int size) {
        return MoaiArcadeUi.u(this, size);
    }

    private void checkRuntime() {
        busy("Verificando PPSSPP…");
        worker.execute(() -> {
            try {
                boolean ready = MoaiPspRuntime.ready(this);
                update(() -> {
                    if (ready) {
                        launch();
                    } else {
                        idle("Motor de PSP disponible para descargar.");
                        new AlertDialog.Builder(this)
                                .setTitle("Descargar PPSSPP")
                                .setMessage("Descarga inicial de 41 MB desde GitHub. El motor queda guardado para jugar sin conexión y se conserva al actualizar MOAI GAMER.")
                                .setNegativeButton("Ahora no", null)
                                .setPositiveButton("Descargar", (dialog, which) -> download())
                                .show();
                    }
                });
            } catch (IOException error) {
                failure(error);
            }
        });
    }

    private void download() {
        busy("Descargando PPSSPP…");
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        worker.execute(() -> {
            try {
                MoaiPspRuntime.prepare(this, percent -> update(() -> {
                    progress.setProgress(percent);
                    if (percent == 100) status.setText("Verificando y preparando PPSSPP…");
                }));
                update(this::launch);
            } catch (IOException error) {
                failure(error);
            }
        });
    }

    private void busy(String message) {
        status.setText(message);
        back.requestFocus();
        open.setEnabled(false);
    }

    private void idle(String message) {
        status.setText(message);
        progress.setVisibility(View.GONE);
        open.setEnabled(true);
        open.requestFocus();
    }

    private void update(Runnable task) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) task.run();
        });
    }

    private void failure(IOException error) {
        update(() -> idle("No se pudo preparar PPSSPP. " + error.getMessage()));
    }

    private void launch() {
        idle("PPSSPP está listo para abrir tus juegos.");
        Intent game = new Intent().setClassName(this, "org.ppsspp.ppsspp.PpssppActivity");
        startActivity(game);
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
