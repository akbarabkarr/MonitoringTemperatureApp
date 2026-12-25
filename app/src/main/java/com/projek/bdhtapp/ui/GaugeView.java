package com.projek.bdhtapp.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.color.MaterialColors;
import com.projek.bdhtapp.R;

import java.util.Locale;

/**
 * Circular gauge / speedometer suhu 0-50 C yang digambar manual dengan Canvas.
 *
 * Warna busur mengikuti ambang suhu:
 *  - <= 30 C : normal
 *  - 30..33 C: peringatan
 *  - > 33 C  : tinggi
 *
 * Nilai dianimasikan dengan ValueAnimator setiap kali data Firebase berubah.
 */
public class GaugeView extends View {

    private static final float MAX_TEMPERATURE = 50f;
    private static final float START_ANGLE = 135f;
    private static final float SWEEP_ANGLE = 270f;
    private static final float WARM_THRESHOLD = 30f;
    private static final float HIGH_THRESHOLD = 33f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private final float density;
    private final int colorNormal;
    private final int colorWarm;
    private final int colorHigh;
    private final int colorTrack;
    private final int colorTick;
    private final int colorText;
    private final int colorTextMuted;

    private float animatedValue;
    private boolean hasData;
    @Nullable
    private ValueAnimator animator;

    public GaugeView(Context context) {
        this(context, null);
    }

    public GaugeView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GaugeView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;
        colorNormal = ContextCompat.getColor(context, R.color.gauge_normal);
        colorWarm = ContextCompat.getColor(context, R.color.gauge_warm);
        colorHigh = ContextCompat.getColor(context, R.color.gauge_high);
        colorTrack = ContextCompat.getColor(context, R.color.gauge_track);
        colorTick = ContextCompat.getColor(context, R.color.gauge_tick);
        colorText = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.WHITE);
        colorTextMuted = MaterialColors.getColor(this,
                com.google.android.material.R.attr.colorOnSurfaceVariant, colorTick);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(colorTrack);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(colorNormal);

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(colorTick);

        tickLabelPaint.setColor(colorTextMuted);
        tickLabelPaint.setTextAlign(Paint.Align.CENTER);
        tickLabelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        valuePaint.setColor(colorText);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        unitPaint.setColor(colorTextMuted);
        unitPaint.setTextAlign(Paint.Align.CENTER);
        unitPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        knobPaint.setStyle(Paint.Style.FILL);

        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        updateContentDescription();
    }

    /**
     * Mengatur suhu yang ditampilkan (dari Firebase), dengan animasi.
     */
    public void setTemperature(double celsius, boolean animate) {
        float target = (float) Math.max(0d, Math.min(MAX_TEMPERATURE, celsius));
        hasData = true;

        if (animator != null) {
            animator.cancel();
            animator = null;
        }

        if (!animate) {
            animatedValue = target;
            updateContentDescription();
            invalidate();
            return;
        }

        animator = ValueAnimator.ofFloat(animatedValue, target);
        animator.setDuration(700L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            animatedValue = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
        updateContentDescription();
    }

    /**
     * Tidak ada data valid: tampilkan "-- C".
     */
    public void clearTemperature() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        hasData = false;
        animatedValue = 0f;
        updateContentDescription();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);

        if (heightMode != MeasureSpec.EXACTLY) {
            height = (int) (width * 0.82f);
        }
        int minHeight = (int) (220 * density);
        setMeasuredDimension(width, Math.max(height, minHeight));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        float width = getWidth();
        float height = getHeight();
        float padding = dp(10f);
        float stroke = dp(16f);

        float radius = Math.min(
                (width / 2f) - padding - (stroke / 2f),
                ((height - (padding * 2f) - stroke) / 1.75f)
        );
        radius = Math.max(radius, dp(40f));

        float centerX = width / 2f;
        float centerY = padding + (stroke / 2f) + radius;

        arcRect.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius);

        trackPaint.setStrokeWidth(stroke);
        progressPaint.setStrokeWidth(stroke);
        tickPaint.setStrokeWidth(dp(2f));
        tickLabelPaint.setTextSize(dp(10f));
        valuePaint.setTextSize(radius * 0.46f);
        unitPaint.setTextSize(radius * 0.17f);

        // Busur latar.
        canvas.drawArc(arcRect, START_ANGLE, SWEEP_ANGLE, false, trackPaint);

        int progressColor = resolveColor(animatedValue);
        if (hasData) {
            float sweep = SWEEP_ANGLE * (animatedValue / MAX_TEMPERATURE);
            progressPaint.setColor(progressColor);
            canvas.drawArc(arcRect, START_ANGLE, sweep, false, progressPaint);

            double radians = Math.toRadians(START_ANGLE + sweep);
            float knobX = centerX + (float) (Math.cos(radians) * radius);
            float knobY = centerY + (float) (Math.sin(radians) * radius);
            knobPaint.setColor(progressColor);
            canvas.drawCircle(knobX, knobY, stroke * 0.46f, knobPaint);
            knobPaint.setColor(Color.WHITE);
            canvas.drawCircle(knobX, knobY, stroke * 0.18f, knobPaint);
        }

        // Skala dan label tiap 10 C, minor tiap 5 C.
        for (int value = 0; value <= (int) MAX_TEMPERATURE; value += 5) {
            boolean major = value % 10 == 0;
            float angle = START_ANGLE + (SWEEP_ANGLE * (value / MAX_TEMPERATURE));
            double radians = Math.toRadians(angle);

            float outerRadius = radius - (stroke / 2f) - dp(8f);
            float innerRadius = outerRadius - (major ? dp(11f) : dp(6f));

            float startX = centerX + (float) (Math.cos(radians) * outerRadius);
            float startY = centerY + (float) (Math.sin(radians) * outerRadius);
            float endX = centerX + (float) (Math.cos(radians) * innerRadius);
            float endY = centerY + (float) (Math.sin(radians) * innerRadius);

            tickPaint.setColor(major ? colorTextMuted : colorTick);
            canvas.drawLine(startX, startY, endX, endY, tickPaint);

            if (major) {
                float labelRadius = innerRadius - dp(16f);
                float labelX = centerX + (float) (Math.cos(radians) * labelRadius);
                float labelY = centerY + (float) (Math.sin(radians) * labelRadius);
                canvas.drawText(
                        String.valueOf(value),
                        labelX,
                        labelY + (tickLabelPaint.getTextSize() / 3f),
                        tickLabelPaint
                );
            }
        }

        // Nilai utama.
        float valueY = centerY + (valuePaint.getTextSize() * 0.28f);
        if (hasData) {
            valuePaint.setColor(colorText);
            canvas.drawText(formatValue(animatedValue), centerX, valueY, valuePaint);
            unitPaint.setColor(progressColor);
            canvas.drawText("°C", centerX, valueY + (radius * 0.24f), unitPaint);
        } else {
            valuePaint.setColor(colorTextMuted);
            canvas.drawText("--", centerX, valueY, valuePaint);
            unitPaint.setColor(colorTextMuted);
            canvas.drawText("°C", centerX, valueY + (radius * 0.24f), unitPaint);
        }
    }

    private int resolveColor(float value) {
        if (value > HIGH_THRESHOLD) {
            return colorHigh;
        }
        if (value > WARM_THRESHOLD) {
            return colorWarm;
        }
        return colorNormal;
    }

    private String formatValue(float value) {
        return String.format(Locale.US, "%.1f", value);
    }

    private float dp(float value) {
        return value * density;
    }

    private void updateContentDescription() {
        if (hasData) {
            setContentDescription("Suhu " + formatValue(animatedValue) + " derajat Celsius");
        } else {
            setContentDescription("Suhu belum tersedia");
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
