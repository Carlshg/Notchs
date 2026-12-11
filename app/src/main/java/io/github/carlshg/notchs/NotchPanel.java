package io.github.carlshg.notchs;

import static io.github.carlshg.notchs.Ui.*;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.MediaDescription;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class NotchPanel extends LinearLayout {
    enum Page { MUSIC, FOCUS, DAY }

    interface Host {
        void sizeChanged();
        void open(String destination);
    }

    private final Notchs app;
    private final Host host;
    private final Runnable observe = this::refresh;
    private final Context c;
    private boolean expanded, watching;
    private int headroom, cameraCenter, cameraWidth, maxHeight = Integer.MAX_VALUE;
    private final Paint cameraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Page page = Page.DAY;
    private LinearLayout surface, body;
    private TextView dateLabel, clockLabel, compactText;
    private ImageView compactIcon;
    private String structure = "";
    private Runnable bind;
    private final SimpleDateFormat shortDate = new SimpleDateFormat("EEE, d MMM", Locale.getDefault());

    NotchPanel(Context context, boolean expanded, Host host) {
        super(context);
        this.c = context;
        this.app = (Notchs) c.getApplicationContext();
        this.host = host;
        this.expanded = expanded;
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        cameraPaint.setColor(BLACK);
        setClipToPadding(false);
        rebuild();
    }

    boolean expanded() { return expanded; }
    Page page() { return page; }

    void select(Page selected) {
        page = selected;
        if (!expanded) setExpanded(true);
        else rebuild();
    }

    void setExpanded(boolean value) {
        if (value == expanded) return;
        expanded = value;
        rebuild();
        host.sizeChanged();
        surface.setPivotY(0);
        surface.setScaleY(value ? .87f : .94f);
        surface.setAlpha(.86f);
        surface.animate().scaleY(1).alpha(1).setDuration(155).start();
    }

    private void openCompact() {
        if (app.timer.phase == FocusTimer.RUNNING || app.timer.phase == FocusTimer.PAUSED) page = Page.FOCUS;
        else if (app.media.isPlaying()) page = Page.MUSIC;
        setExpanded(true);
    }

    void geometry(int reserved, int limit, int center, int width) {
        if (headroom == reserved && maxHeight == limit && cameraCenter == center && cameraWidth == width) return;
        headroom = reserved;
        maxHeight = limit;
        cameraCenter = center;
        cameraWidth = width;
        setSurfacePadding();
        requestLayout();
        invalidate();
    }

    private void setSurfacePadding() {
        // Keep the system bar clear even when the expanded panel scrolls on a short screen.
        setPadding(0,headroom,0,expanded ? 0 : dp(c,10));
        int side = dp(c, expanded ? 14 : 12);
        surface.setPadding(side,dp(c, expanded ? 3 : 0),side,dp(c, expanded ? 12 : 0));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (headroom == 0 || cameraWidth == 0) return;
        // Only the lens-width neck extends into the status bar. The pill itself stays below it.
        float width = Math.min(getWidth(),cameraWidth + dp(c,4));
        float left = Math.max(0,Math.min(cameraCenter - width/2f,getWidth() - width));
        canvas.drawRoundRect(left,0,left+width,headroom+dp(c,18),width/2f,width/2f,cameraPaint);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int mode = MeasureSpec.getMode(heightSpec);
        int limit = mode == MeasureSpec.UNSPECIFIED ? maxHeight : Math.min(maxHeight, MeasureSpec.getSize(heightSpec));
        if (limit < (1 << 29)) heightSpec = MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST);
        super.onMeasure(widthSpec, heightSpec);
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); watchVisibility(); }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (app != null) watchVisibility();
    }
    @Override protected void onDetachedFromWindow() {
        if (watching) app.unwatch(observe);
        watching = false;
        super.onDetachedFromWindow();
    }
    private void watchVisibility() {
        boolean visible = isAttachedToWindow() && getWindowVisibility() == VISIBLE;
        if (visible == watching) return;
        watching = visible;
        if (visible) app.watch(observe); else app.unwatch(observe);
    }

    private void rebuild() {
        removeAllViews();
        structure = "";
        bind = null;
        surface = column(c);
        setOnClickListener(null);
        setClickable(false);
        setFocusable(false);
        setContentDescription(null);
        setSurfacePadding();
        if (!expanded) {
            surface.setBackground(bg(c, BLACK, 24));
            addView(surface, lp(c,MATCH,WRAP));
            LinearLayout strip = row(c);
            strip.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            surface.addView(strip, lp(c,MATCH,38));
            compactIcon = icon(c,R.drawable.ic_notch,CORAL);
            strip.addView(compactIcon, lp(c,19,19));
            gap(strip,6);
            compactText = text(c,"",13,WHITE);
            medium(compactText); single(compactText);
            strip.addView(compactText,weight(c,WRAP));
            setFocusable(true);
            setOnClickListener(v -> openCompact());
        } else {
            ScrollView scroll = new ScrollView(c);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setBackground(bg(c,BLACK,25));
            scroll.setClipToOutline(true);
            scroll.addView(surface);
            addView(scroll,lp(c,MATCH,WRAP));
            LinearLayout head = row(c);
            head.setBackground(ripple(c,BLACK,18));
            head.setFocusable(true);
            head.setContentDescription("Collapse notch");
            head.setOnClickListener(v -> setExpanded(false));
            pad(head,5,0,4,0);
            dateLabel = text(c,"",12,SOFT); mono(dateLabel); single(dateLabel);
            head.addView(dateLabel,weight(c,WRAP));
            clockLabel = text(c,"",12,WHITE); mono(clockLabel);
            head.addView(clockLabel);
            gap(head,8);
            head.addView(icon(c,R.drawable.ic_collapse,SOFT),lp(c,17,17));
            surface.addView(head,lp(c,MATCH,48));

            LinearLayout tabs = row(c);
            tabs.setBackground(bg(c,TILE,24));
            pad(tabs,3,2,3,2);
            for (Page item : Page.values()) {
                String name = item == Page.MUSIC ? "Music" : item == Page.FOCUS ? "Focus" : "Day";
                boolean selected = page == item;
                TextView tab = button(c,name,selected ? 0xffe6e5df : TILE,selected ? INK : SOFT,() -> select(item));
                tab.setSelected(selected);
                tab.setMinHeight(0);
                pad(tab,2,0,2,0);
                tabs.addView(tab,weight(c,44));
            }
            surface.addView(tabs,lp(c,MATCH,WRAP));
            body = column(c);
            pad(body,5,12,5,0);
            surface.addView(body,lp(c,MATCH,WRAP));
        }
        refresh();
    }

    private void refresh() {
        if (app == null) return;
        long remaining = app.timer.remaining(SystemClock.elapsedRealtime());
        if (!expanded) {
            String label = app.clock();
            int symbol = app.charging ? R.drawable.ic_charging : R.drawable.ic_notch;
            if (app.timer.phase == FocusTimer.RUNNING || app.timer.phase == FocusTimer.PAUSED) {
                symbol = R.drawable.ic_focus;
                label = FocusTimer.label(remaining);
            } else if (app.media.hasPlayer()) {
                MediaDescription d = app.media.description();
                symbol = app.media.isPlaying() ? R.drawable.ic_equalizer : R.drawable.ic_music;
                if (d != null && !TextUtils.isEmpty(d.getTitle())) label = d.getTitle().toString();
            }
            compactText.setText(label);
            compactIcon.setImageResource(symbol);
            setContentDescription("Open notch, " + label);
            return;
        }
        dateLabel.setText(shortDate.format(new Date()));
        clockLabel.setText(app.clock());

        String key = page.name();
        switch (page) {
            case FOCUS: key += "/" + app.timer.phase + "/" + app.timer.minutes; break;
            case MUSIC: key += "/" + app.media.allowed() + "/" + app.media.hasPlayer(); break;
            case DAY: key += "/" + app.taskRevision; break;
        }
        if (!structure.equals(key)) {
            structure = key;
            body.removeAllViews();
            switch (page) {
                case MUSIC: bind = music(); break;
                case FOCUS: bind = focus(); break;
                case DAY: bind = day(); break;
            }
        }
        if (bind != null) bind.run();
    }

    private Runnable music() {
        MediaSource media = app.media;
        boolean allowed = media.allowed();
        boolean player = allowed && media.hasPlayer();
        LinearLayout track = row(c);
        ImageView art = new ImageView(c);
        art.setBackground(bg(c,0xff3a2722,12)); art.setClipToOutline(true);
        art.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        track.addView(art,lp(c,52,52));
        gap(track,12);
        LinearLayout labels = column(c);
        TextView title = text(c,"",18,WHITE); medium(title); single(title);
        TextView artist = text(c,"",13,SOFT); artist.setMaxLines(2); artist.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(title); gap(labels,4); labels.addView(artist);
        track.addView(labels,weight(c,WRAP));
        body.addView(track,lp(c,MATCH,WRAP));
        gap(body,10);
        if (!player) {
            art.setImageResource(R.drawable.ic_music); art.setColorFilter(CORAL); pad(art,14,14,14,14);
            title.setText(allowed ? "Nothing playing" : "Connect your music");
            artist.setText(allowed ? "Start a track in your music app." : "Android uses notification access for playback controls.");
            if (!allowed) body.addView(button(c,"Connect media",TILE,WHITE,() -> host.open("media")),
                    lp(c,MATCH,48));
            return () -> {};
        }

        LinearLayout controls = row(c);
        controls.setGravity(Gravity.CENTER);
        ImageButton prev = iconButton(c,R.drawable.ic_previous,"Previous track",TILE,WHITE,
                () -> media.command(PlaybackState.ACTION_SKIP_TO_PREVIOUS));
        ImageButton toggle = iconButton(c,R.drawable.ic_play,"Play",CORAL,INK,() -> media.command(media.toggleActions()));
        ImageButton next = iconButton(c,R.drawable.ic_next,"Next track",TILE,WHITE,
                () -> media.command(PlaybackState.ACTION_SKIP_TO_NEXT));
        controls.addView(prev,lp(c,48,48)); gap(controls,10);
        controls.addView(toggle,lp(c,60,48)); gap(controls,10); controls.addView(next,lp(c,48,48));
        body.addView(controls,lp(c,MATCH,48));
        return () -> {
            MediaDescription desc = media.description();
            CharSequence name = desc == null ? null : desc.getTitle();
            CharSequence subtitle = desc == null ? null : desc.getSubtitle();
            title.setText(TextUtils.isEmpty(name) ? "Now playing" : name);
            artist.setText(TextUtils.isEmpty(subtitle) ? media.appName(c) : subtitle);
            Bitmap bitmap = desc == null ? null : desc.getIconBitmap();
            if (bitmap == null) {
                art.setImageResource(R.drawable.ic_music); art.setColorFilter(CORAL); pad(art,14,14,14,14);
            } else if (art.getTag() != bitmap) {
                pad(art,0,0,0,0); art.clearColorFilter();
                art.setScaleType(ImageView.ScaleType.CENTER_CROP);
                art.setImageBitmap(bitmap);
            }
            art.setTag(bitmap);
            boolean playing = media.isPlaying();
            toggle.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
            toggle.setContentDescription(playing ? "Pause" : "Play");
            available(toggle,media.supports(media.toggleActions()));
            available(prev,media.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS));
            available(next,media.supports(PlaybackState.ACTION_SKIP_TO_NEXT));
        };
    }

    private static void available(View control, boolean enabled) {
        control.setEnabled(enabled); control.setAlpha(enabled ? 1f : .32f);
    }

    private Runnable focus() {
        int phase = app.timer.phase;
        LinearLayout readout = row(c);
        Ui.Dial dial = new Ui.Dial(c);
        readout.addView(dial,lp(c,44,44)); gap(readout,12);
        LinearLayout labels = column(c);
        String state = phase == FocusTimer.RUNNING ? "In focus" : phase == FocusTimer.PAUSED ? "Paused"
                : phase == FocusTimer.FINISHED ? "Session complete" : "Focus session";
        TextView value = text(c,"",30,WHITE); mono(value);
        labels.addView(text(c,state,12,SOFT)); labels.addView(value);
        readout.addView(labels,weight(c,WRAP));
        body.addView(readout,lp(c,MATCH,WRAP));
        if (phase == FocusTimer.READY || phase == FocusTimer.FINISHED) {
            LinearLayout presets = row(c);
            for (int minutes : new int[]{15,25,45}) {
                TextView b = button(c,minutes + " min",BLACK,minutes == app.timer.minutes ? CORAL : SOFT,
                        () -> app.resetTimer(minutes));
                b.setSelected(minutes == app.timer.minutes);
                presets.addView(b,weight(c,48));
            }
            body.addView(presets,lp(c,MATCH,48));
        } else gap(body,10);
        LinearLayout actions = row(c);
        String label = phase == FocusTimer.RUNNING ? "Pause timer" : phase == FocusTimer.PAUSED ? "Resume timer"
                : phase == FocusTimer.FINISHED ? "Start again" : "Start focus";
        actions.addView(button(c,label,CORAL,INK,app::toggleTimer),weight(c,48));
        if (phase != FocusTimer.READY) {
            gap(actions,8);
            actions.addView(iconButton(c,R.drawable.ic_reset,"Reset timer",TILE,WHITE,
                    () -> app.resetTimer(app.timer.minutes)),lp(c,48,48));
        }
        body.addView(actions,lp(c,MATCH,48));
        return () -> {
            long left = app.timer.remaining(SystemClock.elapsedRealtime());
            value.setText(FocusTimer.label(left));
            dial.setFraction(left / (float) app.timer.duration());
        };
    }

    private Runnable day() {
        LinearLayout info = row(c);
        TextView heading = text(c,"Checklist",19,WHITE); medium(heading);
        info.addView(heading,weight(c,WRAP));
        ImageView batteryIcon = icon(c,R.drawable.ic_battery,SOFT);
        info.addView(batteryIcon,lp(c,17,17)); gap(info,4);
        TextView power = text(c,"",12,SOFT); mono(power); info.addView(power);
        body.addView(info,lp(c,MATCH,32));
        if (app.tasks.isEmpty()) {
            body.addView(text(c,"Your checklist is clear.",14,SOFT),lp(c,MATCH,36));
        } else {
            for (int i = 0; i < Math.min(3,app.tasks.size()); i++) {
                Notchs.Task task = app.tasks.get(i);
                body.addView(taskRow(c,task,true,() -> app.toggle(task)),lp(c,MATCH,48));
            }
        }
        gap(body,6);
        String action = app.tasks.isEmpty() ? "Add a task" : "Manage checklist (" + app.tasks.size() + ")";
        body.addView(button(c,action,TILE,WHITE,() -> host.open("tasks")),lp(c,MATCH,48));
        return () -> {
            power.setText(app.battery < 0 ? "—" : app.battery + "%");
            power.setContentDescription((app.charging ? "Charging, " : "Battery, ") + power.getText());
            batteryIcon.setImageResource(app.charging ? R.drawable.ic_charging : R.drawable.ic_battery);
        };
    }

    static LinearLayout taskRow(Context c, Notchs.Task task, boolean dark, Runnable change) {
        LinearLayout row = row(c);
        row.setFocusable(true);
        row.setBackground(ripple(c,dark ? BLACK : WHITE,10));
        row.setContentDescription((task.done ? "Completed, " : "Incomplete, ") + task.title);
        row.setOnClickListener(v -> change.run());
        FrameLayout box = new FrameLayout(c);
        android.graphics.drawable.GradientDrawable outline = bg(c,task.done ? (dark ? CORAL : RED) : 0,7);
        if (!task.done) outline.setStroke(dp(c,1.5f),dark ? SOFT : SUB);
        box.setBackground(outline);
        if (task.done) box.addView(icon(c,R.drawable.ic_check,dark ? INK : WHITE),
                new FrameLayout.LayoutParams(dp(c,15),dp(c,15),Gravity.CENTER));
        row.addView(box,lp(c,21,21)); gap(row,10);
        TextView title = text(c,task.title,15,task.done ? (dark ? SOFT : SUB) : (dark ? WHITE : INK));
        single(title);
        if (task.done) title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        row.addView(title,weight(c,WRAP));
        return row;
    }
}
