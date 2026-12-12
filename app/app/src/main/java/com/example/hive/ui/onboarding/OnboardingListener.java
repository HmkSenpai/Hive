package com.example.hive.ui.onboarding;

import com.example.hive.protocol.payload.AuthPayloads;

/** evenements du parcours, reçus par OnboardingActivity. */
public interface OnboardingListener {
    void onIntroContinue();
    void onServerConnected(String address);
    void onMatriculeFound(String matricule);
    void onActivationRequired(String matricule);
    void onLoginSuccess(AuthPayloads.AuthResponse result);
    void onProfileDone(String pseudo);
    void onChangeServer();
    void onBack();
}
