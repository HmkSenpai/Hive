package com.example.hive.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.R;
import com.example.hive.data.FakeFeedRepository;
import com.example.hive.data.FeedRepository;
import com.example.hive.model.FeedPost;
import com.example.hive.util.RelativeTime;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Écran 6 : fil d'actualités, pile d'annonces épinglées et en-tête collant. */
public final class FeedFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_SCHOOL = 1;
    private static final int FILTER_ROOM = 2;
    private static final int FILTER_SITE = 3;

    private FeedRepository repository;
    private List<FeedPost> posts;
    private List<FeedPost> pinned;

    private final List<View> cards = new ArrayList<>();
    private final List<Integer> cardPosts = new ArrayList<>();
    private boolean animating;
    private boolean swiped;

    private FrameLayout cardArea;
    private LinearLayout pinnedDots;
    private View annoncesHeader;
    private ScrollView feedScroll;
    private LinearLayout announcementList;
    private EditText search;
    private TextView chipAll;
    private TextView chipSchool;
    private TextView chipRoom;
    private TextView chipSite;
    private int filter = FILTER_ALL;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_feed, container, false);

        repository = new FakeFeedRepository();
        posts = repository.getPosts();
        pinned = repository.getPinnedPosts();

        feedScroll = view.findViewById(R.id.feedScroll);
        cardArea = view.findViewById(R.id.cardArea);
        pinnedDots = view.findViewById(R.id.pinnedDots);
        annoncesHeader = view.findViewById(R.id.annoncesHeader);
        announcementList = view.findViewById(R.id.announcementList);
        search = view.findViewById(R.id.feedSearch);
        chipAll = view.findViewById(R.id.chipAll);
        chipSchool = view.findViewById(R.id.chipSchool);
        chipRoom = view.findViewById(R.id.chipRoom);
        chipSite = view.findViewById(R.id.chipSite);

        buildStack(inflater);
        renderDots();
        renderAnnouncements();
        updateChips();

        // L'en-tête des annonces se fige quand son haut atteint celui du ScrollView.
        feedScroll.setOnScrollChangeListener((v, x, scrollY, oldX, oldY) -> {
            int threshold = annoncesHeader.getTop();
            annoncesHeader.setTranslationY(Math.max(0, scrollY - threshold));
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { renderAnnouncements(); }
        });

        chipAll.setOnClickListener(v -> selectFilter(FILTER_ALL));
        chipSchool.setOnClickListener(v -> selectFilter(FILTER_SCHOOL));
        chipRoom.setOnClickListener(v -> selectFilter(FILTER_ROOM));
        chipSite.setOnClickListener(v -> selectFilter(FILTER_SITE));

        view.findViewById(R.id.seeAllAnnouncements).setOnClickListener(v ->
                feedScroll.smoothScrollTo(0, annoncesHeader.getTop()));
        View.OnClickListener soon = v -> Toast.makeText(requireContext(), R.string.feed_soon,
                Toast.LENGTH_SHORT).show();
        view.findViewById(R.id.seeAllPinned).setOnClickListener(soon);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** Cinq cartes empilées : la dernière ajoutée est au premier plan, les autres sont derrière. */
    private void buildStack(LayoutInflater inflater) {
        cards.clear();
        cardPosts.clear();
        for (int i = pinned.size() - 1; i >= 0; i--) {
            View card = inflater.inflate(R.layout.item_pinned, cardArea, false);
            card.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            bindCard(card, i);
            attachCardListeners(card);
            cardArea.addView(card);
            cards.add(card);
            cardPosts.add(i);
        }
    }

    private void attachCardListeners(View card) {
        card.setOnClickListener(v -> {
            if (v != cards.get(cards.size() - 1)) {
                return;
            }
            if (swiped) {
                swiped = false;
                return;
            }
            advance(1);
        });
        card.setOnTouchListener(new View.OnTouchListener() {
            private float startX;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (v != cards.get(cards.size() - 1)) {
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = event.getX();
                } else if (event.getAction() == MotionEvent.ACTION_UP) {
                    float dx = event.getX() - startX;
                    if (Math.abs(dx) > 40) {
                        swiped = true;
                        advance(dx < 0 ? 1 : -1);
                    }
                }
                return false;
            }
        });
    }

    /** La carte de devant glisse hors de la pile ; la suivante apparaît derrière elle. */
    private void advance(int step) {
        if (animating || cards.size() < 2) {
            return;
        }
        animating = true;
        int last = cards.size() - 1;
        View front = cards.get(last);
        float width = front.getWidth();
        front.animate().translationX(-step * width).alpha(0).setDuration(200).withEndAction(() -> {
            int index = (cardPosts.get(last) + step + pinned.size()) % pinned.size();
            bindCard(front, index);
            front.setTranslationX(0);
            front.setAlpha(1);
            // La carte repasse au fond de la pile (derrière les deux cartes grises).
            cardArea.removeView(front);
            cardArea.addView(front, 0);
            cards.remove(last);
            cards.add(0, front);
            cardPosts.remove(last);
            cardPosts.add(0, index);
            renderDots();
            animating = false;
        });
    }

    private void bindCard(View card, int postIndex) {
        FeedPost post = pinned.get(postIndex);
        ((TextView) card.findViewById(R.id.pinnedTag)).setText(post.getScope() == FeedPost.Scope.ALL
                ? R.string.feed_filter_school : R.string.feed_filter_room);
        ((TextView) card.findViewById(R.id.pinnedTime)).setText(
                RelativeTime.format(post.getPublishedAt()));
        ((TextView) card.findViewById(R.id.pinnedTitle)).setText(post.getTitle());
        ((TextView) card.findViewById(R.id.pinnedBody)).setText(post.getBody());
        card.findViewById(R.id.pinnedLink).setOnClickListener(v -> Toast.makeText(
                requireContext(), R.string.feed_soon, Toast.LENGTH_SHORT).show());
    }

    private void renderDots() {
        pinnedDots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(7 * density);
        int gap = Math.round(4 * density);
        int active = cardPosts.isEmpty() ? 0 : cardPosts.get(cardPosts.size() - 1);
        for (int i = 0; i < 5; i++) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(0, 0, i == 4 ? 0 : gap, 0);
            dot.setLayoutParams(params);
            dot.setBackgroundResource(i == active
                    ? R.drawable.bg_dot_active : R.drawable.bg_dot);
            pinnedDots.addView(dot);
        }
    }

    private void selectFilter(int value) {
        filter = value;
        updateChips();
        renderAnnouncements();
        feedScroll.smoothScrollTo(0, annoncesHeader.getTop());
    }

    private void updateChips() {
        chipAll.setBackgroundResource(filter == FILTER_ALL
                ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chipSchool.setBackgroundResource(filter == FILTER_SCHOOL
                ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chipRoom.setBackgroundResource(filter == FILTER_ROOM
                ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        chipSite.setBackgroundResource(filter == FILTER_SITE
                ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
    }

    private void renderAnnouncements() {
        announcementList.removeAllViews();
        String query = search.getText().toString().trim().toLowerCase(Locale.FRENCH);
        List<FeedPost> shown = new ArrayList<>();
        for (FeedPost post : posts) {
            if (post.isPinned()) {
                continue;
            }
            if (filter == FILTER_SCHOOL && (post.getSource() != FeedPost.Source.INTERNAL
                    || post.getScope() != FeedPost.Scope.ALL)) {
                continue;
            }
            if (filter == FILTER_ROOM && post.getScope() != FeedPost.Scope.SALLE) {
                continue;
            }
            if (filter == FILTER_SITE && post.getSource() != FeedPost.Source.SCHOOL_SITE) {
                continue;
            }
            if (!query.isEmpty() && !post.getTitle().toLowerCase(Locale.FRENCH).contains(query)
                    && !post.getBody().toLowerCase(Locale.FRENCH).contains(query)) {
                continue;
            }
            shown.add(post);
        }

        if (shown.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText(R.string.feed_empty);
            empty.setTextColor(getResources().getColor(R.color.muted));
            empty.setPadding(0, 24, 0, 24);
            announcementList.addView(empty);
            return;
        }

        for (FeedPost post : shown) {
            View row = LayoutInflater.from(requireContext()).inflate(
                    R.layout.item_announcement, announcementList, false);
            ((TextView) row.findViewById(R.id.annWho)).setText(post.getAuthorLabel());
            ((TextView) row.findViewById(R.id.annTime)).setText(
                    RelativeTime.format(post.getPublishedAt()));
            ((TextView) row.findViewById(R.id.annTitle)).setText(post.getTitle());
            ((TextView) row.findViewById(R.id.annBody)).setText(post.getBody());
            row.findViewById(R.id.annLink).setOnClickListener(v -> Toast.makeText(
                    requireContext(), R.string.feed_soon, Toast.LENGTH_SHORT).show());
            announcementList.addView(row);
        }
    }
}
