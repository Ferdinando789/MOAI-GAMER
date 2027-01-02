package com.infomak.moailite;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import java.io.IOException;

public final class PspSmokeActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        new Thread(() -> {
            try {
                if (getIntent().getBooleanExtra("reuse", false)) {
                    if (!MoaiPspRuntime.ready(this)) throw new IOException("Stored runtime missing");
                    Log.i("PspSmoke", "RUNTIME_REUSED");
                } else {
                    if (MoaiPspRuntime.ready(this)) throw new IOException("Expected a fresh runtime");
                    MoaiPspRuntime.prepare(this, ignored -> {});
                    if (!MoaiPspRuntime.ready(this)) throw new IOException("Runtime did not persist");
                    Log.i("PspSmoke", "RUNTIME_DOWNLOADED");
                }
                runOnUiThread(() -> startActivity(new Intent().setClassName(this, "org.ppsspp.ppsspp.PpssppActivity")));
            } catch (IOException error) {
                Log.e("PspSmoke", "BOOT_FAILED " + error, error);
            }
        }, "psp-smoke").start();
    }
}
