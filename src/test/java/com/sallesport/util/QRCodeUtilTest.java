package com.sallesport.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Verifie le contrat du QR de presence : contenu stable et lecture tolerant. */
class QRCodeUtilTest {

    @Test
    void contenuPresenceGardeLePrefixeHistorique() {
        assertEquals("GYMFIT:MB0001", QRCodeUtil.contenuPresence("MB0001"));
    }

    @Test
    void extractionAccepteUnQrScan() {
        assertEquals("MB0001", QRCodeUtil.extraireNumero("GYMFIT:MB0001"));
        // La casse du prefixe est ignoree, celle du numero est preserve.
        assertEquals("mb0001", QRCodeUtil.extraireNumero("gymfit:mb0001"));
    }

    @Test
    void extractionAccepteUneSaisieManuelle() {
        assertEquals("MB0001", QRCodeUtil.extraireNumero("  MB0001  "));
        assertEquals("mb0001", QRCodeUtil.extraireNumero("  mb0001  "));
    }

    @Test
    void extractionRejetteLesValeursVides() {
        assertNull(QRCodeUtil.extraireNumero(null));
        assertNull(QRCodeUtil.extraireNumero("   "));
        assertNull(QRCodeUtil.extraireNumero("GYMFIT:"));
    }
}
