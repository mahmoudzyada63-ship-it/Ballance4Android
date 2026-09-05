package com.biocolab.ballance;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * Custom Virtual Analog Joystick for Ballance Android.
 * Converts touch vector into directional D-Pad KeyEvents.
 */
public class AnalogStickView extends View {
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float centerX;
    private float centerY;
    private float radius;
    private float thumbRadius;

    private float knobX;
    private float knobY;

    private float normalizedX = 0f;
    private float normalizedY = 0f;

    private float sensitivity = 1.0f;
    private final float deadZone = 0.15f;

    private boolean upPressed = false;
    private boolean downPressed = false;
    private boolean leftPressed = false;
    private boolean rightPressed = false;

    private final BallanceActivity activity;

    public AnalogStickView(Context context, BallanceActivity activity) {
        super(context);
        this.activity = activity;

        basePaint.setColor(0x441D2B3A); // Semi-transparent Ballance surface
        basePaint.setStyle(Paint.Style.FILL);

        ringPaint.setColor(0x886C9FD1); // Ballance rail blue
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(4f);

        knobPaint.setColor(0xCCC58B4C); // Ballance wood ball brass/amber
        knobPaint.setStyle(Paint.Style.FILL);
    }

    public void setSensitivity(float s) {
        this.sensitivity = Math.max(0.5f, Math.min(2.0f, s));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerX = w / 2f;
        centerY = h / 2f;
        radius = Math.min(w, h) / 2f - 8f;
        thumbRadius = radius * 0.38f;
        resetStick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Draw outer base
        canvas.drawCircle(centerX, centerY, radius, basePaint);
        canvas.drawCircle(centerX, centerY, radius, ringPaint);

        // Draw thumb knob
        canvas.drawCircle(knobX, knobY, thumbRadius, knobPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - centerX;
                float dy = event.getY() - centerY;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);

                if (distance > radius) {
                    dx = (dx / distance) * radius;
                    dy = (dy / distance) * radius;
                }

                knobX = centerX + dx;
                knobY = centerY + dy;

                normalizedX = (dx / radius) * sensitivity;
                normalizedY = (dy / radius) * sensitivity;

                updateDirectionalKeys();
                invalidate();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                resetStick();
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    public void resetStick() {
        knobX = centerX;
        knobY = centerY;
        normalizedX = 0f;
        normalizedY = 0f;
        updateDirectionalKeys();
    }

    private void updateDirectionalKeys() {
        boolean up = normalizedY < -deadZone;
        boolean down = normalizedY > deadZone;
        boolean left = normalizedX < -deadZone;
        boolean right = normalizedX > deadZone;

        upPressed = updateKey(up, upPressed, KeyEvent.KEYCODE_DPAD_UP);
        downPressed = updateKey(down, downPressed, KeyEvent.KEYCODE_DPAD_DOWN);
        leftPressed = updateKey(left, leftPressed, KeyEvent.KEYCODE_DPAD_LEFT);
        rightPressed = updateKey(right, rightPressed, KeyEvent.KEYCODE_DPAD_RIGHT);
    }

    private boolean updateKey(boolean shouldPress, boolean currentlyPressed, int keyCode) {
        if (shouldPress && !currentlyPressed) {
            activity.sendVirtualKey(keyCode, KeyEvent.ACTION_DOWN);
            return true;
        } else if (!shouldPress && currentlyPressed) {
            activity.sendVirtualKey(keyCode, KeyEvent.ACTION_UP);
            return false;
        }
        return currentlyPressed;
    }
}
