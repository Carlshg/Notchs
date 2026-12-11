package io.github.carlshg.notchs;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int PAPER = 0xfff5f4f0, WHITE = 0xffffffff, INK = 0xff191a18, SUB = 0xff555750;
    static final int BLACK = 0xff10110f, TILE = 0xff252622, SOFT = 0xffb6b8af, LINE = 0xffdeded6;
    static final int RED = 0xffac3326, CORAL = 0xffff816a;
    static final int MATCH = -1, WRAP = -2;

    static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
    static int dim(Context c, int n) { return n < 0 ? n : dp(c, n); }
    static LinearLayout.LayoutParams lp(Context c, int w, int h) {
        return new LinearLayout.LayoutParams(dim(c, w), dim(c, h));
    }
    static LinearLayout.LayoutParams weight(Context c, int height) {
        return new LinearLayout.LayoutParams(0, dim(c, height), 1f);
    }
    static void pad(View v, int left, int top, int right, int bottom) {
        Context c = v.getContext();
        v.setPadding(dp(c,left), dp(c,top), dp(c,right), dp(c,bottom));
    }
    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    static GradientDrawable bg(Context c, int color, float r) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(c,r)); return d;
    }
    static RippleDrawable ripple(Context c, int color, int radius) {
        int touch = (color == WHITE || color == PAPER || color == LINE) ? 0x1c151613 : 0x36ffffff;
        return new RippleDrawable(ColorStateList.valueOf(touch), bg(c,color,radius), null);
    }
    static TextView text(Context c, CharSequence content, float size, int color) {
        TextView v = new TextView(c); v.setText(content); v.setTextColor(color); v.setTextSize(size);
        v.setFontFeatureSettings("tnum"); v.setGravity(Gravity.CENTER_VERTICAL); v.setIncludeFontPadding(false);
        return v;
    }
    static void medium(TextView v) { v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); }
    static void mono(TextView v) { v.setTypeface(Typeface.MONOSPACE); }
    static void single(TextView v) { v.setSingleLine(true); v.setEllipsize(TextUtils.TruncateAt.END); }
    static TextView button(Context c, String label, int fill, int color, Runnable action) {
        TextView b = text(c,label,14,color); medium(b); b.setGravity(Gravity.CENTER); single(b);
        pad(b,12,0,12,0); b.setMinHeight(dp(c,48)); b.setBackground(ripple(c,fill,24));
        b.setFocusable(true); b.setOnClickListener(v -> action.run()); return b;
    }
    static ImageView icon(Context c, int res, int tint) {
        ImageView v = new ImageView(c); v.setImageResource(res); v.setColorFilter(tint);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return v;
    }
    static ImageButton iconButton(Context c, int res, String label, int fill, int tint, Runnable action) {
        ImageButton b = new ImageButton(c); b.setImageResource(res); b.setContentDescription(label);
        b.setColorFilter(tint); b.setBackground(ripple(c,fill,24)); b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pad(b,13,13,13,13); b.setOnClickListener(v -> action.run()); return b;
    }
    static void gap(LinearLayout parent, int size) {
        View space = new View(parent.getContext());
        parent.addView(space, lp(parent.getContext(), size, size));
    }

    /** Segmented dial matches the focus display and keeps its value readable without color. */
    static final class Dial extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private float fraction;
        Dial(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void setFraction(float f) { if (f != fraction) { fraction = f; invalidate(); } }
        @Override protected void onDraw(Canvas canvas) {
            float s = Math.min(getWidth(), getHeight()), inset = dp(getContext(),3);
            float dx = (getWidth()-s)/2, dy = (getHeight()-s)/2;
            rect.set(dx+inset,dy+inset,dx+s-inset,dy+s-inset);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(getContext(),3)); p.setStrokeCap(Paint.Cap.ROUND);
            for (int i=0; i<24; i++) {
                p.setColor(i < Math.ceil(fraction*24) ? CORAL : 0xff484a43);
                canvas.drawArc(rect,-90+i*15,6,false,p);
            }
        }
    }

    private Ui() {}
}
