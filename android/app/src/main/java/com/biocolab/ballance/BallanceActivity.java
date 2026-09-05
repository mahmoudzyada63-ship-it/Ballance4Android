package com.biocolab.ballance;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.libsdl.app.SDLActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Main Game Activity for Ballance Android.
 * Manages SDL3 windowing, native engine arguments, on-screen touch controls,
 * layout customization, and diagnostics.
 */
public class BallanceActivity extends SDLActivity {
    private static final String TAG = "BallanceAndroid";
    private static final String PREF_NAME = "ballance_touch_controls";
    private static final String PREF_MOVEMENT_MODE = "movement_mode";

    private File runtimeRoot;
    private File configFile;
    private File logFile;

    private FrameLayout touchOverlay;
    private SharedPreferences prefs;

    // Movement Controls
    private AnalogStickView analogStick;
    private FrameLayout dpadLayout;
    private String movementMode = "analog";

    // Edit mode state
    private boolean isControlEditMode = false;
    private String editingControlId = null;
    private final Map<String, View> editableControls = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        runtimeRoot = new File(getFilesDir(), "Ballance");
        configFile = new File(getFilesDir(), "Player.ini");
        logFile = new File(getFilesDir(), "Player.log");

        // Verify assets exist before SDL initialization
        if (!AssetImporter.hasValidAssets(runtimeRoot)) {
            Log.w(TAG, "Assets not found, redirecting to AssetSetupActivity");
            Intent intent = new Intent(this, AssetSetupActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        movementMode = prefs.getString(PREF_MOVEMENT_MODE, "analog");

        super.onCreate(savedInstanceState);
        addTouchControls();
    }

    @Override
    protected String[] getLibraries() {
        return new String[]{
                "SDL3",
                "main"
        };
    }

    @Override
    protected String[] getArguments() {
        // Pass exact CLI arguments expected by CGamePlayer in Ballanced
        return new String[]{
                "--root-path", runtimeRoot.getAbsolutePath(),
                "--config", configFile.getAbsolutePath(),
                "--log", logFile.getAbsolutePath()
        };
    }

    @Override
    public void main() {
        Log.i(TAG, "Starting Ballanced Runtime");
        try {
            super.main();
            Log.i(TAG, "Ballance Runtime ended normally");
            showStartupFailure("Ballance Runtime Ended",
                    "The native Runtime returned to Android.\n\n" + readRuntimeExitDiagnostics());
        } catch (Throwable t) {
            Log.e(TAG, "Runtime threw an exception", t);
            showStartupFailure("Ballance Runtime Exception",
                    t.getMessage() + "\n\n" + readPlayerLogTail());
        }
    }

    // =========================================================================
    // Touch Controls Overlay
    // =========================================================================

    public void addTouchControls() {
        if (touchOverlay != null) {
            touchOverlay.removeAllViews();
        } else {
            touchOverlay = new FrameLayout(this);
            FrameLayout.LayoutParams overlayParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            );
            addContentView(touchOverlay, overlayParams);
        }

        editableControls.clear();

        // 1. Movement: Analog stick or D-pad
        if ("analog".equalsIgnoreCase(movementMode)) {
            analogStick = new AnalogStickView(this, this);
            int stickSize = dp(160);
            FrameLayout.LayoutParams stickParams = new FrameLayout.LayoutParams(stickSize, stickSize);
            stickParams.gravity = Gravity.BOTTOM | Gravity.START;
            stickParams.leftMargin = dp(32);
            stickParams.bottomMargin = dp(32);
            addEditableControl("analog", analogStick, stickParams);
        } else {
            addDpadControls(dp(170));
        }

        // 2. Camera Controls: Left & Right Rotate (Shift + Left / Right Arrow)
        Button btnCamLeft = createCameraButton("◀ CAM", KeyEvent.KEYCODE_DPAD_LEFT);
        FrameLayout.LayoutParams camLeftParams = new FrameLayout.LayoutParams(dp(75), dp(55));
        camLeftParams.gravity = Gravity.BOTTOM | Gravity.END;
        camLeftParams.rightMargin = dp(140);
        camLeftParams.bottomMargin = dp(120);
        addEditableControl("camera_left", btnCamLeft, camLeftParams);

        Button btnCamRight = createCameraButton("CAM ▶", KeyEvent.KEYCODE_DPAD_RIGHT);
        FrameLayout.LayoutParams camRightParams = new FrameLayout.LayoutParams(dp(75), dp(55));
        camRightParams.gravity = Gravity.BOTTOM | Gravity.END;
        camRightParams.rightMargin = dp(40);
        camRightParams.bottomMargin = dp(120);
        addEditableControl("camera_right", btnCamRight, camRightParams);

        // 3. Action / Space (Transform / Lift / Action / Bird-eye view)
        Button btnSpace = createControlButton("SPACE", KeyEvent.KEYCODE_SPACE, "#88C58B4C", dp(70));
        FrameLayout.LayoutParams spaceParams = new FrameLayout.LayoutParams(dp(85), dp(85));
        spaceParams.gravity = Gravity.BOTTOM | Gravity.END;
        spaceParams.rightMargin = dp(45);
        spaceParams.bottomMargin = dp(25);
        addEditableControl("space", btnSpace, spaceParams);

        // 4. In-Game Menu / Pause (ESC) Button (Top Right)
        Button btnEsc = createRectControlButton("ESC", KeyEvent.KEYCODE_ESCAPE, "#991D2B3A", "#886C9FD1");
        FrameLayout.LayoutParams escParams = new FrameLayout.LayoutParams(dp(62), dp(44));
        escParams.gravity = Gravity.TOP | Gravity.END;
        escParams.topMargin = dp(16);
        escParams.rightMargin = dp(76);
        addEditableControl("esc", btnEsc, escParams);

        // 5. Settings Button (Top Right corner)
        Button btnSettings = createSettingsButton();
        FrameLayout.LayoutParams settingsParams = new FrameLayout.LayoutParams(dp(48), dp(48));
        settingsParams.gravity = Gravity.TOP | Gravity.END;
        settingsParams.topMargin = dp(16);
        settingsParams.rightMargin = dp(16);
        touchOverlay.addView(btnSettings, settingsParams);

        // 6. Diagnostics Button (Top Left)
        Button btnDiag = createDiagnosticButton();
        FrameLayout.LayoutParams diagParams = new FrameLayout.LayoutParams(dp(48), dp(48));
        diagParams.gravity = Gravity.TOP | Gravity.START;
        diagParams.topMargin = dp(16);
        diagParams.leftMargin = dp(16);
        touchOverlay.addView(btnDiag, diagParams);
    }

    public void rebuildTouchControls() {
        runOnUiThread(this::addTouchControls);
    }

    private void addDpadControls(int size) {
        dpadLayout = new FrameLayout(this);
        int btnSize = size / 3;

        addDpadButton(dpadLayout, "▲", Gravity.TOP | Gravity.CENTER_HORIZONTAL, KeyEvent.KEYCODE_DPAD_UP, btnSize);
        addDpadButton(dpadLayout, "▼", Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, KeyEvent.KEYCODE_DPAD_DOWN, btnSize);
        addDpadButton(dpadLayout, "◀", Gravity.CENTER_VERTICAL | Gravity.START, KeyEvent.KEYCODE_DPAD_LEFT, btnSize);
        addDpadButton(dpadLayout, "▶", Gravity.CENTER_VERTICAL | Gravity.END, KeyEvent.KEYCODE_DPAD_RIGHT, btnSize);

        FrameLayout.LayoutParams dpadParams = new FrameLayout.LayoutParams(size, size);
        dpadParams.gravity = Gravity.BOTTOM | Gravity.START;
        dpadParams.leftMargin = dp(32);
        dpadParams.bottomMargin = dp(32);
        addEditableControl("dpad", dpadLayout, dpadParams);
    }

    private void addDpadButton(FrameLayout parent, String label, int gravity, int keyCode, int size) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(16);
        btn.setBackground(createButtonDrawable("#441D2B3A", "#886C9FD1"));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(size, size);
        p.gravity = gravity;

        btn.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                sendVirtualKey(keyCode, KeyEvent.ACTION_DOWN);
                v.setPressed(true);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                sendVirtualKey(keyCode, KeyEvent.ACTION_UP);
                v.setPressed(false);
            }
            return true;
        });
        parent.addView(btn, p);
    }

    private Button createCameraButton(String label, int arrowKeyCode) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(12);
        btn.setTextColor(Color.WHITE);
        btn.setBackground(createButtonDrawable("#551D2B3A", "#886C9FD1"));
        btn.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                v.setPressed(true);
                sendModifiedTap(KeyEvent.KEYCODE_SHIFT_LEFT, arrowKeyCode);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                v.setPressed(false);
            }
            return true;
        });
        return btn;
    }

    private Button createControlButton(String label, int keyCode, String colorHex, int radiusDp) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(13);
        btn.setTextColor(Color.WHITE);
        btn.setBackground(createButtonDrawable(colorHex, "#D5A64A"));
        btn.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                sendVirtualKey(keyCode, KeyEvent.ACTION_DOWN);
                v.setPressed(true);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                sendVirtualKey(keyCode, KeyEvent.ACTION_UP);
                v.setPressed(false);
            }
            return true;
        });
        return btn;
    }

    private Button createRectControlButton(String label, int keyCode, String fillColor, String strokeColor) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(13);
        btn.setTextColor(Color.WHITE);
        btn.setBackground(createRectButtonDrawable(fillColor, strokeColor, dp(8)));
        btn.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                sendVirtualKey(keyCode, KeyEvent.ACTION_DOWN);
                v.setPressed(true);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                sendVirtualKey(keyCode, KeyEvent.ACTION_UP);
                v.setPressed(false);
            }
            return true;
        });
        return btn;
    }

    private Button createSettingsButton() {
        Button btn = new Button(this);
        btn.setText("⚙");
        btn.setTextSize(18);
        btn.setTextColor(Color.WHITE);
        btn.setBackground(createButtonDrawable("#331D2B3A", "#556C9FD1"));
        btn.setOnClickListener(v -> showControlSettings());
        return btn;
    }

    private Button createDiagnosticButton() {
        Button btn = new Button(this);
        btn.setText("📋");
        btn.setTextSize(16);
        btn.setTextColor(Color.WHITE);
        btn.setBackground(createButtonDrawable("#331D2B3A", "#556C9FD1"));
        btn.setOnClickListener(v -> showDiagnosticsDialog());
        return btn;
    }

    private GradientDrawable createButtonDrawable(String fillColor, String strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(fillColor));
        gd.setStroke(dp(2), Color.parseColor(strokeColor));
        return gd;
    }

    private GradientDrawable createRectButtonDrawable(String fillColor, String strokeColor, int cornerRadius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(cornerRadius);
        gd.setColor(Color.parseColor(fillColor));
        gd.setStroke(dp(2), Color.parseColor(strokeColor));
        return gd;
    }

    // =========================================================================
    // Control Editor (Reposition, Resize, Opacity)
    // =========================================================================

    private void addEditableControl(String id, View view, FrameLayout.LayoutParams defaultParams) {
        editableControls.put(id, view);
        touchOverlay.addView(view, defaultParams);
        applySavedPosition(id, view);

        view.setOnLongClickListener(v -> {
            if (!isControlEditMode) {
                startControlEditor(id);
                return true;
            }
            return false;
        });
    }

    private void applySavedPosition(String id, View view) {
        float x = prefs.getFloat("pos_x_" + id, -1f);
        float y = prefs.getFloat("pos_y_" + id, -1f);
        float scale = prefs.getFloat("scale_" + id, 1.0f);
        float alpha = prefs.getFloat("alpha_" + id, 1.0f);

        if (x >= 0 && y >= 0) {
            view.setX(x);
            view.setY(y);
        }
        view.setScaleX(scale);
        view.setScaleY(scale);
        view.setAlpha(alpha);
    }

    private void savePosition(String id, View view) {
        prefs.edit()
                .putFloat("pos_x_" + id, view.getX())
                .putFloat("pos_y_" + id, view.getY())
                .putFloat("scale_" + id, view.getScaleX())
                .putFloat("alpha_" + id, view.getAlpha())
                .apply();
    }

    private void startControlEditor(String id) {
        isControlEditMode = true;
        editingControlId = id;
        View target = editableControls.get(id);
        if (target == null) return;

        Toast.makeText(this, "Editing " + id + ": Drag to reposition. Tap background to finish.", Toast.LENGTH_SHORT).show();

        touchOverlay.setOnTouchListener(new View.OnTouchListener() {
            float startX, startY;
            float initX, initY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!isControlEditMode) return false;
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        initX = target.getX();
                        initY = target.getY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        target.setX(initX + (event.getRawX() - startX));
                        target.setY(initY + (event.getRawY() - startY));
                        return true;
                    case MotionEvent.ACTION_UP:
                        savePosition(editingControlId, target);
                        finishControlEditor();
                        return true;
                }
                return false;
            }
        });
    }

    private void finishControlEditor() {
        isControlEditMode = false;
        editingControlId = null;
        touchOverlay.setOnTouchListener(null);
        Toast.makeText(this, "Control position saved.", Toast.LENGTH_SHORT).show();
    }

    // =========================================================================
    // Settings & Diagnostics Dialogs
    // =========================================================================

    private void showControlSettings() {
        String[] options = {
                "Movement: " + ("analog".equals(movementMode) ? "Analog Joystick" : "D-Pad"),
                "Manage / Re-import Assets",
                "Reset Controls Layout",
                "View Player Log"
        };

        new AlertDialog.Builder(this)
                .setTitle("Ballance Settings")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            movementMode = "analog".equals(movementMode) ? "dpad" : "analog";
                            prefs.edit().putString(PREF_MOVEMENT_MODE, movementMode).apply();
                            rebuildTouchControls();
                            break;
                        case 1:
                            startActivity(new Intent(this, AssetSetupActivity.class));
                            break;
                        case 2:
                            prefs.edit().clear().apply();
                            rebuildTouchControls();
                            Toast.makeText(this, "Controls reset to default.", Toast.LENGTH_SHORT).show();
                            break;
                        case 3:
                            showDiagnosticsDialog();
                            break;
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    public void showStartupFailure(String title, String message) {
        CountDownLatch latch = new CountDownLatch(1);
        runOnUiThread(() -> {
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(message)
                    .setCancelable(false)
                    .setPositiveButton("Close", (d, w) -> {
                        latch.countDown();
                        finish();
                    })
                    .show();
        });
        if (Looper.myLooper() != Looper.getMainLooper()) {
            try {
                latch.await(5, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public String readRuntimeExitDiagnostics() {
        if (!logFile.isFile()) {
            return "No Player.log was created.";
        }
        String lastExit = "not logged";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(logFile)))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("Runtime exit:")) {
                    lastExit = line;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Unable to scan Player.log for exit reason", e);
        }
        return "Last exit reason: " + lastExit + "\n\nRecent log:\n" + readPlayerLogTail();
    }

    public String readPlayerLogTail() {
        if (!logFile.isFile()) {
            return "No Player.log found in runtime directory.";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(logFile))) {
            String line;
            java.util.List<String> lines = new java.util.ArrayList<>();
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
            int start = Math.max(0, lines.size() - 30);
            for (int i = start; i < lines.size(); i++) {
                sb.append(lines.get(i)).append("\n");
            }
        } catch (Exception e) {
            return "Error reading log: " + e.getMessage();
        }
        return sb.toString();
    }

    private void showDiagnosticsDialog() {
        TextView tv = new TextView(this);
        tv.setText(readRuntimeExitDiagnostics());
        tv.setTextColor(Color.LTGRAY);
        tv.setTextSize(12);
        tv.setPadding(dp(16), dp(16), dp(16), dp(16));

        new AlertDialog.Builder(this)
                .setTitle("Diagnostics & Logs")
                .setView(tv)
                .setPositiveButton("Close", null)
                .show();
    }

    // =========================================================================
    // Utilities
    // =========================================================================

    public void sendVirtualKey(int keyCode, int action) {
        long now = android.os.SystemClock.uptimeMillis();
        KeyEvent event = new KeyEvent(now, now, action, keyCode, 0);
        dispatchKeyEvent(event);
    }

    public void sendModifiedTap(int modifierKeyCode, int arrowKeyCode) {
        sendVirtualKey(modifierKeyCode, KeyEvent.ACTION_DOWN);
        sendVirtualKey(arrowKeyCode, KeyEvent.ACTION_DOWN);
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            sendVirtualKey(arrowKeyCode, KeyEvent.ACTION_UP);
            sendVirtualKey(modifierKeyCode, KeyEvent.ACTION_UP);
        }, 100);
    }

    public int dp(int value) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return (int) (value * dm.density + 0.5f);
    }
}
