package com.abuhamza.prayerwidget;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

public class WheelPicker extends RecyclerView {

    public interface OnValueChangeListener {
        void onValueChange(WheelPicker picker, int oldValue, int newValue);
    }

    private static final int LOOPS = 1000; // wrap-around is faked with a very long list

    private final LinearLayoutManager layoutManager;
    private final LinearSnapHelper snapHelper = new LinearSnapHelper();
    private final WheelAdapter adapter = new WheelAdapter();

    private String[] displayed;
    private int min = 0, max = 0, value = 0;
    private boolean wrap = true;
    private int itemHeight = 0;
    private OnValueChangeListener listener;

    public WheelPicker(Context context) { this(context, null); }

    public WheelPicker(Context context, AttributeSet attrs) { this(context, attrs, 0); }

    public WheelPicker(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        layoutManager = new LinearLayoutManager(context, RecyclerView.VERTICAL, false);
        setLayoutManager(layoutManager);
        setAdapter(adapter);
        setItemAnimator(null);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setClipToPadding(false);
        snapHelper.attachToRecyclerView(this);

        addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                updateVisuals();
            }

            @Override
            public void onScrollStateChanged(@NonNull RecyclerView rv, int state) {
                if (state == RecyclerView.SCROLL_STATE_IDLE) commitSelection();
            }
        });
    }

    // ----- NumberPicker-like API -----

    public void setMinValue(int v) { min = v; dataChanged(); }

    public void setMaxValue(int v) { max = v; dataChanged(); }

    public void setDisplayedValues(String[] v) { displayed = v; dataChanged(); }

    public void setWrapSelectorWheel(boolean w) { wrap = w; dataChanged(); }

    public void setOnValueChangedListener(OnValueChangeListener l) { listener = l; }

    public void setValue(int v) {
        value = Math.max(min, Math.min(max, v));
        scrollToValue();
    }

    // Live value: whatever row is in the middle right now, even mid-scroll
    public int getValue() {
        View snap = snapHelper.findSnapView(layoutManager);
        if (snap != null) {
            return min + indexOf(layoutManager.getPosition(snap));
        }
        return value;
    }

    // ----- internals -----

    private int count() { return Math.max(0, max - min + 1); }

    private int indexOf(int position) {
        int n = count();
        return n == 0 ? 0 : (wrap ? position % n : position);
    }

    private int positionFor(int v) {
        int n = count();
        int idx = v - min;
        return wrap ? (LOOPS / 2) * n + idx : idx;
    }

    private void dataChanged() {
        value = Math.max(min, Math.min(max, value));
        adapter.notifyDataSetChanged();
        scrollToValue();
    }

    private void scrollToValue() {
        if (itemHeight == 0 || count() == 0) return; // applied once the size is known
        layoutManager.scrollToPositionWithOffset(positionFor(value), 0);
        post(this::updateVisuals);
    }

    private void commitSelection() {
        View snap = snapHelper.findSnapView(layoutManager);
        if (snap == null) return;
        int newValue = min + indexOf(layoutManager.getPosition(snap));
        if (newValue != value) {
            int old = value;
            value = newValue;
            if (listener != null) listener.onValueChange(this, old, newValue);
        }
    }

    // Selected row: full size and bright. Neighbours: smaller and faded.
    private void updateVisuals() {
        if (itemHeight == 0) return;
        float center = getHeight() / 2f;
        for (int i = 0; i < getChildCount(); i++) {
            View c = getChildAt(i);
            float dist = Math.abs((c.getTop() + c.getBottom()) / 2f - center) / itemHeight;
            c.setAlpha(Math.max(0.25f, 1f - 0.55f * dist));
            float scale = Math.max(0.8f, 1f - 0.12f * dist);
            c.setScaleX(scale);
            c.setScaleY(scale);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        int newItemHeight = h / 3; // three rows are visible
        if (newItemHeight > 0 && newItemHeight != itemHeight) {
            itemHeight = newItemHeight;
            post(() -> {
                setPadding(0, itemHeight, 0, itemHeight);
                adapter.notifyDataSetChanged();
                scrollToValue();
            });
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        updateVisuals();
    }

    // Stop the sheet's ScrollView from stealing vertical drags
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return super.dispatchTouchEvent(e);
    }

    private class WheelAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override
        public int getItemCount() {
            int n = count();
            return n == 0 ? 0 : (wrap ? n * LOOPS : n);
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView tv = new TextView(parent.getContext());
            tv.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(itemHeight, 1)));
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(Color.parseColor("#FAFAFA"));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
            return new RecyclerView.ViewHolder(tv) { };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            TextView tv = (TextView) holder.itemView;
            ViewGroup.LayoutParams lp = tv.getLayoutParams();
            if (lp.height != itemHeight && itemHeight > 0) {
                lp.height = itemHeight;
                tv.setLayoutParams(lp);
            }
            int idx = indexOf(position);
            tv.setText(displayed != null && idx < displayed.length
                    ? displayed[idx] : String.valueOf(min + idx));
        }
    }
}