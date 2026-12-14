package com.sallesport.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sallesport.model.Paiement;
import com.sallesport.payment.ModePaiement;

class PaiementServiceTest {

    @Test
    void manualValidationOnlyAllowsPendingCashWithoutPayDunyaToken() {
        Paiement especeEnAttente = paiement(ModePaiement.ESPECES.getCode(), "EN_ATTENTE", null);
        Paiement waveEnAttente = paiement(ModePaiement.WAVE.getCode(), "EN_ATTENTE", null);
        Paiement especeAvecToken = paiement(ModePaiement.ESPECES.getCode(), "EN_ATTENTE", "token");
        Paiement dejaPaye = paiement(ModePaiement.ESPECES.getCode(), "PAYE", null);

        assertTrue(PaiementService.peutValiderManuellement(especeEnAttente));
        assertFalse(PaiementService.peutValiderManuellement(waveEnAttente));
        assertFalse(PaiementService.peutValiderManuellement(especeAvecToken));
        assertFalse(PaiementService.peutValiderManuellement(dejaPaye));
    }

    private static Paiement paiement(String mode, String statut, String token) {
        Paiement paiement = new Paiement();
        paiement.setModePaiement(mode);
        paiement.setStatut(statut);
        paiement.setTokenPaydunya(token);
        return paiement;
    }
}
