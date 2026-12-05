package com.example.hive.ui.onboarding;

import com.example.hive.data.contract.AuthResult;

/** Événements du parcours, reçus par OnboardingActivity. */
public interface OnboardingListener {
    void onIntroContinue();
    void onServerConnected(String address);
    void onMatriculeFound(String matricule);
    void onLoginSuccess(AuthResult result);
    void onProfileDone(String pseudo);
    void onChangeServer();
}
