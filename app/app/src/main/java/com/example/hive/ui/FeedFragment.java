package com.example.hive.ui;

import android.content.SharedPreferences;
import android.content.Intent;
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
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.MainActivity;
import com.example.hive.R;
import com.example.hive.ui.article.ArticleActivity;
import com.example.hive.data.FeedLimit;
import com.example.hive.data.FeedRepository;
import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.model.FeedPost;
import com.example.hive.protocol.model.FeedSource;
import com.example.hive.protocol.model.TargetScope;
import com.example.hive.util.RelativeTime;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** ecran 6 : fil d'actualites alimente par FEED_LIST. */
public final class FeedFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_SCHOOL = 1;
    private static final int FILTER_ROOM = 2;
    private static final int FILTER_SITE = 3;

    private FeedRepository repository;
    private List<FeedPost> posts = new ArrayList<>();
    private List<FeedPost> pinned = new ArrayList<>();

    private final List<View> cards = new ArrayList<>();
    private final List<Integer> cardPosts = new ArrayList<>();
    private boolean animating;
    private boolean swiped;

    private FrameLayout cardArea;
    private LinearLayout pinnedDots;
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

        repository = ((MainActivity) requireActivity()).getFeedRepository();
        SharedPreferences prefs = requireActivity().getSharedPreferences("hive_session", 0);
        String userName = prefs.getString("user_name", getString(R.string.feed_user));
        String userRole = prefs.getString("user_role", getString(R.string.feed_class));
        ((TextView) view.findViewById(R.id.feedUserName)).setText(userName);
        ((TextView) view.findViewById(R.id.feedUserRole)).setText(userRole);
        String address = prefs.getString("address", null);
        if (address != null) {
            ((TextView) view.findViewById(R.id.feedServerIp)).setText(address);
        }

        cardArea = view.findViewById(R.id.cardArea);
        pinnedDots = view.findViewById(R.id.pinnedDots);
        announcementList = view.findViewById(R.id.announcementList);
        search = view.findViewById(R.id.feedSearch);
        chipAll = view.findViewById(R.id.chipAll);
        chipSchool = view.findViewById(R.id.chipSchool);
        chipRoom = view.findViewById(R.id.chipRoom);
        chipSite = view.findViewById(R.id.chipSite);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { renderAnnouncements(); }
        });
        chipAll.setOnClickListener(v -> selectFilter(FILTER_ALL));
        chipSchool.setOnClickListener(v -> selectFilter(FILTER_SCHOOL));
        chipRoom.setOnClickListener(v -> selectFilter(FILTER_ROOM));
        chipSite.setOnClickListener(v -> selectFilter(FILTER_SITE));
        View.OnClickListener soon = v -> Toast.makeText(requireContext(), R.string.feed_soon,
                Toast.LENGTH_SHORT).show();
        view.findViewById(R.id.seeAllPinned).setOnClickListener(soon);
        view.findViewById(R.id.seeAllAnnouncements).setOnClickListener(v ->
                view.findViewById(R.id.feedScroll).scrollTo(0, 0));

        repository.loadFeed(new ResultCallback<List<FeedPost>>() {
            @Override public void onSuccess(List<FeedPost> value) {
                posts = value;
                pinned = FeedLimit.capPinned(posts);
                buildStack(inflater);
                renderDots();
                renderAnnouncements();
            }
            @Override public void onError(ErrorPayload error) {
                Toast.makeText(requireContext(),
                        getString(R.string.onb_error, error.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
        updateChips();
        return view;
    }

    private void openArticle(FeedPost post) {
        Intent intent = new Intent(requireContext(), ArticleActivity.class);
        intent.putExtra("postId", post.getId());
        intent.putExtra("title", post.getTitle());
        intent.putExtra("body", post.getBody());
        if (post.getAttachments() != null && !post.getAttachments().isEmpty()) {
            intent.putExtra("fileId", post.getAttachments().get(0).getFileId());
        }
        startActivity(intent);
    }

    private static TargetScope scopeOf(FeedPost post) {
        return post.getTarget() == null ? TargetScope.ALL : post.getTarget().getScope();
    }

    private void buildStack(LayoutInflater inflater) {
        cardArea.removeAllViews();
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
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (v != cards.get(cards.size() - 1)) {
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = event.getX();
                } else if (event.getAction() == MotionEvent.ACTION_UP
                        && Math.abs(event.getX() - startX) > 40) {
                    swiped = true;
                    advance(event.getX() < startX ? 1 : -1);
                }
                return false;
            }
        });
    }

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
        ((TextView) card.findViewById(R.id.pinnedTag)).setText(scopeOf(post) == TargetScope.ALL
                ? R.string.feed_filter_school : R.string.feed_filter_room);
        ((TextView) card.findViewById(R.id.pinnedTime)).setText(
                RelativeTime.format(post.getPublishedAt()));
        ((TextView) card.findViewById(R.id.pinnedTitle)).setText(post.getTitle());
        ((TextView) card.findViewById(R.id.pinnedBody)).setText(post.getBody());
        card.findViewById(R.id.pinnedLink).setOnClickListener(v -> openArticle(post));
    }

    private void renderDots() {
        pinnedDots.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(7 * density);
        int gap = Math.round(4 * density);
        int active = cardPosts.isEmpty() ? 0 : cardPosts.get(cardPosts.size() - 1);
        for (int i = 0; i < FeedLimit.PINNED_LIMIT; i++) {
            View dot = new View(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(0, 0, i == FeedLimit.PINNED_LIMIT - 1 ? 0 : gap, 0);
            dot.setLayoutParams(params);
            dot.setBackgroundResource(i == active ? R.drawable.bg_dot_active : R.drawable.bg_dot);
            pinnedDots.addView(dot);
        }
    }

    private void selectFilter(int value) {
        filter = value;
        updateChips();
        renderAnnouncements();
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
            TargetScope scope = scopeOf(post);
            FeedSource source = post.getSource();
            if (filter == FILTER_SCHOOL && (source != FeedSource.INTERNAL || scope != TargetScope.ALL)) {
                continue;
            }
            if (filter == FILTER_ROOM && scope != TargetScope.SALLE) {
                continue;
            }
            if (filter == FILTER_SITE && source != FeedSource.SCHOOL_SITE) {
                continue;
            }
            String title = post.getTitle() == null ? "" : post.getTitle();
            String body = post.getBody() == null ? "" : post.getBody();
            if (!query.isEmpty() && !title.toLowerCase(Locale.FRENCH).contains(query)
                    && !body.toLowerCase(Locale.FRENCH).contains(query)) {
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
            row.findViewById(R.id.annLink).setOnClickListener(v -> openArticle(post));
            announcementList.addView(row);
        }
    }
}
