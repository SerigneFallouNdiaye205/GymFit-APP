package com.sallesport.service;

/**
 * Résultat d'un pointage QR ou manuel, prêt à être affiché au comptoir.
 *
 * @param statut        issue du pointage
 * @param message       motif lisible (succès ou refus)
 * @param membreId      identifiant de l'adhérent, si connu
 * @param numeroMembre  matricule technique (ex. {@code MB0001})
 * @param nomComplet    nom affiché
 * @param photo         chemin ou URL de la photo, éventuellement {@code null}
 * @param joursRestants jours restants de l'abonnement au moment du scan
 * @param formule       formule d'abonnement active, éventuellement {@code null}
 * @param source        {@code QR_CODE} ou {@code MANUEL}
 */
public record ResultatScan(
        Statut statut,
        String message,
        Integer membreId,
        String numeroMembre,
        String nomComplet,
        String photo,
        int joursRestants,
        String formule,
        String source
) {

    /** Seuil sous lequel un abonnement encore valide est signalé en orange. */
    public static final int SEUIL_EXPIRATION_PROCHE = 7;

    public enum Statut {
        ACCEPTE,
        DEJA_POINTE,
        REFUSE
    }

    public boolean accepte() {
        return statut == Statut.ACCEPTE;
    }

    /** Abonnement accepté mais proche de l'expiration (moins de 7 jours). */
    public boolean expireBientot() {
        return statut == Statut.ACCEPTE
                && joursRestants >= 0
                && joursRestants < SEUIL_EXPIRATION_PROCHE;
    }

    public static ResultatScan accepte(DepotPresence.AdherentQr adherent) {
        return accepte(adherent, "QR_CODE");
    }

    public static ResultatScan accepte(DepotPresence.AdherentQr adherent, String source) {
        String message = adherent.joursRestants() > 0
                ? "Présence enregistrée. Abonnement valable encore "
                    + adherent.joursRestants() + " jour(s)."
                : "Présence enregistrée. Abonnement valable jusqu'à aujourd'hui.";
        return new ResultatScan(Statut.ACCEPTE, message, adherent.id(),
                adherent.numeroMembre(), adherent.nomComplet(), adherent.photo(),
                adherent.joursRestants(), adherent.formule(), source);
    }

    public static ResultatScan dejaPointe(DepotPresence.AdherentQr adherent) {
        return dejaPointe(adherent, 5);
    }

    public static ResultatScan dejaPointe(DepotPresence.AdherentQr adherent, int minutes) {
        int ecoulees = Math.max(1, minutes);
        return new ResultatScan(Statut.DEJA_POINTE,
                "Déjà pointé il y a " + ecoulees + " min",
                adherent.id(), adherent.numeroMembre(), adherent.nomComplet(),
                adherent.photo(), adherent.joursRestants(), adherent.formule(), null);
    }

    public static ResultatScan refuse(String message) {
        return new ResultatScan(Statut.REFUSE, message, null, null, null, null, 0, null, null);
    }

    /**
     * Refus avec identité connue (abonnement expiré, doublon…). Le comptoir
     * peut ainsi afficher la photo et le matricule de la personne refusée.
     */
    public static ResultatScan refuse(String message, DepotPresence.AdherentQr adherent) {
        return new ResultatScan(Statut.REFUSE, message, adherent.id(),
                adherent.numeroMembre(), adherent.nomComplet(), adherent.photo(),
                adherent.joursRestants(), adherent.formule(), null);
    }
}
