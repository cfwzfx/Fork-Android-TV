package com.fongmi.android.tv.ui.fragment;

import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.FragmentSettingOutputBinding;
import com.fongmi.android.tv.setting.OutputSetting;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class SettingOutputFragment extends BaseFragment {

    private FragmentSettingOutputBinding mBinding;
    private String[] renderModes;

    public static SettingOutputFragment newInstance() {
        return new SettingOutputFragment();
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = FragmentSettingOutputBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        renderModes = ResUtil.getStringArray(R.array.select_render);
        refresh();
    }

    @Override
    protected void initEvent() {
        mBinding.render.setOnClickListener(this::setRender);
        mBinding.dolbyVisionOutput.setOnClickListener(this::showDolbyVisionOutput);
        mBinding.tunnel.setOnClickListener(this::setTunnel);
        mBinding.aac.setOnClickListener(this::setAAC);
    }

    private void refresh() {
        updateRenderAndTunnel();
        updateDolbyVisionOutput();
        mBinding.aacText.setText(Setting.getSwitch(OutputSetting.isPreferAAC()));
    }

    private void setRender(View view) {
        OutputSetting.putRender((OutputSetting.getRender() + 1) % renderModes.length);
        updateRenderAndTunnel();
    }

    private void setTunnel(View view) {
        OutputSetting.putTunnel(!OutputSetting.isTunnel());
        updateRenderAndTunnel();
    }

    private void updateRenderAndTunnel() {
        mBinding.renderText.setText(renderModes[OutputSetting.getRender()]);
        mBinding.tunnelText.setText(Setting.getSwitch(OutputSetting.isTunnel()));
    }

    private void showDolbyVisionOutput(View view) {
        String[] items = ResUtil.getStringArray(R.array.select_dolby_vision_output);
        new MaterialAlertDialogBuilder(requireActivity()).setTitle(R.string.player_dolby_vision_output).setNegativeButton(R.string.dialog_negative, null).setSingleChoiceItems(items, OutputSetting.getDolbyVisionOutputPolicy(), this::onDolbyVisionOutput).show();
    }

    private void onDolbyVisionOutput(DialogInterface dialog, int which) {
        OutputSetting.putDolbyVisionOutputPolicy(which);
        updateDolbyVisionOutput();
        dialog.dismiss();
    }

    private void updateDolbyVisionOutput() {
        mBinding.dolbyVisionOutputText.setText(ResUtil.getStringArray(R.array.select_dolby_vision_output)[OutputSetting.getDolbyVisionOutputPolicy()]);
    }

    private void setAAC(View view) {
        OutputSetting.putPreferAAC(!OutputSetting.isPreferAAC());
        mBinding.aacText.setText(Setting.getSwitch(OutputSetting.isPreferAAC()));
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        if (!hidden) initView();
    }
}
