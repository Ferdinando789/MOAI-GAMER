package com.infomak.moailite;

import android.app.Activity;
import android.app.AlertDialog;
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
    private TextView status, percentLabel, coreStatus;
    private Button open, core, back;
    private boolean coreVerified, coreChecked, working;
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

        open.setNextFocusDownId(core.getId());
        core.setNextFocusUpId(open.getId());
        core.setNextFocusDownId(back.getId());
        back.setNextFocusUpId(core.getId());
        setContentView(root);
        open.requestFocus();
        refreshCore();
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

        LinearLayout coreRow = new LinearLayout(this);
        coreRow.setGravity(Gravity.CENTER_VERTICAL);
        core = MoaiArcadeUi.button(this, "Núcleo");
        core.setCompoundDrawablesRelativeWithIntrinsicBounds(android.R.drawable.ic_menu_manage, 0, 0, 0);
        core.setCompoundDrawablePadding(u(6));
        core.setCompoundDrawableTintList(ColorStateList.valueOf(MoaiArcadeUi.BLUE));
        core.setEnabled(false);
        core.setOnClickListener(view -> manageCore());
        coreRow.addView(core, u(119), u(40));

        coreStatus = MoaiArcadeUi.text(this, "Verificando núcleo…", 15, MoaiArcadeUi.MUTED);
        coreStatus.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        coreStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(0, -1, 1);
        stateParams.setMarginStart(u(12));
        coreRow.addView(coreStatus, stateParams);

        LinearLayout.LayoutParams coreParams = new LinearLayout.LayoutParams(-1, u(40));
        coreParams.topMargin = u(10);
        panel.addView(coreRow, coreParams);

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

    private void refreshCore() {
        worker.execute(() -> {
            try {
                boolean ready = MoaiPspRuntime.ready(this);
                update(() -> showCoreState(ready));
            } catch (IOException error) {
                update(() -> showCoreState(false));
            }
        });
    }

    private void showCoreState(boolean verified) {
        coreVerified = verified;
        coreChecked = true;
        boolean active = verified && MoaiPspRuntime.enabled(this);
        coreStatus.setText(active ? "Núcleo activo" : "Núcleo desactivado");
        coreStatus.setTextColor(active ? 0xff77e8bc : MoaiArcadeUi.MUTED);
        core.setEnabled(!working);
    }

    private void manageCore() {
        if (!coreVerified) {
            AlertDialog.Builder menu = new AlertDialog.Builder(this).setTitle("Núcleo desactivado")
                    .setMessage("Descargá 41 MB desde GitHub para usar PPSSPP.")
                    .setPositiveButton("Instalar núcleo", (dialog, which) -> download(false))
                    .setNegativeButton("Cerrar", null);
            if (MoaiPspRuntime.hasFiles(this)) {
                menu.setNeutralButton("Borrar núcleo", (dialog, which) -> confirmRemoval());
            }
            menu.show();
            return;
        }

        boolean enabled = MoaiPspRuntime.enabled(this);
        new AlertDialog.Builder(this)
                .setTitle(enabled ? "Núcleo activo" : "Núcleo desactivado")
                .setItems(new String[]{enabled ? "Desactivar núcleo" : "Activar núcleo", "Borrar núcleo"},
                        (dialog, which) -> {
                            if (which == 1) {
                                confirmRemoval();
                            } else {
                                MoaiPspRuntime.setEnabled(this, !enabled);
                                showCoreState(true);
                                status.setText(enabled ? "El núcleo sigue guardado en este dispositivo." : "PPSSPP está listo.");
                            }
                        })
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private void confirmRemoval() {
        new AlertDialog.Builder(this)
                .setTitle("¿Borrar el núcleo de PPSSPP?")
                .setMessage("Tus juegos, partidas y ajustes se conservan. Podés instalar el núcleo otra vez desde este menú.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar núcleo", (dialog, which) -> removeCore())
                .show();
    }

    private void removeCore() {
        busy("Borrando el núcleo…");
        worker.execute(() -> {
            try {
                MoaiPspRuntime.uninstall(this);
                update(() -> {
                    idle("Núcleo borrado. Podés volver a instalarlo desde Núcleo.");
                    showCoreState(false);
                    core.requestFocus();
                });
            } catch (IOException error) {
                failure("No se pudo borrar el núcleo. ", error);
            }
        });
    }

    private void checkRuntime() {
        if (coreVerified && !MoaiPspRuntime.enabled(this)) {
            status.setText("Activá el núcleo desde el menú Núcleo para abrir PPSSPP.");
            core.requestFocus();
            return;
        }

        busy("Verificando PPSSPP…");
        worker.execute(() -> {
            try {
                boolean ready = MoaiPspRuntime.ready(this);
                update(() -> {
                    if (ready && MoaiPspRuntime.enabled(this)) {
                        showCoreState(true);
                        launch();
                    } else if (ready) {
                        idle("Activá el núcleo desde el menú Núcleo para abrir PPSSPP.");
                        showCoreState(true);
                        core.requestFocus();
                    } else {
                        idle("Descarga inicial de 41 MB desde GitHub. El núcleo queda guardado para usarlo sin conexión.");
                        showCoreState(false);
                        open.setText("Descargar motor");
                        open.setOnClickListener(view -> download(true));
                    }
                });
            } catch (IOException error) {
                failure("No se pudo verificar PPSSPP. ", error);
            }
        });
    }

    private void download(boolean launchAfterInstall) {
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
                MoaiPspRuntime.setEnabled(this, true);
                update(() -> {
                    showCoreState(true);
                    if (launchAfterInstall) launch();
                    else idle("Núcleo instalado. PPSSPP está listo.");
                });
            } catch (IOException error) {
                failure("No se pudo instalar el núcleo. ", error);
            }
        });
    }

    private void busy(String message) {
        working = true;
        status.setText(message);
        back.requestFocus();
        open.setEnabled(false);
        core.setEnabled(false);
    }

    private void idle(String message) {
        working = false;
        status.setText(message);
        progress.setVisibility(View.INVISIBLE);
        percentLabel.setText("");
        open.setText("Abrir PPSSPP");
        open.setOnClickListener(view -> checkRuntime());
        open.setEnabled(true);
        core.setEnabled(coreChecked);
        open.requestFocus();
    }

    private void update(Runnable task) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) task.run();
        });
    }

    private void failure(String message, IOException error) {
        update(() -> {
            idle(message + error.getMessage());
            refreshCore();
        });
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
