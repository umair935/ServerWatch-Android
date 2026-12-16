package com.serverwatch.app.ui.monitors;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.color.MaterialColors;

import com.serverwatch.app.R;
import com.serverwatch.app.data.CheckResult;
import com.serverwatch.app.util.Formatters;

import java.util.ArrayList;
import java.util.List;

/** Line chart of response times (oldest → newest). Failed checks are red dots on the baseline. */
public class ResponseChartView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint downDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path area = new Path();
    private final List<CheckResult> points = new ArrayList<>();
    private final float density;
    private final int brand;
    private int shaderHeight = -1;

    public ResponseChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        // Material You: follow the theme's primary colour (wallpaper-based on Android 12+).
        brand = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary,
                ContextCompat.getColor(context, R.color.brand));
        line.setColor(brand);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.2f * density);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        downDot.setColor(ContextCompat.getColor(context, R.color.error));
        grid.setColor(ContextCompat.getColor(context, R.color.outline));
        grid.setStrokeWidth(density);
        grid.setPathEffect(new DashPathEffect(new float[]{6 * density, 6 * density}, 0));
        label.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        label.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
    }

    private static final int MAX_POINTS = 90;

    /**
     * @param newestFirst checks as returned by the DAO (newest first). Long ranges are averaged
     *                    into at most {@link #MAX_POINTS} points; a bucket with any failure is shown as down.
     */
    public void setData(List<CheckResult> newestFirst) {
        points.clear();
        if (newestFirst != null && !newestFirst.isEmpty()) {
            int n = newestFirst.size();
            int bucket = (int) Math.ceil(n / (double) MAX_POINTS);
            for (int end = n; end > 0; end -= bucket) {
                int start = Math.max(0, end - bucket);
                long sum = 0;
                int ok = 0;
                boolean anyDown = false;
                for (int i = start; i < end; i++) {
                    CheckResult c = newestFirst.get(i);
                    if (c.up && c.responseMs >= 0) { sum += c.responseMs; ok++; }
                    if (!c.up) anyDown = true;
                }
                CheckResult p = new CheckResult();
                p.up = !anyDown && ok > 0;
                p.responseMs = ok > 0 ? sum / ok : -1;
                points.add(p);
            }
        }
        long max = 0, sum = 0;
        int n = 0;
        for (CheckResult c : points) if (c.up && c.responseMs >= 0) { max = Math.max(max, c.responseMs); sum += c.responseMs; n++; }
        setContentDescription(n == 0 ? getContext().getString(R.string.chart_empty)
                : getResources().getQuantityString(R.plurals.chart_cd, points.size(), points.size(), Formatters.responseTime(sum / n),
                Formatters.responseTime(max)));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h != shaderHeight) {
            shaderHeight = h;
            float top = getPaddingTop() + label.getTextSize() * 1.4f;
            fill.setShader(new LinearGradient(0, top, 0, h - getPaddingBottom(),
                    (brand & 0x00FFFFFF) | 0x40000000, brand & 0x00FFFFFF, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = getPaddingLeft(), top = getPaddingTop() + label.getTextSize() * 1.4f;
        float right = getWidth() - getPaddingRight(), bottom = getHeight() - getPaddingBottom();
        float h = bottom - top, w = right - left;

        canvas.drawLine(left, bottom, right, bottom, grid);
        canvas.drawLine(left, top + h / 2f, right, top + h / 2f, grid);
        canvas.drawLine(left, top, right, top, grid);

        if (points.size() < 2) {
            String msg = getContext().getString(R.string.chart_empty);
            canvas.drawText(msg, left + (w - label.measureText(msg)) / 2f, top + h / 2f - 6 * density, label);
            return;
        }

        long max = 1;
        for (CheckResult c : points) if (c.up) max = Math.max(max, c.responseMs);
        long scaleMax = niceCeil(max);
        canvas.drawText(Formatters.responseTime(scaleMax), left, top - 4 * density, label);

        float step = w / (points.size() - 1);
        path.reset();
        area.reset();
        boolean started = false;
        float lastX = left;
        for (int i = 0; i < points.size(); i++) {
            CheckResult c = points.get(i);
            float x = left + i * step;
            if (!c.up) {
                canvas.drawCircle(x, bottom - 3 * density, 3.5f * density, downDot);
                continue;
            }
            float y = bottom - h * (c.responseMs / (float) scaleMax);
            if (!started) {
                path.moveTo(x, y);
                area.moveTo(x, bottom);
                area.lineTo(x, y);
                started = true;
            } else {
                path.lineTo(x, y);
                area.lineTo(x, y);
            }
            lastX = x;
        }
        if (started) {
            area.lineTo(lastX, bottom);
            area.close();
            canvas.drawPath(area, fill);
            canvas.drawPath(path, line);
        }
    }

    /** Rounds up to 1, 2 or 5 × a power of ten (e.g. 200, 500, 1000) for a clean axis label. */
    static long niceCeil(long v) {
        long base = 1;
        while (base * 10 < v) base *= 10;
        for (long f : new long[]{1, 2, 5, 10}) if (f * base >= v) return f * base;
        return 10 * base;
    }
}
