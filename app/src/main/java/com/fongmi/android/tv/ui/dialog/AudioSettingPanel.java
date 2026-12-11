package com.fongmi.android.tv.ui.dialog;

import static com.fongmi.android.tv.ui.dialog.SettingPanelViews.applyEnabled;

import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.DialogAudioSettingBinding;
import com.fongmi.android.tv.databinding.ViewSettingSliderBinding;
import com.fongmi.android.tv.player.PlayerManager;
import com.fongmi.android.tv.player.effect.audio.AudioEffectBands;
import com.fongmi.android.tv.player.effect.audio.AudioEffectPreset;
import com.fongmi.android.tv.player.effect.audio.AudioPresetLevels;
import com.fongmi.android.tv.setting.AudioSetting;
import com.fongmi.android.tv.utils.SliderUtil;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class AudioSettingPanel implements Player.Listener {

    private static final int LEVEL_STEP = 20;
    private static final int MIN_AUDIO_OFFSET_MS = -10000;
    private static final int MAX_AUDIO_OFFSET_MS = 10000;
    private static final int AUDIO_OFFSET_STEP_MS = 100;
    private static final int[][] PRESETS = {
            {AudioEffectPreset.OFF, R.id.presetOriginal},
            {AudioEffectPreset.NATURAL, R.id.presetNatural},
            {AudioEffectPreset.VOCAL, R.id.presetVocal},
            {AudioEffectPreset.CINEMA, R.id.presetCinema},
            {AudioEffectPreset.BASS, R.id.presetBass},
            {AudioEffectPreset.TREBLE, R.id.presetTreble},
            {AudioEffectPreset.POP, R.id.presetPop},
            {AudioEffectPreset.ROCK, R.id.presetRock},
            {AudioEffectPreset.DANCE, R.id.presetDance},
            {AudioEffectPreset.ELECTRONIC, R.id.presetElectronic},
            {AudioEffectPreset.HIPHOP, R.id.presetHipHop},
            {AudioEffectPreset.JAZZ, R.id.presetJazz},
            {AudioEffectPreset.CLASSICAL, R.id.presetClassical},
            {AudioEffectPreset.CUSTOM, R.id.presetCustom},
    };

    private final DialogAudioSettingBinding binding;
    private final PlayerManager player;
    @Nullable private final Player eventSource;
    @Nullable private Runnable stopObservingAudioOutput;
    private final List<ViewSettingSliderBinding> bandViews;
    private AudioEffectBands bands;
    private int unsupportedReason;
    private boolean previewOriginal;
    private int currentTab;

    AudioSettingPanel(DialogAudioSettingBinding binding, PlayerManager player) {
        this.binding = binding;
        this.player = player;
        this.eventSource = player.getPlayer();
        this.bandViews = new ArrayList<>();
        this.bands = AudioEffectBands.EMPTY;
    }

    void bind() {
        bands = getAudioBands();
        updatePresetCheck();
        bindSliders();
        SettingPanelViews.bindCompare(binding.compare, this::previewOriginal);
        bindReset();
        SettingPanelViews.bindPlaybackTabs(binding.tabGroup, getTabs(), this::showTab);
        updateControls();
        if (eventSource != null) eventSource.addListener(this);
        stopObservingAudioOutput = player.observeAudioOutput(this::updateAudioOutput);
    }

    void release() {
        if (eventSource != null) eventSource.removeListener(this);
        if (stopObservingAudioOutput != null) stopObservingAudioOutput.run();
        binding.tabGroup.clearOnButtonCheckedListeners();
        previewOriginal(false);
    }

    @Override
    public void onEvents(Player source, Player.Events events) {
        if (!events.containsAny(Player.EVENT_TRACKS_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)) return;
        updateAudioOutput();
    }

    private void updateAudioOutput() {
        if (eventSource != player.getPlayer()) return;
        if (!canSetAudioSetting() && !isAudioOutputReady()) return;
        AudioEffectBands updatedBands = getAudioBands();
        if (bands != updatedBands) {
            bands = updatedBands;
            bindBands();
        }
        updateControls();
    }

    private void onPresetChecked(ChipGroup group, List<Integer> checkedIds) {
        if (checkedIds.isEmpty()) updatePresetCheck();
        else applyPreset(group, checkedIds.get(0));
    }

    private void applyPreset(ChipGroup group, int chipId) {
        SettingPanelViews.clearOtherPresets(getPresetGroups(), group, this::onPresetChecked);
        previewOriginal(false);
        setAudioSetting(presetForChip(chipId));
        bindBands();
        updateControls();
    }

    private void updatePresetCheck() {
        SettingPanelViews.checkPreset(getPresetGroups(), chipForPreset(getAppliedPreset()), this::onPresetChecked);
    }

    private ChipGroup[] getPresetGroups() {
        return new ChipGroup[]{binding.presetBasicGroup, binding.presetToneGroup, binding.presetGenreGroup, binding.presetCustomGroup};
    }

    private void bindSliders() {
        setupOffsetSlider();
        bindBands();
    }

    private void bindBands() {
        bandViews.clear();
        binding.bands.removeAllViews();
        if (bands.isEmpty()) return;
        short[] levels = AudioSetting.isEnabled() ? AudioSetting.getLevels(bands) : AudioPresetLevels.of(AudioEffectPreset.OFF, bands);
        LayoutInflater inflater = LayoutInflater.from(binding.bands.getContext());
        for (int i = 0; i < bands.getCount(); i++) addBandSlider(inflater, i, levels);
    }

    private void bindReset() {
        binding.reset.setOnClickListener(this::onReset);
        binding.reset.setOnLongClickListener(this::onResetLong);
    }

    private boolean onResetLong(View view) {
        resetAll();
        return true;
    }

    private void onReset(View view) {
        previewOriginal(false);
        switch (currentTab) {
            case 0 -> resetPreset();
            case 1 -> resetEqualizer();
            case 2 -> resetOffset();
        }
    }

    private void resetPreset() {
        AudioSetting.putPreset(AudioEffectPreset.OFF);
        updatePresetCheck();
        bindBands();
        apply();
    }

    private void resetEqualizer() {
        if (bands.isEmpty()) return;
        AudioSetting.putCustomLevels(bands, AudioPresetLevels.of(AudioEffectPreset.OFF, bands));
        if (AudioSetting.isEnabled()) AudioSetting.putPreset(AudioEffectPreset.CUSTOM);
        updatePresetCheck();
        bindBands();
        apply();
    }

    private void resetOffset() {
        setAudioOffsetMs(0);
        setupOffsetSlider();
    }

    private void resetAll() {
        previewOriginal(false);
        AudioSetting.reset();
        setAudioOffsetMs(0);
        syncControls();
        apply();
    }

    private void setupOffsetSlider() {
        Slider slider = binding.offset.slider;
        binding.offset.title.setText(R.string.audio_offset);
        slider.setContentDescription(binding.offset.title.getText());
        slider.clearOnChangeListeners();
        slider.setValueFrom(MIN_AUDIO_OFFSET_MS);
        slider.setValueTo(MAX_AUDIO_OFFSET_MS);
        slider.setStepSize(AUDIO_OFFSET_STEP_MS);
        slider.setLabelFormatter(this::formatOffset);
        SliderUtil.setValue(slider, getAudioOffsetMs());
        binding.offset.value.setText(formatOffset(slider.getValue()));
        slider.addOnChangeListener((source, value, fromUser) -> {
            if (!fromUser) return;
            previewOriginal(false);
            float snapped = SliderUtil.snap(source, value);
            binding.offset.value.setText(formatOffset(snapped));
            setAudioOffsetMs(Math.round(snapped));
        });
    }

    private void addBandSlider(LayoutInflater inflater, int index, short[] levels) {
        ViewSettingSliderBinding item = ViewSettingSliderBinding.inflate(inflater, binding.bands, false);
        setupBandSlider(item, index, levels[index]);
        bandViews.add(item);
        binding.bands.addView(item.getRoot());
    }

    private void setupBandSlider(ViewSettingSliderBinding item, int index, short initial) {
        Slider slider = item.slider;
        int stepSize = getStepSize();
        item.title.setText(formatFrequency(bands.getCenterFrequency(index)));
        slider.setContentDescription(item.title.getText());
        slider.clearOnChangeListeners();
        slider.setValueFrom(bands.getMinLevel());
        slider.setValueTo(bands.getMaxLevel());
        slider.setStepSize(stepSize);
        slider.setLabelFormatter(this::formatLevel);
        SliderUtil.setValue(slider, bands.snapToStep(initial, stepSize));
        item.value.setText(formatLevel(slider.getValue()));
        slider.addOnChangeListener((source, value, fromUser) -> {
            if (!fromUser) return;
            previewOriginal(false);
            float snapped = SliderUtil.snap(source, value);
            item.value.setText(formatLevel(snapped));
            short[] levels = getCurrentLevels();
            levels[index] = bands.snapToStep(Math.round(snapped), stepSize);
            AudioSetting.putCustomLevels(bands, levels);
            switchToCustom();
            apply();
        });
    }

    private void switchToCustom() {
        if (AudioSetting.isEnabled() && AudioSetting.getPreset() == AudioEffectPreset.CUSTOM) return;
        AudioSetting.putPreset(AudioEffectPreset.CUSTOM);
        updatePresetCheck();
    }

    private short[] getCurrentLevels() {
        short[] levels = new short[bandViews.size()];
        int stepSize = getStepSize();
        for (int i = 0; i < bandViews.size(); i++) levels[i] = bands.snapToStep(Math.round(bandViews.get(i).slider.getValue()), stepSize);
        return levels;
    }

    private void updateControls() {
        boolean supported = canSetAudioSetting();
        if (!supported && eventSource != null && !isAudioOutputReady()) return;
        supported = cancelUnsupportedPreview(supported);
        boolean hasBands = !bands.isEmpty();
        boolean active = AudioSetting.isEnabled();
        unsupportedReason = !supported && isAudioOutputReady() ? getUnsupportedText() : 0;
        updateUnsupported();
        updateAvailability(supported, hasBands, active);
    }

    private boolean cancelUnsupportedPreview(boolean supported) {
        if (supported || !previewOriginal) return supported;
        previewOriginal = false;
        binding.compare.setSelected(false);
        if (isPlayerAvailable()) player.previewAudioSetting(false);
        return canSetAudioSetting();
    }

    private void updateAvailability(boolean supported, boolean hasBands, boolean active) {
        boolean enabled = supported && AudioSetting.isEnabled();
        applyEnabled(binding.compare, supported && active);
        applyEnabled(binding.presetSection, supported && hasBands);
        applyEnabled(binding.bands, enabled && hasBands);
    }

    private void updateUnsupported() {
        boolean visible = unsupportedReason != 0;
        binding.unsupported.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) binding.unsupported.setText(unsupportedReason);
    }

    private void apply() {
        if (isPlayerAvailable()) player.refreshAudioSetting();
        updateControls();
    }

    private void syncControls() {
        bands = getAudioBands();
        updatePresetCheck();
        bindSliders();
    }

    private void setAudioSetting(int preset) {
        if (!isPlayerAvailable()) AudioSetting.putPreset(preset);
        else player.setAudioSetting(preset);
    }

    private boolean canSetAudioSetting() {
        return isPlayerAvailable() && player.canSetAudioSetting();
    }

    private AudioEffectBands getAudioBands() {
        return isPlayerAvailable() ? player.getAudioSettingBands() : AudioEffectBands.EMPTY;
    }

    private int getAudioOffsetMs() {
        long value = isPlayerAvailable() ? player.getAudioOffsetMs() : 0;
        return Math.clamp(value, MIN_AUDIO_OFFSET_MS, MAX_AUDIO_OFFSET_MS);
    }

    private void setAudioOffsetMs(int offsetMs) {
        if (isPlayerAvailable()) player.setAudioOffsetMs(offsetMs);
    }

    private int getUnsupportedText() {
        int reason = isPlayerAvailable() ? player.getAudioSettingError() : 0;
        return reason == 0 ? R.string.error_audio_effect_unsupported : reason;
    }

    private boolean isPlayerAvailable() {
        return !player.isReleased();
    }

    private boolean isAudioOutputReady() {
        if (eventSource == null || !isPlayerAvailable() || !SettingPanelViews.isPlaybackPrepared(eventSource)) return false;
        if (player.getVideoSettingEventSource() instanceof ExoPlayer exo) {
            if (exo.getAudioProcessingSupport() != ExoPlayer.AUDIO_PROCESSING_UNAVAILABLE) return true;
        } else if (player.getAudioSettingError() != 0) return true;
        Tracks tracks = eventSource.getCurrentTracks();
        return !tracks.isEmpty() && !tracks.isTypeSelected(C.TRACK_TYPE_AUDIO);
    }

    private void showTab(int index) {
        currentTab = index;
        View[] roots = {binding.presetSection, binding.equalizerSection, binding.offsetSection};
        MaterialButton[] tabs = getTabs();
        for (int i = 0; i < roots.length; i++) roots[i].setVisibility(index == i ? View.VISIBLE : View.GONE);
        updateUnsupported();
        int focusId = tabs[index].getId();
        binding.reset.setNextFocusDownId(focusId);
        binding.compare.setNextFocusDownId(focusId);
    }

    private MaterialButton[] getTabs() {
        return new MaterialButton[]{binding.tabPreset, binding.tabEqualizer, binding.tabOffset};
    }

    private void previewOriginal(boolean original) {
        if (previewOriginal == original) return;
        previewOriginal = original;
        binding.compare.setSelected(original);
        if (!isPlayerAvailable()) return;
        player.previewAudioSetting(original);
        updateControls();
    }

    private int chipForPreset(int preset) {
        for (int[] item : PRESETS) if (item[0] == preset) return item[1];
        return View.NO_ID;
    }

    private int presetForChip(int chipId) {
        for (int[] item : PRESETS) if (item[1] == chipId) return item[0];
        return AudioEffectPreset.CUSTOM;
    }

    private int getAppliedPreset() {
        return AudioSetting.isEnabled() ? AudioSetting.getPreset() : AudioEffectPreset.OFF;
    }

    private int getStepSize() {
        int range = bands.getMaxLevel() - bands.getMinLevel();
        return range > 0 && range % LEVEL_STEP == 0 ? LEVEL_STEP : 0;
    }

    private String formatFrequency(int milliHz) {
        int hz = milliHz / 1000;
        return hz >= 1000 ? String.format(Locale.getDefault(), "%.1f kHz", hz / 1000.0f) : String.format(Locale.getDefault(), "%d Hz", hz);
    }

    private String formatLevel(float milliBel) {
        return String.format(Locale.getDefault(), "%+.1f dB", milliBel / 100.0f);
    }

    private String formatOffset(float value) {
        return String.format(Locale.getDefault(), "%+.1fs", value / 1000.0f);
    }

}
