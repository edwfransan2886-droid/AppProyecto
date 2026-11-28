package com.example.appproyecto;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class BoundingBoxView extends View {

    public static class DetectedBox {
        public String name;
        public int confidence;
        public float yMin, xMin, yMax, xMax; // normalized 0 to 1000
        public int color;

        public DetectedBox(String name, int confidence, float yMin, float xMin, float yMax, float xMax, int color) {
            this.name = name;
            this.confidence = confidence;
            this.yMin = yMin;
            this.xMin = xMin;
            this.yMax = yMax;
            this.xMax = xMax;
            this.color = color;
        }
    }

    private final List<DetectedBox> boxes = new ArrayList<>();
    private final Paint boxPaint = new Paint();
    private final Paint textPaint = new Paint();
    private final Paint bgPaint = new Paint();

    public BoundingBoxView(Context context, AttributeSet attrs) {
        super(context, attrs);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(6f);
        boxPaint.setAntiAlias(true);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(32f);
        textPaint.setAntiAlias(true);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);

        bgPaint.setStyle(Paint.Style.FILL);
        bgPaint.setAntiAlias(true);
    }

    public void setBoxes(List<DetectedBox> newBoxes) {
        boxes.clear();
        if (newBoxes != null) {
            boxes.addAll(newBoxes);
        }
        invalidate();
    }

    public void clear() {
        boxes.clear();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int viewWidth = getWidth();
        int viewHeight = getHeight();

        for (DetectedBox box : boxes) {
            // Sin recuadro (la IA no lo envió): no se dibuja nada en la esquina
            if (box.xMax <= box.xMin || box.yMax <= box.yMin) continue;
            float left = (box.xMin / 1000f) * viewWidth;
            float top = (box.yMin / 1000f) * viewHeight;
            float right = (box.xMax / 1000f) * viewWidth;
            float bottom = (box.yMax / 1000f) * viewHeight;

            boxPaint.setColor(box.color);
            bgPaint.setColor(box.color);

            RectF rect = new RectF(left, top, right, bottom);
            canvas.drawRect(rect, boxPaint);

            String label = box.name + " " + box.confidence + "%";
            float textWidth = textPaint.measureText(label);
            float textHeight = 40f;

            RectF labelRect = new RectF(left, Math.max(0, top - textHeight - 10), left + textWidth + 24, top);
            canvas.drawRect(labelRect, bgPaint);

            canvas.drawText(label, left + 12, top - 15, textPaint);
        }
    }
}
