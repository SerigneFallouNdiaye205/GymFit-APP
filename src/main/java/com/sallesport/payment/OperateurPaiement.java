package com.sallesport.payment;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public record OperateurPaiement(
        ModePaiement modePaiement,
        String libelle,
        String logo,
        String couleur,
        boolean supportQr,
        boolean supportRedirection
) {

    public static OperateurPaiement forMode(ModePaiement mode) {
        return new OperateurPaiement(mode, mode.getLibelle(), mode.getLogo(), mode.getCouleur(),
                mode.isSupportQr(), mode.isSupportRedirection());
    }


    public String buildPaymentUrl(String baseUrl, long montant, String reference, String membre) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "";
        }
        String ref = reference == null || reference.isBlank() ? "PAY-UNKNOWN" : reference.trim();
        String membreNet = membre == null ? "inconnu" : membre.trim();
        return baseUrl
                + "?provider=" + URLEncoder.encode(modePaiement.getCode(), StandardCharsets.UTF_8)
                + "&amount=" + Math.round(montant)
                + "&reference=" + URLEncoder.encode(ref, StandardCharsets.UTF_8)
                + "&member=" + URLEncoder.encode(membreNet, StandardCharsets.UTF_8);
    }
}
