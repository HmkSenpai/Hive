package com.example.hive.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

/** Écran 6 : fil d'actualités avec carrousel épinglé animé (5 cartes maximum). */
public final class FeedFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_SCHOOL = 1;
    private static final int FILTER_ROOM = 2;
    private static final int FILTER_SITE = 3;

    private FeedRepository repository;
    private List<FeedPost> posts;
    private List<FeedPost> pinned;
    private int pinnedIndex;
    private boolean animating;
    private boolean swiped;

    private View pinnedCard;
    private TextView pinnedTag;
    private TextView pinnedTime;
    private TextView pinnedTitle;
    private TextView pinnedBody;
    private LinearLayout pinnedDots;
    private LinearLayout announcementList;
    private ScrollView announcementsScroll;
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

        pinnedCard = view.findViewById(R.id.pinnedCard);
        pinnedTag = pinnedCard.findViewById(R.id.pinnedTag);
        pinnedTime = pinnedCard.findViewById(R.id.pinnedTime);
        pinnedTitle = pinnedCard.findViewById(R.id.pinnedTitle);
        pinnedBody = pinnedCard.findViewById(R.id.pinnedBody);
        pinnedDots = view.findViewById(R.id.pinnedDots);
        announcementList = view.findViewById(R.id.announcementList);
        announcementsScroll = view.findViewById(R.id.announcementsScroll);
        search = view.findViewById(R.id.feedSearch);
        chipAll = view.findViewById(R.id.chipAll);
        chipSchool = view.findViewById(R.id.chipSchool);
        chipRoom = view.findViewById(R.id.chipRoom);
        chipSite = view.findViewById(R.id.chipSite);

        renderPinnedCard();
        renderDots();
        renderAnnouncements();
        updateChips();

        pinnedCard.setOnClickListener(v -> {
            if (swiped) {
                swiped = false;
                return;
            }
            animatePinned(1);
        });
        pinnedCard.setOnTouchListener(new View.OnTouchListener() {
            private float startX;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = event.getX();
                } else if (event.getAction() == MotionEvent.ACTION_UP) {
                    float dx = event.getX() - startX;
                    if (Math.abs(dx) > 40) {
                        swiped = true;
                        animatePinned(dx < 0 ? 1 : -1);
                    }
                }
                return false;
            }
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
                announcementsScroll.smoothScrollTo(0, 0));
        View.OnClickListener soon = v -> Toast.makeText(requireContext(), R.string.feed_soon,
                Toast.LENGTH_SHORT).show();
        view.findViewById(R.id.seeAllPinned).setOnClickListener(soon);
        pinnedCard.findViewById(R.id.pinnedLink).setOnClickListener(soon);
        return view;
    }

    /** Fait glisser la carte hors de l'écran puis amène la suivante depuis l'autre côté. */
    private void animatePinned(int step) {
        if (animating || pinned.size() < 2) {
            return;
        }
        animating = true;
        float width = pinnedCard.getWidth();
        float exit = -step * width;
        pinnedCard.animate().translationX(exit).setDuration(180).withEndAction(() -> {
            pinnedIndex = (pinnedIndex + step + pinned.size()) % pinned.size();
            renderPinnedCard();
            renderDots();
            pinnedCard.setTranslationX(-exit);
            pinnedCard.animate().translationX(0).setDuration(220)
                    .withEndAction(() -> animating = false);
        });
    }

    private void renderPinnedCard() {
        if (pinned.isEmpty()) {
            return;
        }
        FeedPost post = pinned.get(pinnedIndex);
        pinnedTag.setText(post.getScope() == FeedPost.Scope.ALL
                ? R.string.feed_filter_school : R.string.feed_filter_room);
        pinnedTime.setText(RelativeTime.format(post.getPublishedAt()));
        pinnedTitle.setText(post.getTitle());
        pinnedBody.setText(post.getBody());
    }

    private void renderDots() {
        pinnedDots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(7 * density);
        int gap = Math.round(4 * density);
        for (int i = 0; i < 5; i++) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(0, 0, i == 4 ? 0 : gap, 0);
            dot.setLayoutParams(params);
            dot.setBackgroundResource(i == pinnedIndex
                    ? R.drawable.bg_dot_active : R.drawable.bg_dot);
            pinnedDots.addView(dot);
        }
    }

    private void selectFilter(int value) {
        filter = value;
        updateChips();
        renderAnnouncements();
        announcementsScroll.scrollTo(0, 0);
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
