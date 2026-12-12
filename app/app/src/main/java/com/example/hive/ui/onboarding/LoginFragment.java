package com.example.hive.ui.onboarding;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.hive.R;
import com.example.hive.data.contract.ResultCallback;
import com.example.hive.protocol.envelope.ErrorPayload;
import com.example.hive.protocol.payload.AuthPayloads;

/** Connexion d'un compte déjà activé (AUTH_LOGIN du contrat). */
public final class LoginFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_login, container, false);
        ((ProgressHeaderView) view.findViewById(R.id.progress)).setProgress(60, true);
        view.findViewById(R.id.btnBack).setOnClickListener(v -> {
            if (getActivity() instanceof OnboardingListener) {
                ((OnboardingListener) getActivity()).onBack();
            }
        });

        OnboardingActivity activity = (OnboardingActivity) requireActivity();
        String matricule = activity.getMatricule();
        ((TextView) view.findViewById(R.id.loginMatricule)).setText(matricule);

        EditText password = view.findViewById(R.id.loginPassword);
        TextView errorText = view.findViewById(R.id.loginError);

        view.findViewById(R.id.btnLogin).setOnClickListener(v -> {
            String value = password.getText().toString();
            if (value.isEmpty()) {
                errorText.setText(R.string.onb_login_hint);
                return;
            }
            activity.getHiveClient().login(matricule, value,
                    new ResultCallback<AuthPayloads.AuthResponse>() {
                        @Override public void onSuccess(AuthPayloads.AuthResponse result) {
                            if (getActivity() instanceof OnboardingListener) {
                                ((OnboardingListener) getActivity()).onLoginSuccess(result);
                            }
                        }
                        @Override public void onError(ErrorPayload error) {
                            if ("ACTIVATION_REQUIRED".equals(error.getCode())
                                    && getActivity() instanceof OnboardingListener) {
                                ((OnboardingListener) getActivity()).onActivationRequired(matricule);
                            } else {
                                errorText.setText(getString(R.string.onb_error, error.getMessage()));
                            }
                        }
                    });
        });
        return view;
    }
}
