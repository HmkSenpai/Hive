package com.example.hive.data.contract;

import com.example.hive.protocol.envelope.ErrorPayload;

/** Résultat asynchrone d'une opération du contrat. */
public interface ResultCallback<T> {
    void onSuccess(T value);
    void onError(ErrorPayload error);
}
