package com.biocolab.ballance;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * Launcher & Asset Setup Activity for Ballance Android.
 * Ensures original PC game assets are present in internal storage
 * BEFORE initializing SDL3 and the native Virtools runtime.
 */
public class AssetSetupActivity extends Activity {
    private static final int REQUEST_PICK_FOLDER = 2001;
    private static final int REQUEST_PICK_ZIP = 2002;

    private File runtimeRoot;
    private LinearLayout contentLayout;
    private TextView tvStatus;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        runtimeRoot = new File(getFilesDir(), "Ballance");
        if (!runtimeRoot.exists()) {
            runtimeRoot.mkdirs();
        }

        // If assets are already installed and valid, launch Ballance directly!
        if (AssetImporter.hasValidAssets(runtimeRoot)) {
            launchGame();
            return;
        }

        // Otherwise, show the asset setup screen
        setupUI();
    }

    private void launchGame() {
        Intent intent = new Intent(this, BallanceActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT);
        startActivity(intent);
        finish();
    }

    private void setupUI() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#11161F")); // Ballance dark charcoal

        contentLayout = new LinearLayout(this);
        contentLayout.setOrientation(LinearLayout.VERTICAL);
        contentLayout.setGravity(Gravity.CENTER);
        contentLayout.setPadding(dp(24), dp(24), dp(24), dp(24));

        // Title
        TextView tvTitle = new TextView(this);
        tvTitle.setText("Ballance Android");
        tvTitle.setTextSize(26);
        tvTitle.setTextColor(Color.parseColor("#C58B4C")); // Ballance amber
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        contentLayout.addView(tvTitle);

        // Subtitle / Description
        TextView tvDesc = new TextView(this);
        tvDesc.setText("Original PC game data is required to play (base.cmo, Database.tdb, 3D Entities, etc.).\n\nPlease select your legal Ballance installation folder or a .zip archive:");
        tvDesc.setTextSize(14);
        tvDesc.setTextColor(Color.parseColor("#F1E6D0")); // Ivory
        tvDesc.setGravity(Gravity.CENTER);
        tvDesc.setPadding(0, dp(16), 0, dp(24));
        contentLayout.addView(tvDesc);

        // Button: Select Game Folder
        Button btnFolder = new Button(this);
        btnFolder.setText("📁  Select Game Folder");
        btnFolder.setTextColor(Color.WHITE);
        btnFolder.setTextSize(15);
        btnFolder.setBackground(createButtonBg("#1D2B3A", "#6C9FD1"));
        btnFolder.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_PICK_FOLDER);
        });
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(dp(260), dp(50));
        btnParams.bottomMargin = dp(14);
        contentLayout.addView(btnFolder, btnParams);

        // Button: Select .ZIP Archive
        Button btnZip = new Button(this);
        btnZip.setText("📦  Select .ZIP Archive");
        btnZip.setTextColor(Color.WHITE);
        btnZip.setTextSize(15);
        btnZip.setBackground(createButtonBg("#C58B4C", "#D5A64A"));
        btnZip.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            String[] mimetypes = {"application/zip", "application/x-zip-compressed"};
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimetypes);
            startActivityForResult(intent, REQUEST_PICK_ZIP);
        });
        contentLayout.addView(btnZip, btnParams);

        // Status & Progress
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(true);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbParams = new LinearLayout.LayoutParams(dp(260), dp(16));
        pbParams.topMargin = dp(20);
        contentLayout.addView(progressBar, pbParams);

        tvStatus = new TextView(this);
        tvStatus.setTextSize(12);
        tvStatus.setTextColor(Color.parseColor("#A0B0C0"));
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setVisibility(View.GONE);
        tvStatus.setPadding(0, dp(8), 0, 0);
        contentLayout.addView(tvStatus);

        FrameLayout.LayoutParams rootParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
        );
        root.addView(contentLayout, rootParams);

        setContentView(root);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }

        Uri uri = data.getData();
        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setText("Reading data...");

        AssetImporter.Callback callback = new AssetImporter.Callback() {
            @Override
            public void onProgress(String currentFile, int filesCopied) {
                tvStatus.setText("Copying: " + currentFile + " (" + filesCopied + " files)");
            }

            @Override
            public void onSuccess(File targetDir) {
                progressBar.setVisibility(View.GONE);
                tvStatus.setText("Assets imported successfully! Launching Ballance...");
                Toast.makeText(AssetSetupActivity.this, "Assets verified! Starting game...", Toast.LENGTH_SHORT).show();
                launchGame();
            }

            @Override
            public void onError(String errorMessage) {
                progressBar.setVisibility(View.GONE);
                tvStatus.setText("Error: " + errorMessage);
                new AlertDialog.Builder(AssetSetupActivity.this)
                        .setTitle("Import Failed")
                        .setMessage(errorMessage)
                        .setPositiveButton("Try Again", null)
                        .show();
            }
        };

        if (requestCode == REQUEST_PICK_FOLDER) {
            AssetImporter.importFromTreeUri(this, uri, runtimeRoot, callback);
        } else if (requestCode == REQUEST_PICK_ZIP) {
            AssetImporter.importFromZip(this, uri, runtimeRoot, callback);
        }
    }

    private GradientDrawable createButtonBg(String fillColor, String strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(12));
        gd.setColor(Color.parseColor(fillColor));
        gd.setStroke(dp(2), Color.parseColor(strokeColor));
        return gd;
    }

    private int dp(int value) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        return (int) (value * dm.density + 0.5f);
    }
}
