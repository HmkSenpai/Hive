package com.example.hive.data.contract;

/** Résultat asynchrone d'une opération du contrat. */
public interface ResultCallback<T> {
    void onSuccess(T value);
    void onError(ErrorInfo error);
}
