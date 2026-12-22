package sonus.project.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FileCleanupTest {

    @Mock
    private FileStorage storage;

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void deletesOldFilesOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();

        FileCleanup.deleteAfterCommit(storage, List.of("old-key"));

        verify(storage, never()).delete("old-key");
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCommit());
        verify(storage).delete("old-key");
    }

    @Test
    void deletesNewFilesOnRollback() {
        TransactionSynchronizationManager.initSynchronization();

        FileCleanup.deleteIfNotCommitted(storage, List.of("new-key"));

        TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        verify(storage).delete("new-key");
    }

    @Test
    void keepsNewFilesAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();

        FileCleanup.deleteIfNotCommitted(storage, List.of("new-key"));

        TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
        verify(storage, never()).delete("new-key");
    }

    @Test
    void deletesOldFilesImmediatelyWithoutTransaction() {
        FileCleanup.deleteAfterCommit(storage, List.of("old-key"));

        verify(storage).delete("old-key");
    }
}
