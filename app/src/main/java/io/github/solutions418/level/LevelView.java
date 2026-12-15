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

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.Surface;
import android.view.View;

import java.util.Locale;

/**
 * Draws the level and works out the angles.
 *
 * <p>Two modes, chosen automatically:
 * <ul>
 *   <li><b>Edge</b> (phone held upright, portrait or landscape): shows how far the
 *       bottom edge of the screen is from horizontal, with a tube vial. The same number
 *       tells you whether a side edge is plumb.</li>
 *   <li><b>Flat</b> (phone lying on its back): a round bull's-eye vial with the tilt
 *       in both directions.</li>
 * </ul>
 */
public class LevelView extends View {

    /** Full bubble deflection at this many degrees. */
    private static final float RANGE_DEG = 10f;
    /** Within this many degrees the readout turns green and says "Level". */
    private static final float LEVEL_TOLERANCE_DEG = 0.25f;
    private static final float ENTER_FLAT_DEG = 35f;
    private static final float LEAVE_FLAT_DEG = 45f;

    private static final int COLOR_TEXT = 0xFFECEFF1;
    private static final int COLOR_DIM = 0xFF90A4AE;
    private static final int COLOR_LEVEL = 0xFF66BB6A;
    private static final int COLOR_LIQUID_LIGHT = 0xFFE6F5A8;
    private static final int COLOR_LIQUID_DARK = 0xFFA5C94A;
    private static final int COLOR_FRAME = 0xFF37474F;
    private static final int COLOR_BODY = 0xFFF9A825;
    private static final int COLOR_MARK = 0xFF263238;

    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bigText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint smallText = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private SharedPreferences prefs;
    private boolean noSensor;
    private boolean haveData;
    private boolean flatMode;
    private int rotation;

    // Raw (uncalibrated) angles, degrees.
    private float rawEdge;        // screen-plane roll, in the current display rotation
    private float rawFlatDevX;    // device frame, phone lying flat
    private float rawFlatDevY;

    // Calibration offsets, degrees.
    private final float[] edgeCal = new float[4];
    private float flatCalX;
    private float flatCalY;

    public LevelView(Context context) {
        this(context, null);
    }

    public LevelView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        bigText.setColor(COLOR_TEXT);
        bigText.setTextAlign(Paint.Align.CENTER);
        bigText.setFakeBoldText(true);
        smallText.setColor(COLOR_DIM);
    }

    void setPrefs(SharedPreferences prefs) {
        this.prefs = prefs;
        for (int r = 0; r < 4; r++) {
            edgeCal[r] = prefs.getFloat("edge" + r, 0f);
        }
        flatCalX = prefs.getFloat("flatX", 0f);
        flatCalY = prefs.getFloat("flatY", 0f);
    }

    void setNoSensor() {
        noSensor = true;
        invalidate();
    }

    /** New "up" vector (device coordinates) and the current display rotation. */
    void update(float ux, float uy, float uz, int displayRotation) {
        float n = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (n < 1e-3f) return;

        // Angle between the screen normal and "up": 0 when lying flat face up.
        float tiltFromFlat = (float) Math.toDegrees(Math.acos(clamp(uz / n, -1f, 1f)));
        if (flatMode && tiltFromFlat > LEAVE_FLAT_DEG) flatMode = false;
        else if (!flatMode && tiltFromFlat < ENTER_FLAT_DEG) flatMode = true;

        rotation = displayRotation & 3;
        float[] s = toScreen(ux, uy, rotation);
        // Positive when the right end of the screen is high.
        rawEdge = (float) Math.toDegrees(Math.atan2(s[0], s[1]));
        rawFlatDevX = (float) Math.toDegrees(Math.atan2(ux, uz));
        rawFlatDevY = (float) Math.toDegrees(Math.atan2(uy, uz));
        haveData = true;
        invalidate();
    }

    /** Makes the current reading the zero point for the current mode. */
    boolean calibrate() {
        if (!haveData || prefs == null) return false;
        SharedPreferences.Editor e = prefs.edit();
        if (flatMode) {
            flatCalX = rawFlatDevX;
            flatCalY = rawFlatDevY;
            e.putFloat("flatX", flatCalX).putFloat("flatY", flatCalY);
        } else {
            edgeCal[rotation] = rawEdge;
            e.putFloat("edge" + rotation, rawEdge);
        }
        e.apply();
        invalidate();
        return true;
    }

    void resetCalibration() {
        java.util.Arrays.fill(edgeCal, 0f);
        flatCalX = 0f;
        flatCalY = 0f;
        if (prefs != null) prefs.edit().clear().apply();
        invalidate();
    }

    /** Device-frame (x, y) to screen-frame (right, up) for the given display rotation. */
    private static float[] toScreen(float x, float y, int rotation) {
        switch (rotation) {
            case Surface.ROTATION_90:  return new float[] {-y, x};
            case Surface.ROTATION_180: return new float[] {-x, -y};
            case Surface.ROTATION_270: return new float[] {y, -x};
            default:                   return new float[] {x, y};
        }
    }

    private float edgeAngle() {
        return normalize(rawEdge - edgeCal[rotation]);
    }

    /** Flat-mode tilt in screen frame: [0] positive = right high, [1] positive = top high. */
    private float[] flatAngles() {
        return toScreen(rawFlatDevX - flatCalX, rawFlatDevY - flatCalY, rotation);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        if (noSensor) {
            drawCentredText(canvas, getContext().getString(R.string.no_sensor),
                    w / 2f, h / 2f, w * 0.8f, 18 * dp, COLOR_TEXT);
            return;
        }
        if (!haveData) return;

        if (flatMode) drawFlat(canvas, w, h);
        else drawEdge(canvas, w, h);
    }

    private void drawEdge(Canvas canvas, int w, int h) {
        float angle = edgeAngle();
        boolean level = Math.abs(angle) < LEVEL_TOLERANCE_DEG;

        // Level body (the yellow bar) with the vial set into it.
        float vialW = Math.min(w * 0.82f, 520 * dp);
        float vialH = clamp(vialW * 0.16f, 44 * dp, 72 * dp);
        float cx = w / 2f;
        float cy = h * 0.34f;
        float bodyPad = vialH * 0.45f;
        rect.set(cx - vialW / 2f - bodyPad * 2, cy - vialH / 2f - bodyPad,
                cx + vialW / 2f + bodyPad * 2, cy + vialH / 2f + bodyPad);
        fill.setShader(null);
        fill.setColor(COLOR_BODY);
        canvas.drawRoundRect(rect, 10 * dp, 10 * dp, fill);

        rect.set(cx - vialW / 2f, cy - vialH / 2f, cx + vialW / 2f, cy + vialH / 2f);
        drawLiquid(canvas, rect, vialH / 2f);

        float bubbleW = vialH * 1.25f;
        float bubbleH = vialH * 0.62f;
        float travel = vialW / 2f - bubbleW / 2f - vialH * 0.12f;
        float bx = cx + clamp(angle / RANGE_DEG, -1f, 1f) * travel;
        drawBubble(canvas, bx, cy, bubbleW / 2f, bubbleH / 2f);

        // Centre marks, one bubble-width apart.
        stroke.setShader(null);
        stroke.setColor(level ? COLOR_LEVEL : COLOR_MARK);
        stroke.setStrokeWidth(3 * dp);
        float mark = bubbleW / 2f + 3 * dp;
        canvas.drawLine(cx - mark, cy - vialH / 2f, cx - mark, cy + vialH / 2f, stroke);
        canvas.drawLine(cx + mark, cy - vialH / 2f, cx + mark, cy + vialH / 2f, stroke);

        drawVialFrame(canvas, cx - vialW / 2f, cy - vialH / 2f, cx + vialW / 2f, cy + vialH / 2f,
                vialH / 2f);

        String detail;
        if (level) detail = getContext().getString(R.string.level);
        else detail = getContext().getString(angle > 0 ? R.string.right_high : R.string.left_high);

        float textTop = cy + vialH / 2f + bodyPad;
        drawReadout(canvas, cx, textTop, h, w, Math.abs(angle), level, detail,
                getContext().getString(R.string.hint_edge));
    }

    private void drawFlat(Canvas canvas, int w, int h) {
        float[] a = flatAngles();
        float total = (float) Math.hypot(a[0], a[1]);
        boolean level = total < LEVEL_TOLERANCE_DEG;

        boolean sideBySide = w > h * 1.2f;
        float cx, cy, r;
        if (sideBySide) {
            r = Math.min(w * 0.25f, h * 0.40f);
            cx = w * 0.30f;
            cy = h / 2f;
        } else {
            r = Math.min(w * 0.40f, h * 0.30f);
            cx = w / 2f;
            cy = h * 0.06f + r;
        }

        // Body ring.
        fill.setShader(null);
        fill.setColor(COLOR_BODY);
        canvas.drawCircle(cx, cy, r + r * 0.12f, fill);

        rect.set(cx - r, cy - r, cx + r, cy + r);
        drawLiquid(canvas, rect, r);

        float br = r * 0.2f;
        float travel = r - br - r * 0.04f;
        float dx = a[0] / RANGE_DEG;
        float dy = a[1] / RANGE_DEG;
        float len = (float) Math.hypot(dx, dy);
        if (len > 1f) {
            dx /= len;
            dy /= len;
        }
        drawBubble(canvas, cx + dx * travel, cy - dy * travel, br, br);

        // Target ring and cross-hair.
        stroke.setShader(null);
        stroke.setColor(level ? COLOR_LEVEL : COLOR_MARK);
        stroke.setStrokeWidth(3 * dp);
        canvas.drawCircle(cx, cy, br + 4 * dp, stroke);
        stroke.setStrokeWidth(1.5f * dp);
        stroke.setColor(0x80263238);
        canvas.drawLine(cx - r, cy, cx + r, cy, stroke);
        canvas.drawLine(cx, cy - r, cx, cy + r, stroke);

        drawVialFrame(canvas, cx - r, cy - r, cx + r, cy + r, r);

        String detail = level
                ? getContext().getString(R.string.level)
                : getContext().getString(R.string.flat_detail, deg(a[0]), deg(a[1]));
        String hint = getContext().getString(R.string.hint_flat);

        if (sideBySide) {
            float tx = w * 0.74f;
            float size = Math.min(h * 0.22f, w * 0.12f);
            drawReadoutAt(canvas, tx, h / 2f - size * 0.2f, size, w * 0.44f, total, level,
                    detail, hint);
        } else {
            drawReadout(canvas, w / 2f, cy + r * 1.12f, h, w, total, level, detail, hint);
        }
    }

    /** Big degrees plus two lines of small text, placed in the space below {@code top}. */
    private void drawReadout(Canvas canvas, float cx, float top, int h, int w, float value,
                             boolean level, String detail, String hint) {
        float space = h - top;
        float size = Math.min(space * 0.38f, Math.min(w, h) * 0.22f);
        float baseline = top + space * 0.12f + size;
        drawReadoutAt(canvas, cx, baseline, size, w * 0.9f, value, level, detail, hint);
    }

    private void drawReadoutAt(Canvas canvas, float cx, float baseline, float size, float maxW,
                               float value, boolean level, String detail, String hint) {
        bigText.setTextSize(size);
        bigText.setColor(level ? COLOR_LEVEL : COLOR_TEXT);
        canvas.drawText(deg(value), cx, baseline, bigText);

        float small = clamp(size * 0.22f, 14 * dp, 22 * dp);
        float y = baseline + small * 0.9f;
        y += drawCentredText(canvas, detail, cx, y, maxW, small, level ? COLOR_LEVEL : COLOR_TEXT);
        drawCentredText(canvas, hint, cx, y + small * 0.4f, maxW, small * 0.8f, COLOR_DIM);
    }

    /** Draws wrapped, centred text with its top at {@code top}; returns its height. */
    private float drawCentredText(Canvas canvas, String text, float cx, float top, float maxW,
                                  float size, int color) {
        smallText.setTextSize(size);
        smallText.setColor(color);
        int width = Math.max(1, (int) maxW);
        StaticLayout layout = StaticLayout.Builder
                .obtain(text, 0, text.length(), smallText, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build();
        canvas.save();
        canvas.translate(cx - width / 2f, top);
        layout.draw(canvas);
        canvas.restore();
        return layout.getHeight();
    }

    private void drawLiquid(Canvas canvas, RectF r, float radius) {
        fill.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                new int[] {COLOR_LIQUID_DARK, COLOR_LIQUID_LIGHT, COLOR_LIQUID_DARK},
                new float[] {0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, radius, radius, fill);
        fill.setShader(null);
    }

    private void drawBubble(Canvas canvas, float x, float y, float rx, float ry) {
        rect.set(x - rx, y - ry, x + rx, y + ry);
        fill.setShader(new RadialGradient(x - rx * 0.3f, y - ry * 0.4f, Math.max(rx, ry) * 1.2f,
                new int[] {0xFFFFFFFF, 0xF0F4F9E0, 0xC0C5D890}, new float[] {0f, 0.6f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawOval(rect, fill);
        fill.setShader(null);
        stroke.setShader(null);
        stroke.setColor(0x80607D8B);
        stroke.setStrokeWidth(1.5f * dp);
        canvas.drawOval(rect, stroke);
    }

    private void drawVialFrame(Canvas canvas, float l, float t, float r, float b, float radius) {
        rect.set(l, t, r, b);
        stroke.setShader(null);
        stroke.setColor(COLOR_FRAME);
        stroke.setStrokeWidth(4 * dp);
        canvas.drawRoundRect(rect, radius, radius, stroke);
    }

    // ------------------------------------------------------------------ helpers

    private static String deg(float v) {
        // Avoid showing "-0.0°".
        float rounded = Math.round(v * 10f) / 10f;
        if (rounded == 0f) rounded = 0f;
        return String.format(Locale.getDefault(), "%.1f°", rounded);
    }

    private static float normalize(float a) {
        while (a > 180f) a -= 360f;
        while (a <= -180f) a += 360f;
        return a;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
