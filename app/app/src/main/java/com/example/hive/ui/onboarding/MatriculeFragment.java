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

/** Recherche réelle du matricule dans la base du serveur, puis choix du bon écran. */
public final class MatriculeFragment extends Fragment {

    private EditText input;
    private TextView cardYear;
    private TextView cardStatus;
    private TextView cardName;
    private TextView cardDetails;
    private AuthPayloads.LookupResponse found;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_matricule, container, false);
        ((ProgressHeaderView) view.findViewById(R.id.progress)).setProgress(60, true);

        input = view.findViewById(R.id.matriculeInput);
        cardYear = view.findViewById(R.id.cardYear);
        cardStatus = view.findViewById(R.id.cardStatus);
        cardName = view.findViewById(R.id.cardName);
        cardDetails = view.findViewById(R.id.cardDetails);

        view.findViewById(R.id.btnBack).setOnClickListener(v -> back());

        view.findViewById(R.id.btnSearch).setOnClickListener(v -> doLookup());
        view.findViewById(R.id.btnContinueMatricule).setOnClickListener(v -> {
            if (found == null) {
                Toast.makeText(requireContext(), R.string.onb_search_first, Toast.LENGTH_SHORT).show();
                return;
            }
            String matricule = input.getText().toString().trim();
            if (found.activated) {
                if (getActivity() instanceof OnboardingListener) {
                    ((OnboardingListener) getActivity()).onMatriculeFound(matricule);
                }
            } else {
                if (getActivity() instanceof OnboardingListener) {
                    ((OnboardingListener) getActivity()).onActivationRequired(matricule);
                }
            }
        });
        return view;
    }

    private void doLookup() {
        String matricule = input.getText().toString().trim();
        if (matricule.isEmpty()) {
            Toast.makeText(requireContext(), R.string.onb_matricule_hint, Toast.LENGTH_SHORT).show();
            return;
        }
        cardYear.setText("—");
        cardStatus.setText("");
        cardName.setText("—");
        cardDetails.setText("—");
        found = null;

        OnboardingActivity activity = (OnboardingActivity) requireActivity();
        activity.getHiveClient().lookup(matricule, new ResultCallback<AuthPayloads.LookupResponse>() {
            @Override public void onSuccess(AuthPayloads.LookupResponse result) {
                if (!result.found) {
                    cardStatus.setText(getString(R.string.onb_not_found));
                    return;
                }
                found = result;
                cardYear.setText(getString(R.string.onb_card_year));
                cardStatus.setText(result.activated ? "" : getString(R.string.onb_card_status));
                cardName.setText(getString(R.string.onb_card_name,
                        result.nom == null ? "" : result.nom,
                        result.prenom == null ? "" : result.prenom));
                cardDetails.setText(getString(R.string.onb_card_details,
                        result.matricule,
                        result.filiere == null ? "?" : result.filiere,
                        result.niveau == null ? "?" : result.niveau));
            }
            @Override public void onError(ErrorPayload error) {
                cardStatus.setText(getString(R.string.onb_error, error.getMessage()));
            }
        });
    }

    private void back() {
        if (getActivity() instanceof OnboardingListener) {
            ((OnboardingListener) getActivity()).onBack();
        }
    }
}
