package com.example.hive.ui.onboarding;

import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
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

        ImageView loader = view.findViewById(R.id.hexLoader);
        ObjectAnimator animator = ObjectAnimator.ofFloat(loader, "alpha", 1f, 0.45f, 1f);
        animator.setDuration(1200);
        animator.setRepeatCount(ObjectAnimator.INFINITE);
        animator.start();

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
