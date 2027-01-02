package io.github.daivietpda.recentapps;

import android.content.Context;
import android.view.Choreographer;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/** The cards in a row, in a column or in a curve, the chosen one in the middle. */
final class CardStrip extends ViewGroup implements Choreographer.FrameCallback {
    private static final float UNFOCUSED_SHADE = 0.25f;
    private static final float TURN = 38;  // degrees
    private static final int CLOSING = 200;  // milliseconds

    private final List<Card> cards = new ArrayList<>();
    private Prefs prefs;
    private int cardWidth;

    private int target;       // may be outside of the cards when they are a loop
    private float position;   // follows the target
    private float gap;        // of a card that was closed, 1 for the whole card
    private int gapSide = 1;  // where the cards come from that fill it
    private boolean active = true;
    private long lastFrame;

    CardStrip(Context context, Prefs prefs) {
        super(context);
        this.prefs = prefs;
        setClipChildren(false);
    }

    void show(List<Card> shown, int chosen) {
        removeAllViews();
        cards.clear();
        cards.addAll(shown);
        for (Card card : cards) addView(card);
        cardWidth = 0;
        target = chosen;
        position = chosen;
        gap = 0;
        requestLayout();
    }

    /** The settings are different now. */
    void refresh() {
        if (!cards.isEmpty()) {
            target = Geometry.card(target, cards.size());
            position = target;
        }
        cardWidth = 0;
        requestLayout();
    }

    boolean isEmpty() {
        return cards.isEmpty();
    }

    List<Card> cards() {
        return cards;
    }

    Card chosen() {
        return cards.isEmpty() ? null : cards.get(Geometry.card(target, cards.size()));
    }

    /** Whether the chosen card is the one that the next press is for, and not the button. */
    void setActive(boolean active) {
        this.active = active;
        place();
    }

    void move(int by) {
        if (cards.isEmpty()) return;
        target = Geometry.step(target, by, cards.size(), prefs.loop, loops());
        animateCards();
        announce();
    }

    /** Takes the chosen card away and chooses the next one. */
    void closeChosen() {
        Card closed = chosen();
        if (closed == null) return;
        int index = cards.indexOf(closed);
        cards.remove(closed);
        if (vertical()) closed.animate().translationXBy(-getWidth() / 2f);
        else closed.animate().translationYBy(-getHeight() / 2f);
        closed.animate().alpha(0).setDuration(CLOSING).withEndAction(() -> removeView(closed));
        if (cards.isEmpty()) return;
        boolean last = index == cards.size();
        target = !last ? index : loops() ? 0 : index - 1;
        gapSide = last && !loops() ? -1 : 1;
        position = target;
        gap = 1;
        animateCards();
        announce();
    }

    /** Takes all cards away. */
    void closeAll(Runnable done) {
        float way = vertical() ? -getWidth() : -getHeight();
        for (Card card : cards) {
            if (vertical()) card.animate().translationXBy(way);
            else card.animate().translationYBy(way);
            card.animate().alpha(0).setDuration(CLOSING);
        }
        cards.clear();
        postDelayed(done, CLOSING);
    }

    private void announce() {
        Card card = chosen();
        if (card != null && card.getContentDescription() != null) announceForAccessibility(card.getContentDescription());
    }

    private boolean vertical() {
        return prefs.type == Prefs.VERTICAL;
    }

    private float pitch() {
        float length = vertical() ? Card.height(cardWidth) : cardWidth;
        return length * (1 + prefs.spacing / 100f);
    }

    private boolean loops() {
        if (!prefs.loop || cards.isEmpty()) return false;
        return vertical() ? Geometry.canLoop(cards.size(), pitch(), Card.height(cardWidth), getHeight())
                : Geometry.canLoop(cards.size(), pitch(), cardWidth, getWidth());
    }

    // Movement

    private void animateCards() {
        if (lastFrame != 0) return;
        lastFrame = System.nanoTime();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void doFrame(long now) {
        float milliseconds = Math.max(1, Math.min(50, (now - lastFrame) / 1e6f));
        position = Geometry.approach(position, target, milliseconds);
        gap = Geometry.approach(gap, 0, milliseconds);
        place();
        if (position == target && gap == 0 || !isAttachedToWindow()) {
            lastFrame = 0;
            // Small numbers again, however often the user went round.
            if (!cards.isEmpty()) {
                target = Geometry.card(target, cards.size());
                position = target;
            }
            return;
        }
        lastFrame = now;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, MeasureSpec.getSize(heightSpec));
        int wanted = width * prefs.size / 100;
        if (wanted != cardWidth) {
            cardWidth = wanted;
            for (Card card : cards) card.resize(cardWidth);
        }
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cardWidth, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Card.height(cardWidth), MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        // All in the middle; place() then moves them.
        for (int i = 0; i < getChildCount(); i++) {
            View card = getChildAt(i);
            int x = (right - left - card.getMeasuredWidth()) / 2;
            int y = (bottom - top - card.getMeasuredHeight()) / 2;
            card.layout(x, y, x + card.getMeasuredWidth(), y + card.getMeasuredHeight());
        }
        place();
    }

    private void place() {
        if (cardWidth == 0) return;
        boolean loop = loops();
        float pitch = pitch();
        float screen = vertical() ? getHeight() : getWidth();
        float length = vertical() ? Card.height(cardWidth) : cardWidth;
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            float offset = Geometry.offset(i, position, cards.size(), loop);
            if (gapSide > 0 ? offset > -0.5f : offset < 0.5f) offset += gapSide * gap;
            float away = Math.abs(offset);
            float scale = Geometry.scale(offset, prefs.unfocused / 100f);
            float along = offset * pitch;
            float turn = 0;
            if (prefs.type == Prefs.PERSPECTIVE) {
                // Turned cards look narrower, so they come closer.
                turn = -TURN * Math.max(-1, Math.min(1, offset));
                along *= 1 - 0.12f * Math.min(1, away);
            }
            boolean seen = Math.abs(along) < (screen + length) / 2;
            card.setVisibility(seen ? VISIBLE : INVISIBLE);
            if (!seen) continue;
            card.setTranslationX(vertical() ? 0 : along);
            card.setTranslationY(vertical() ? along : 0);
            card.setTranslationZ(-away);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setCameraDistance(cardWidth * 6f);
            card.setRotationY(turn);
            card.setAlpha(1);
            card.setShade(active ? UNFOCUSED_SHADE * Math.min(1, away) : UNFOCUSED_SHADE * 2);
        }
    }
}
