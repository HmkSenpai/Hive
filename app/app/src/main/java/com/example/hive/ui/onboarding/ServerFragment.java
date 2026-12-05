package com.example.hive.ui.onboarding;

import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.R;
import com.example.hive.data.contract.ErrorInfo;
import com.example.hive.data.contract.ResultCallback;

public final class ServerFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_server, container, false);
        LinearLayout loader = view.findViewById(R.id.hexLoader);
        for (int i = 0; i < 6; i++) {
            View hex = new View(requireContext());
            hex.setBackgroundResource(R.drawable.bg_hex_small);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMargins(i == 0 ? 0 : 8, 0, 0, 0);
            hex.setLayoutParams(params);
            loader.addView(hex);
            ObjectAnimator animator = ObjectAnimator.ofFloat(hex, "alpha", 1f, 0.25f, 1f);
            animator.setDuration(1200);
            animator.setStartDelay(i * 180L);
            animator.setRepeatCount(ObjectAnimator.INFINITE);
            animator.start();
        }

        OnboardingActivity activity = (OnboardingActivity) requireActivity();
        activity.getHiveClient().discoverServer(new ResultCallback<String>() {
            @Override public void onSuccess(String address) { connected(address); }
            @Override public void onError(ErrorInfo error) { showError(error.getMessage()); }
        });

        EditText ip = view.findViewById(R.id.serverIp);
        view.findViewById(R.id.btnConnectServer).setOnClickListener(v ->
                activity.getHiveClient().discoverServer(new ResultCallback<String>() {
                    @Override public void onSuccess(String address) { connected(ip.getText().toString()); }
                    @Override public void onError(ErrorInfo error) { showError(error.getMessage()); }
                }));
        return view;
    }

    private void connected(String address) {
        if (getActivity() instanceof OnboardingListener) {
            ((OnboardingListener) getActivity()).onServerConnected(address);
        }
    }

    private void showError(String message) {
        TextView error = getView() == null ? null : getView().findViewById(R.id.serverError);
        if (error != null) {
            error.setText(getString(R.string.onb_error, message));
        } else {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }
}
