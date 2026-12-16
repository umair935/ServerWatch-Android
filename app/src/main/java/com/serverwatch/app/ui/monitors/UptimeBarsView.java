package com.serverwatch.app.ui.monitors;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.serverwatch.app.R;
import com.serverwatch.app.data.DayStat;
import com.serverwatch.app.util.Formatters;

import java.util.List;

/** 30 daily bars like a public status page: green = 100%, amber/red when there was downtime. */
public class UptimeBarsView extends View {

    public static final int DAYS = 30;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final double[] percent = new double[DAYS];
    private final int cNone, cPerfect, cGood, cWarn, cBad;
    private final float gap, radius;

    public UptimeBarsView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        cNone = ContextCompat.getColor(context, R.color.outline);
        cPerfect = ContextCompat.getColor(context, R.color.success);
        cGood = 0xFF86EFAC;
        cWarn = ContextCompat.getColor(context, R.color.warning);
        cBad = ContextCompat.getColor(context, R.color.error);
        float d = getResources().getDisplayMetrics().density;
        gap = 3 * d;
        radius = 3 * d;
        for (int i = 0; i < DAYS; i++) percent[i] = -1;
    }

    /** @param stats rows from CheckDao.observeDaily, day 0 = 29 days ago, day 29 = today. */
    public void setData(List<DayStat> stats) {
        for (int i = 0; i < DAYS; i++) percent[i] = -1;
        int withData = 0, perfect = 0;
        if (stats != null) {
            for (DayStat s : stats) {
                if (s.day < 0 || s.day >= DAYS || s.total == 0) continue;
                percent[s.day] = Formatters.uptimePercent(s.upCount, s.total);
                withData++;
                if (s.upCount == s.total) perfect++;
            }
        }
        setContentDescription(getContext().getString(R.string.bars_cd, withData, perfect));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        float barW = (w - gap * (DAYS - 1)) / DAYS;
        for (int i = 0; i < DAYS; i++) {
            double p = percent[i];
            paint.setColor(p < 0 ? cNone : p >= 100 ? cPerfect : p >= 99 ? cGood : p >= 95 ? cWarn : cBad);
            float left = getPaddingLeft() + i * (barW + gap);
            rect.set(left, getPaddingTop(), left + barW, getPaddingTop() + h);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }
}
