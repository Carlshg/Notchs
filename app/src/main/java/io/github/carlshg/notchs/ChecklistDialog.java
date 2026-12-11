package io.github.carlshg.notchs;

import static io.github.carlshg.notchs.Ui.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputFilter;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class ChecklistDialog {
    private final Activity activity;
    private final Notchs app;
    private final LinearLayout list;
    final EditText input;
    final AlertDialog dialog;

    ChecklistDialog(Activity activity, String draft) {
        this.activity = activity;
        app = (Notchs) activity.getApplication();
        LinearLayout content = column(activity);
        pad(content,20,8,20,0);
        ScrollView scroll = new ScrollView(activity) {
            @Override protected void onMeasure(int w, int h) {
                int limit = Math.min(dp(activity,280),activity.getResources().getDisplayMetrics().heightPixels/3);
                super.onMeasure(w,MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST));
            }
        };
        list = column(activity);
        scroll.addView(list);
        content.addView(scroll,lp(activity,MATCH,WRAP));
        LinearLayout entry = row(activity);
        input = new EditText(activity);
        input.setSingleLine(true); input.setHint("New task");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(160)});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setText(draft);
        input.setSelection(input.length());
        input.setTextSize(16);
        input.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            add(); return true;
        });
        entry.addView(input,weight(activity,52));
        gap(entry,8);
        entry.addView(iconButton(activity,R.drawable.ic_plus,"Save task",RED,WHITE,this::add),lp(activity,48,48));
        content.addView(entry,lp(activity,MATCH,56));
        dialog = new AlertDialog.Builder(activity).setTitle("Your checklist").setView(content)
                .setPositiveButton("Done",(d,which) -> d.dismiss()).create();
        render();
    }

    void show() {
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private void add() {
        if (input.getText().toString().trim().isEmpty()) { input.setError("Enter a task"); return; }
        app.addTask(input.getText().toString());
        input.setText("");
        render();
    }

    private void render() {
        list.removeAllViews();
        if (app.tasks.isEmpty()) {
            TextView empty = text(activity,"Add your first task below.",14,SUB);
            list.addView(empty,lp(activity,MATCH,44));
        }
        for (Notchs.Task task : app.tasks) {
            LinearLayout row = row(activity);
            row.addView(NotchPanel.taskRow(activity,task,false,() -> { app.toggle(task); render(); }),
                    weight(activity,48));
            row.addView(iconButton(activity,R.drawable.ic_dismiss,"Delete " + task.title,WHITE,SUB,
                    () -> { app.remove(task); render(); }),lp(activity,48,48));
            list.addView(row,lp(activity,MATCH,48));
        }
    }
}
