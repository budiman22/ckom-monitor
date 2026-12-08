package id.ckom.monitor;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

/** View gauge lingkaran; digambar ulang tiap tick jam (1 detik). */
public class CircularGaugeView extends View {

    private GaugeData data;
    private boolean hasData = false;

    public CircularGaugeView(Context context) {
        super(context);
    }

    public CircularGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setData(GaugeData d) {
        data = d;
        hasData = true;
        invalidate();
    }

    /** Gambar ulang (jam tengah berjalan). */
    public void tick() {
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int size;
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            // Di dalam ScrollView: tinggi tidak dibatasi, pakai lebar.
            size = w;
        } else {
            size = Math.min(w, h);
        }
        if (size <= 0) {
            size = w > 0 ? w : 300;
        }
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int size = Math.min(getWidth(), getHeight());
        if (size <= 0) {
            return;
        }
        GaugeData d = hasData && data != null ? data : GaugeData.empty();
        GaugeRenderer.draw(canvas, size, d, System.currentTimeMillis());
    }
}
