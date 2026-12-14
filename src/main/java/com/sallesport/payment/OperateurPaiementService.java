package com.sallesport.payment;

import java.util.Arrays;
import java.util.List;

public final class OperateurPaiementService {

    private OperateurPaiementService() {
    }

    public static OperateurPaiement getForCode(String code) {
        ModePaiement mode = ModePaiement.fromCode(code);
        return OperateurPaiement.forMode(mode);
    }

    public static List<String> disponibilites() {
        return Arrays.stream(ModePaiement.values())
                .filter(mode -> !mode.isCash())
                .map(ModePaiement::getCode)
                .toList();
    }
}
