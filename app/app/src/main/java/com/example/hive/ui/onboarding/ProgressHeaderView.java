package com.example.hive.ui.onboarding;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.hive.R;

import java.util.ArrayList;
import java.util.List;

/** Barre de progression en hexagones, animee lors du changement d'etape. */
public final class ProgressHeaderView extends FrameLayout {

    private static final int STEPS = 10;

    private final List<ImageView> hexes = new ArrayList<>();
    private final TextView badge;
    private int currentStep;

    public ProgressHeaderView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClipChildren(false);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));

        int size = dp(25);
        int gap = dp(4);
        for (int i = 0; i < STEPS; i++) {
            ImageView hex = new ImageView(context);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, dp(28));
            if (i > 0) {
                params.setMarginStart(gap);
            }
            hex.setLayoutParams(params);
            hex.setScaleType(ImageView.ScaleType.FIT_CENTER);
            hex.setImageResource(R.drawable.bg_hex_small);
            row.addView(hex);
            hexes.add(hex);
        }
        addView(row);

        badge = new TextView(context);
        badge.setLayoutParams(new LayoutParams(dp(25), dp(25), Gravity.TOP | Gravity.START));
        badge.setBackgroundResource(R.drawable.onb_badge);
        badge.setTextColor(getResources().getColor(R.color.white));
        badge.setTextSize(10);
        badge.setGravity(Gravity.CENTER);
        addView(badge);
    }

    /** Met à jour la progression ; l'animation fait defiler le remplissage hexagone par hexagone. */
    public void setProgress(int percent, boolean animate) {
        int target = Math.round(percent / (100f / STEPS));
        badge.setText(percent + "%");
        if (!animate) {
            applyStep(target);
            positionBadge(target);
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(currentStep, target);
        animator.setDuration(650);
        animator.addUpdateListener(animation -> {
            int step = (int) animation.getAnimatedValue();
            applyStep(step);
            positionBadge(Math.max(1, step));
        });
        animator.start();
    }

    private void applyStep(int step) {
        currentStep = step;
        for (int i = 0; i < STEPS; i++) {
            hexes.get(i).setImageResource(i < step
                    ? R.drawable.bg_hex_amber : R.drawable.bg_hex_small);
        }
    }

    private void positionBadge(int step) {
        post(() -> {
            int hexWidth = dp(25);
            int gap = dp(4);
            int rowWidth = STEPS * hexWidth + (STEPS - 1) * gap;
            int left = (getWidth() - rowWidth) / 2 + (step - 1) * (hexWidth + gap);
            badge.setX(left);
            badge.setY(dp(26));
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
