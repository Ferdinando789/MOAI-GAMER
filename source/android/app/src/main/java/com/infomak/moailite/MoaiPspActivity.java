package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Launches PPSSPP in MOAI's own :psp process once its verified runtime is ready. */
public final class MoaiPspActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView status, percentLabel;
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
        View divider = new View(this);
        divider.setBackgroundColor(0xff199ac0);
        root.addView(divider, -1, u(1));

        LinearLayout content = new LinearLayout(this);
        content.setClipChildren(false);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, 0, 1);
        contentParams.setMargins(0, u(18), 0, u(16));
        root.addView(content, contentParams);

        ImageView artwork = new ImageView(this);
        artwork.setImageResource(R.drawable.moai_psp_art);
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.setBackground(MoaiArcadeUi.panel(this, 0xff0b2840, 0));
        artwork.setClipToOutline(true);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(0, -1, 1.15f);
        artParams.setMarginEnd(u(16));
        content.addView(artwork, artParams);
        content.addView(createActions(), new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        back = MoaiArcadeUi.button(this, "‹  Volver a Arcade");
        back.setOnClickListener(view -> finish());
        footer.addView(back, u(184), u(40));
        TextView help = MoaiArcadeUi.text(this, "OK  Elegir     ·     Atrás  Volver", 15, MoaiArcadeUi.MUTED);
        help.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        footer.addView(help, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(footer, -1, u(42));

        open.setNextFocusDownId(back.getId());
        back.setNextFocusUpId(open.getId());
        setContentView(root);
        open.requestFocus();
    }

    private LinearLayout createActions() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(u(22), u(14), u(22), u(14));
        panel.setBackground(MoaiArcadeUi.panel(this, 0xff0c2034, 0xff264762));

        panel.addView(MoaiArcadeUi.text(this, "PPSSPP", 38, MoaiArcadeUi.WHITE), -1, -2);
        TextView description = MoaiArcadeUi.text(this, "Abrí tus juegos de PSP en MOAI GAMER.", 18, MoaiArcadeUi.MUTED);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = u(8);
        panel.addView(description, descriptionParams);

        open = MoaiArcadeUi.button(this, "Abrir PPSSPP");
        open.setOnClickListener(view -> checkRuntime());
        LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(-1, u(48));
        openParams.topMargin = u(18);
        panel.addView(open, openParams);

        status = MoaiArcadeUi.text(this, "", 16, MoaiArcadeUi.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setMinLines(2);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = u(13);
        panel.addView(status, statusParams);

        LinearLayout downloadRow = new LinearLayout(this);
        downloadRow.setGravity(Gravity.CENTER_VERTICAL);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(MoaiArcadeUi.BLUE));
        progress.setVisibility(View.INVISIBLE);
        downloadRow.addView(progress, new LinearLayout.LayoutParams(0, u(12), 1));
        percentLabel = MoaiArcadeUi.text(this, "", 15, MoaiArcadeUi.BLUE);
        percentLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        downloadRow.addView(percentLabel, u(58), u(22));
        panel.addView(downloadRow, -1, u(24));
        return panel;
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
                        idle("Descarga inicial de 41 MB desde GitHub. El motor queda guardado para usarlo sin conexión.");
                        open.setText("Descargar motor");
                        open.setOnClickListener(view -> download());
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
        percentLabel.setText("0 %");
        worker.execute(() -> {
            try {
                MoaiPspRuntime.prepare(this, percent -> update(() -> {
                    progress.setProgress(percent);
                    percentLabel.setText(percent + " %");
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
        progress.setVisibility(View.INVISIBLE);
        percentLabel.setText("");
        open.setText("Abrir PPSSPP");
        open.setOnClickListener(view -> checkRuntime());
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
