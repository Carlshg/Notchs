package io.github.carlshg.notchs;

import static io.github.carlshg.notchs.Ui.*;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

/** A cropped phone face. The interactive surface inside is the same view as the overlay. */
final class PreviewStage extends FrameLayout {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF edge = new RectF();
    private final NotchPanel panel;
    private final int gutter;

    PreviewStage(Context c, NotchPanel panel) {
        super(c);
        this.panel = panel;
        gutter = dp(c,14);
        setWillNotDraw(false);
        setBackground(bg(c,0xffd9dbd2,22));
        setClipToOutline(true);
        setPadding(gutter,dp(c,18),gutter,dp(c,18));
        setMinimumHeight(dp(c,112));
        addView(panel,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP | Gravity.CENTER_HORIZONTAL));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int room = Math.max(1,View.MeasureSpec.getSize(widthSpec) - 2*gutter);
        panel.getLayoutParams().width = Math.min(room,dp(getContext(),panel.expanded() ? 350 : 118));
        super.onMeasure(widthSpec,heightSpec);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float step = dp(getContext(),8);
        ink.setColor(0xffbcc0b5); ink.setStyle(Paint.Style.FILL);
        for (float y=step/2; y<getHeight(); y+=step) {
            for (float x=step/2; x<getWidth(); x+=step) canvas.drawCircle(x,y,step*.09f,ink);
        }
        ink.setStyle(Paint.Style.STROKE); ink.setStrokeWidth(dp(getContext(),1)); ink.setColor(0xffaaaea2);
        edge.set(dp(getContext(),5),dp(getContext(),7),getWidth()-dp(getContext(),5),getHeight()+dp(getContext(),50));
        canvas.drawRoundRect(edge,dp(getContext(),31),dp(getContext(),31),ink);
        ink.setStyle(Paint.Style.FILL); ink.setColor(BLACK);
        canvas.drawCircle(getWidth()/2f,dp(getContext(),16),dp(getContext(),5),ink);
    }
}
