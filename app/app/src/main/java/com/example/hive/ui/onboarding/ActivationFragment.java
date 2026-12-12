package com.example.hive.ui.onboarding;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.R;
import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.payload.AuthPayloads;

public final class ActivationFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_activation, container, false);
        ((ProgressHeaderView) view.findViewById(R.id.progress)).setProgress(90, true);
        view.findViewById(R.id.btnBack).setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onBack();
            }
        });
        EditText password = view.findViewById(R.id.passwordInput);
        EditText confirm = view.findViewById(R.id.passwordConfirm);
        TextView errorText = view.findViewById(R.id.activationError);

        view.findViewById(R.id.btnActivate).setOnClickListener(v -> {
            String value = password.getText().toString();
            if (!value.equals(confirm.getText().toString())) {
                Toast.makeText(requireContext(), "Les mots de passe diffèrent.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (value.length() < 8) {
                Toast.makeText(requireContext(), R.string.onb_rule_len, Toast.LENGTH_SHORT).show();
                return;
            }
            OnboardingActivity activity = (OnboardingActivity) requireActivity();
            activity.getHiveClient().activate(activity.getMatricule(), value,
                    new ResultCallback<AuthPayloads.AuthResponse>() {
                        @Override public void onSuccess(AuthPayloads.AuthResponse result) {
                            if (getActivity() instanceof OnboardingListener) {
                                ((OnboardingListener) getActivity()).onLoginSuccess(result);
                            }
                        }
                        @Override public void onError(ErrorPayload error) {
                            errorText.setText(getString(R.string.onb_error, error.getMessage()));
                        }
                    });
        });

        view.findViewById(R.id.btnChangeServer).setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onChangeServer();
            }
        });
        return view;
    }
}
