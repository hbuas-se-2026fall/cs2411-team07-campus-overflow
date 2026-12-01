package com.campusoverflow.reputation.application;

import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.LedgerRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigInteger;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

    @Mock
    private ReputationAccountRepository accountRepository;
    @Mock
    private LedgerRepository ledgerRepository;

    @InjectMocks
    private ReconciliationService reconciliationService;

    @Test
    void reconcile_shouldReturnEmptyWhenMatch() {
        Long uid = 1L;
        ReputationAccount acc = ReputationAccount.create(uid, BigInteger.valueOf(100));
        LedgerEntry entry = LedgerEntry.create(uid, BigInteger.valueOf(100), "test");

        when(accountRepository.findAll()).thenReturn(List.of(acc));
        when(ledgerRepository.findAll()).thenReturn(List.of(entry));

        List<ReconciliationService.Mismatch> result = reconciliationService.reconcile();
        assertTrue(result.isEmpty());
    }

    @Test
    void reconcile_shouldReturnMismatchWhenNotEqual() {
        Long uid = 2L;
        ReputationAccount acc = ReputationAccount.create(uid, BigInteger.valueOf(200));
        LedgerEntry entry = LedgerEntry.create(uid, BigInteger.valueOf(100), "test");

        when(accountRepository.findAll()).thenReturn(List.of(acc));
        when(ledgerRepository.findAll()).thenReturn(List.of(entry));

        List<ReconciliationService.Mismatch> result = reconciliationService.reconcile();
        assertEquals(1, result.size());
        ReconciliationService.Mismatch item = result.get(0);
        assertEquals(uid, item.userId());
        assertEquals(BigInteger.valueOf(200), item.accountReputation());
        assertEquals(BigInteger.valueOf(100), item.ledgerSum());
    }
}
