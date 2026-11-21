package com.fongmi.android.tv.ui.dialog;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.bean.Episode;
import com.fongmi.android.tv.databinding.DialogEpisodeListBinding;
import com.fongmi.android.tv.ui.adapter.EpisodeAdapter;
import com.fongmi.android.tv.ui.base.ViewType;
import com.fongmi.android.tv.utils.ResUtil;

import java.util.List;

public class EpisodeListDialog extends BaseSideSheetDialog implements EpisodeAdapter.OnClickListener {

    private DialogEpisodeListBinding binding;
    private EpisodeAdapter adapter;
    private List<Episode> episodes = List.of();
    private java.util.function.Consumer<Episode> cache;

    private com.fongmi.android.tv.bean.History cacheHistory;
    private final android.os.Handler cacheHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable refreshCache = this::refreshCacheStates;
    private int refreshGeneration;

    private android.os.Bundle arguments() {
        if (getArguments() == null) setArguments(new android.os.Bundle());
        return requireArguments();
    }

    public EpisodeListDialog cacheHistory(com.fongmi.android.tv.bean.History history) {
        cacheHistory = history == null ? null : history.copy();
        arguments().putString("cache_history", cacheHistory == null ? null : cacheHistory.toString());
        return this;
    }

    private void refreshCacheStates() {
        if (binding == null || cache == null || cacheHistory == null) return;
        DialogEpisodeListBinding current = binding;
        int generation = refreshGeneration;
        android.content.Context context = requireContext().getApplicationContext();
        com.github.catvod.utils.Task.execute(() -> {
            java.util.Map<String, Integer> states = null;
            try { states = com.fongmi.android.tv.offline.OfflineIntegration.episodeStates(context, cacheHistory); }
            catch (java.io.IOException ignored) {}
            java.util.Map<String, Integer> result = states;
            cacheHandler.post(() -> {
                if (binding != current || generation != refreshGeneration) return;
                if (result != null) adapter.cacheStates(result);
                cacheHandler.postDelayed(refreshCache, 1000);
            });
        });
    }

    @Override public void onDestroyView() {
        cacheHandler.removeCallbacks(refreshCache);
        binding = null;
        super.onDestroyView();
    }

    public EpisodeListDialog cache(java.util.function.Consumer<Episode> callback) {
        cache = callback;
        arguments().putBoolean("cache_enabled", callback != null);
        return this;
    }

    public static EpisodeListDialog create() {
        return new EpisodeListDialog();
    }

    public EpisodeListDialog episodes(List<Episode> episodes) {
        this.episodes = new java.util.ArrayList<>(episodes);
        arguments().putParcelableArrayList("episodes", new java.util.ArrayList<>(this.episodes));
        return this;
    }

    @Override public void onCreate(@Nullable android.os.Bundle state) {
        super.onCreate(state);
        if (getArguments() == null) return;
        var saved = androidx.core.os.BundleCompat.getParcelableArrayList(requireArguments(), "episodes", Episode.class);
        if (saved != null) episodes = saved;
        String history = requireArguments().getString("cache_history");
        if (cacheHistory == null && history != null) cacheHistory = com.fongmi.android.tv.bean.History.objectFrom(history);
        if (cache == null && cacheHistory != null && requireArguments().getBoolean("cache_enabled")) cache = this::cacheRestoredEpisode;
    }

    private void cacheRestoredEpisode(Episode episode) {
        var snapshot = cacheHistory.copy();
        if (!episode.getUrl().equals(snapshot.getEpisodeUrl())) {
            snapshot.setPosition(0);
            snapshot.setDuration(androidx.media3.common.C.TIME_UNSET);
        }
        snapshot.setVodRemarks(episode.getName());
        snapshot.setEpisodeUrl(episode.getUrl());
        com.fongmi.android.tv.offline.OfflineIntegration.cacheEpisode(requireContext(), snapshot);
    }

    @Override public void onStart() {
        super.onStart();
        refreshCacheStates();
    }

    @Override public void onStop() {
        refreshGeneration++;
        cacheHandler.removeCallbacks(refreshCache);
        super.onStop();
    }

    public void show(FragmentActivity activity) {
        for (Fragment f : activity.getSupportFragmentManager().getFragments()) if (f instanceof EpisodeListDialog) return;
        show(activity.getSupportFragmentManager(), null);
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return binding = DialogEpisodeListBinding.inflate(inflater, container, false);
    }

    @Override
    protected int getWidth() {
        int minWidth = ResUtil.dp2px(200);
        int maxWidth = ResUtil.getScreenWidth() / 3;
        for (Episode item : episodes) minWidth = Math.max(minWidth, ResUtil.getTextWidth(item.getName(), 14) + (cache == null ? 0 : ResUtil.dp2px(44)));
        return Math.min(minWidth, maxWidth);
    }

    @Override
    protected void initView() {
        setRecyclerView();
        adapter.addAll(episodes);
        binding.recycler.scrollToPosition(adapter.getPosition());
    }

    private void setRecyclerView() {
        binding.recycler.setHasFixedSize(true);
        binding.recycler.setItemAnimator(null);
        binding.recycler.setAdapter(adapter = new EpisodeAdapter(this, ViewType.GRID).cache(cache));
    }

    @Override
    public void onItemClick(Episode item) {
        ((EpisodeAdapter.OnClickListener) requireActivity()).onItemClick(item);
        dismiss();
    }
}
