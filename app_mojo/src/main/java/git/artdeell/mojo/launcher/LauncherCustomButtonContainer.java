package git.artdeell.mojo.launcher;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.FrameLayout;

import git.artdeell.mojo.R;

import java.util.ArrayList;
import java.util.List;

/** Lays out saved dashboard buttons and optionally lets the editor drag them. */
public class LauncherCustomButtonContainer extends FrameLayout {
    public interface OnActionClickListener {
        void onActionClick(String action);
    }

    public interface OnButtonEditListener {
        void onButtonEdit(LauncherLayout.ButtonSpec spec, Button button);
    }

    private final List<LauncherLayout.ButtonSpec> mSpecs = new ArrayList<>();
    private boolean mEditable;
    private OnActionClickListener mActionListener;
    private OnButtonEditListener mEditListener;

    public LauncherCustomButtonContainer(Context context) {
        super(context);
        initialize();
    }

    public LauncherCustomButtonContainer(Context context, AttributeSet attrs) {
        super(context, attrs);
        initialize();
    }

    public LauncherCustomButtonContainer(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initialize();
    }

    private void initialize() {
        setClipChildren(false);
        setClipToPadding(false);
    }

    public void setButtons(List<LauncherLayout.ButtonSpec> specs, boolean editable,
                           OnActionClickListener actionListener, OnButtonEditListener editListener) {
        mSpecs.clear();
        if (specs != null) {
            for (LauncherLayout.ButtonSpec spec : specs) {
                if (spec != null) mSpecs.add(spec.copy());
            }
        }
        mEditable = editable;
        mActionListener = actionListener;
        mEditListener = editListener;
        rebuild();
    }

    public void clear() {
        mSpecs.clear();
        removeAllViews();
    }

    public List<LauncherLayout.ButtonSpec> getButtonSpecs() { return mSpecs; }

    public void addButton(LauncherLayout.ButtonSpec spec) {
        if (spec == null || mSpecs.size() >= LauncherLayout.MAX_BUTTONS) return;
        mSpecs.add(spec.copy());
        rebuild();
    }

    public void removeButton(LauncherLayout.ButtonSpec spec) {
        if (spec == null) return;
        for (int i = 0; i < mSpecs.size(); i++) {
            LauncherLayout.ButtonSpec current = mSpecs.get(i);
            if (current == spec || sameButton(current, spec)) {
                mSpecs.remove(i);
                rebuild();
                return;
            }
        }
    }

    private static boolean sameButton(LauncherLayout.ButtonSpec first,
                                      LauncherLayout.ButtonSpec second) {
        return java.util.Objects.equals(first.action, second.action)
                && java.util.Objects.equals(first.label, second.label)
                && Float.compare(first.x, second.x) == 0
                && Float.compare(first.y, second.y) == 0;
    }

    public void rebuild() {
        removeAllViews();
        for (LauncherLayout.ButtonSpec spec : mSpecs) addButtonView(spec);
        requestLayout();
    }

    private void addButtonView(final LauncherLayout.ButtonSpec spec) {
        final LauncherLayout.Action action = LauncherLayout.findAction(spec.action);
        if (action == null) return;
        final Button button = new Button(getContext());
        String label = spec.label == null || spec.label.trim().length() == 0
                ? action.getLabel(getContext()) : spec.label;
        button.setText(label);
        button.setTag(spec);
        button.setTextColor(Color.WHITE);
        button.setTextSize(12);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setAllCaps(false);
        button.setMinHeight(dp(44));
        button.setPadding(dp(10), dp(4), dp(10), dp(4));
        button.setCompoundDrawablePadding(dp(6));
        button.setCompoundDrawablesWithIntrinsicBounds(action.getIconResource(), 0, 0, 0);
        button.setBackgroundResource(R.drawable.orbit_modern_stat);
        if (button.getBackground() != null) {
            int opacity = LauncherLayout.isTransparencyEnabled(getContext())
                    ? LauncherLayout.getOpacity(getContext()) : 100;
            button.getBackground().mutate().setAlpha(Math.round(opacity * 255f / 100f));
        }
        button.setLayoutParams(new FrameLayout.LayoutParams(dp(144), dp(48)));
        if (mEditable) {
            button.setOnClickListener(v -> {
                if (mEditListener != null) mEditListener.onButtonEdit(spec, button);
            });
            button.setOnLongClickListener(v -> {
                if (mEditListener != null) mEditListener.onButtonEdit(spec, button);
                return true;
            });
            button.setOnTouchListener(new DragTouchListener(spec, button));
        } else {
            button.setOnClickListener(v -> {
                if (mActionListener != null) mActionListener.onActionClick(spec.action);
            });
        }
        addView(button);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int width = right - left;
        int height = bottom - top;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            Object tag = child.getTag();
            if (!(tag instanceof LauncherLayout.ButtonSpec)) continue;
            LauncherLayout.ButtonSpec spec = (LauncherLayout.ButtonSpec) tag;
            int childWidth = child.getMeasuredWidth();
            int childHeight = child.getMeasuredHeight();
            int childLeft = clamp(Math.round(spec.x * width - childWidth / 2f), 0,
                    Math.max(0, width - childWidth));
            int childTop = clamp(Math.round(spec.y * height - childHeight / 2f), 0,
                    Math.max(0, height - childHeight));
            child.layout(childLeft, childTop, childLeft + childWidth, childTop + childHeight);
        }
    }

    private final class DragTouchListener implements OnTouchListener {
        private final LauncherLayout.ButtonSpec mSpec;
        private final Button mButton;
        private float mDownRawX;
        private float mDownRawY;
        private boolean mDragged;

        DragTouchListener(LauncherLayout.ButtonSpec spec, Button button) {
            mSpec = spec;
            mButton = button;
        }

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mDownRawX = event.getRawX();
                    mDownRawY = event.getRawY();
                    mDragged = false;
                    ViewParent parent = view.getParent();
                    if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(event.getRawX() - mDownRawX) > dp(4)
                            || Math.abs(event.getRawY() - mDownRawY) > dp(4)) mDragged = true;
                    if (mDragged) move(mSpec, mButton, event.getRawX(), event.getRawY());
                    return true;
                case MotionEvent.ACTION_UP:
                    if (mDragged) {
                        move(mSpec, mButton, event.getRawX(), event.getRawY());
                        requestLayout();
                    } else {
                        mButton.performClick();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    requestLayout();
                    return true;
                default:
                    return false;
            }
        }

        private void move(LauncherLayout.ButtonSpec spec, Button button, float rawX, float rawY) {
            if (getWidth() <= 0 || getHeight() <= 0) return;
            int[] location = new int[2];
            getLocationOnScreen(location);
            float centerX = rawX - location[0];
            float centerY = rawY - location[1];
            spec.x = Math.max(0.05f, Math.min(0.95f, centerX / getWidth()));
            spec.y = Math.max(0.05f, Math.min(0.95f, centerY / getHeight()));
            int maxLeft = Math.max(0, getWidth() - button.getWidth());
            int maxTop = Math.max(0, getHeight() - button.getHeight());
            button.setX(clamp(centerX - button.getWidth() / 2f, 0, maxLeft));
            button.setY(clamp(centerY - button.getHeight() / 2f, 0, maxTop));
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
