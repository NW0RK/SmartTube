package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.widget.ImageView;

/** Measures thumbnails at 16:9 on the first layout, including after a width change. */
// Framework widgets are intentional: the phone frontend uses the native Material theme.
@android.annotation.SuppressLint("AppCompatCustomView")
public final class MobileThumbnailView extends ImageView {
    private final Paint progress = new Paint();
    private float watched;

    public MobileThumbnailView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setWatched(float percent) {
        watched = Math.min(100, Math.max(0, percent));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (watched > 0) {
            float top = getHeight() - MobileUi.dp(getContext(), 3);
            progress.setColor(0x80ffffff);
            canvas.drawRect(0, top, getWidth(), getHeight(), progress);
            progress.setColor(MobileUi.accent(getContext()));
            canvas.drawRect(0, top, getWidth() * watched / 100f, getHeight(), progress);
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        super.onMeasure(
                widthSpec, MeasureSpec.makeMeasureSpec(width * 9 / 16, MeasureSpec.EXACTLY));
    }
}
