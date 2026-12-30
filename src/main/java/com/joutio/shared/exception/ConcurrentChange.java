package com.joutio.shared.exception;

import java.lang.reflect.Method;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.retry.MethodRetryPredicate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Une autre transaction est passée avant : la demande se rejoue. Seul l'appel qui a ouvert la transaction rejoue, une fois
 * celle-ci annulée ; un service appelé à l'intérieur laisse remonter l'erreur, sa transaction étant déjà perdue.
 */
public class ConcurrentChange implements MethodRetryPredicate {

    @Override
    public boolean shouldRetry(Method method, Throwable failure) {
        return !TransactionSynchronizationManager.isActualTransactionActive()
                && (failure instanceof TransientDataAccessException || failure instanceof DataIntegrityViolationException);
    }
}
