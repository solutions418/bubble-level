/*
 * Level - a simple bubble level for Android.
 * Copyright (C) 2026 Mike Howell
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.solutions418.level;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Insets;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.Display;
import android.view.Surface;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity implements SensorEventListener {

    private SensorManager sensorManager;
    private Sensor sensor;
    private boolean usingGravitySensor;
    private LevelView levelView;

    /** Smoothed "up" vector in device coordinates (what the sensor reports at rest). */
    private final float[] up = new float[3];
    private boolean haveReading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.root);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        levelView = findViewById(R.id.level_view);
        levelView.setPrefs(getSharedPreferences("calibration", Context.MODE_PRIVATE));

        sensorManager = getSystemService(SensorManager.class);
        if (sensorManager != null) {
            sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY);
            usingGravitySensor = sensor != null;
            if (sensor == null) {
                sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            }
        }

        findViewById(R.id.about).setOnClickListener(v -> showAbout());

        View calibrate = findViewById(R.id.calibrate);
        View reset = findViewById(R.id.reset);
        if (sensor == null) {
            levelView.setNoSensor();
            calibrate.setEnabled(false);
            reset.setEnabled(false);
            return;
        }

        calibrate.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.calibrate_title)
                .setMessage(R.string.calibrate_message)
                .setPositiveButton(R.string.calibrate, (d, w) -> {
                    if (levelView.calibrate()) {
                        Toast.makeText(this, R.string.calibrated, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show());

        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.reset_title)
                .setMessage(R.string.reset_message)
                .setPositiveButton(R.string.reset, (d, w) -> {
                    levelView.resetCalibration();
                    Toast.makeText(this, R.string.calibration_reset, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show());
    }

    private void showAbout() {
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(R.string.app_name)
                .setIcon(R.mipmap.ic_launcher)
                .setMessage(Html.fromHtml(getString(R.string.about_html, BuildConfig.VERSION_NAME),
                        Html.FROM_HTML_MODE_LEGACY))
                .setPositiveButton(R.string.close, null)
                .show();
        TextView message = d.findViewById(android.R.id.message);
        if (message != null) {
            message.setMovementMethod(LinkMovementMethod.getInstance());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensor != null) {
            haveReading = false;
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensor != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        // The gravity sensor is already filtered; raw accelerometer data needs more smoothing.
        float alpha = usingGravitySensor ? 0.2f : 0.06f;
        if (!haveReading) {
            System.arraycopy(event.values, 0, up, 0, 3);
            haveReading = true;
        } else {
            for (int i = 0; i < 3; i++) {
                up[i] += alpha * (event.values[i] - up[i]);
            }
        }
        levelView.update(up[0], up[1], up[2], displayRotation());
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @SuppressWarnings("deprecation")
    private int displayRotation() {
        Display display = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? getDisplay()
                : getWindowManager().getDefaultDisplay();
        return display != null ? display.getRotation() : Surface.ROTATION_0;
    }
}
