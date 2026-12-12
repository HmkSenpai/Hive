package com.example.hive.data.contract;

import com.example.hive.protocol.envelope.ErrorPayload;

/** Resultat asynchrone d'une operation du contrat. */
public interface ResultCallback<T> {
    void onSuccess(T value);
    void onError(ErrorPayload error);
}
