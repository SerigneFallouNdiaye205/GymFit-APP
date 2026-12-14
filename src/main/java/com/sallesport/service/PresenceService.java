package com.sallesport.service;

import com.sallesport.dao.PresencePhysiqueDAO;
import com.sallesport.security.AuthorizationService;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.Permission;
import com.sallesport.util.MatriculeUtil;
import com.sallesport.util.QrUtil;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * Règles métier du pointage : validation du QR, contrôle de l'abonnement,
 * anti-doublon et journalisation de tous les scans.
 *
 * <p>Chaque tentative est tracée : acceptée, refusée ou déjà pointée. La
 * fenêtre anti-doublon n'est pas figée dans le code : elle vient du dépôt,
 * qui la lit dans les paramètres de la plateforme.</p>
 */
public final class PresenceService {

    /** Valeur de repli si la configuration est absente ou illisible. */
    public static final int FENETRE_DOUBLON_MINUTES = 5;

    private final DepotPresence depot;

    public PresenceService() {
        this(new PresencePhysiqueDAO());
    }

    public PresenceService(DepotPresence depot) {
        this.depot = depot;
    }

    /**
     * Pointe un adhérent à partir du contenu brut d'un QR.
     * Le format attendu est {@code GYM-000001|<jeton>}.
     */
    public ResultatScan pointerParQr(String contenu) {
        return pointerParQr(contenu, "QR_CODE");
    }

    /**
     * Pointe un adhérent depuis un QR, en conservant la source réelle du
     * lecteur ({@code USB}, {@code CAMERA} ou {@code QR_CODE}).
     */
    public ResultatScan pointerParQr(String contenu, String source) {
        CurrentUser utilisateur = exigerUtilisateur();
        String brut = contenu == null ? "" : contenu.trim();
        String origine = sourceValide(source);

        QrUtil.Contenu qr = QrUtil.analyser(brut);
        if (qr == null) {
            return refuser(brut, "QR invalide", null, utilisateur.id(), origine);
        }

        Optional<DepotPresence.AdherentQr> trouve =
                depot.trouverParQr(qr.matriculeTechnique(), qr.jeton());
        if (trouve.isEmpty()) {
            return refuser(brut, "Adhérent introuvable", null,
                    utilisateur.id(), origine);
        }

        return pointer(trouve.get(), brut, origine, "ACCEPTE", utilisateur);
    }

    /**
     * Pointage de secours saisi au clavier. Accepte le matricule affiché
     * ({@code GYM-000001}), le matricule technique ({@code MB0001}) et les
     * variantes avec espaces ou minuscules.
     */
    public ResultatScan pointerManuel(String matricule) {
        CurrentUser utilisateur = exigerUtilisateur();
        String brut = matricule == null ? "" : matricule.trim();
        if (brut.isEmpty()) {
            return refuser(brut, "Matricule obligatoire", null, utilisateur.id(), "MANUEL");
        }
        if (!MatriculeUtil.formatValide(brut)) {
            return refuser(brut, "Format de matricule invalide (GYM-000001 ou MB0001)",
                    null, utilisateur.id(), "MANUEL");
        }

        String technique = MatriculeUtil.versTechnique(brut);
        Optional<DepotPresence.AdherentQr> trouve = depot.trouverParMatricule(technique);
        if (trouve.isEmpty()) {
            return refuser(brut, "Adhérent introuvable", null, utilisateur.id(), "MANUEL");
        }

        return pointer(trouve.get(), brut, "MANUEL", "ACCEPTE_MANUEL", utilisateur);
    }

    /** Compteurs de l'écran Présences, calculés par le dépôt. */
    public DepotPresence.CompteursPresence compteurs() {
        AuthorizationService.exiger(Permission.PRESENCE_READ);
        return depot.compteurs();
    }

    /** Fenêtre anti-doublon effective, en minutes. */
    public int fenetreDoublonMinutes() {
        int minutes = depot.fenetreDoublonMinutes();
        return minutes <= 0 ? FENETRE_DOUBLON_MINUTES : minutes;
    }

    private ResultatScan pointer(DepotPresence.AdherentQr adherent, String contenu,
                                 String source, String statutAccepte,
                                 CurrentUser utilisateur) {
        if (!adherent.actif()) {
            String motif = "INACTIF".equalsIgnoreCase(adherent.statutAffiche())
                    ? "Aucun abonnement" : "Abonnement expiré";
            return refuserAvecIdentite(contenu, motif, adherent,
                    utilisateur.id(), source);
        }

        int fenetre = fenetreDoublonMinutes();
        LocalDateTime maintenant = LocalDateTime.now();
        LocalDateTime derniere = depot.dernierePresence(adherent.id());
        if (derniere != null && !derniere.isBefore(maintenant.minusMinutes(fenetre))) {
            int minutes = (int) Math.max(1,
                    java.time.Duration.between(derniere, maintenant).toMinutes());
            String motif = "Déjà pointé il y a " + minutes + " min";
            // Le doublon est visible dans la liste du jour sans créer une
            // seconde présence acceptée.
            depot.enregistrerScan(adherent.id(), utilisateur.id(), source,
                    "DOUBLON", motif);
            depot.journaliserScan(contenu, "DEJA_POINTE", motif, adherent.id(),
                    utilisateur.id());
            return ResultatScan.dejaPointe(adherent, minutes);
        }

        ResultatScan resultat = ResultatScan.accepte(adherent, source);
        depot.enregistrerScan(adherent.id(), utilisateur.id(), source,
                "ACCEPTE", resultat.message());
        depot.journaliserScan(contenu, statutAccepte, resultat.message(), adherent.id(),
                utilisateur.id());
        return resultat;
    }

    private CurrentUser exigerUtilisateur() {
        AuthorizationService.exiger(Permission.PRESENCE_CREATE);
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (utilisateur == null) {
            throw new IllegalStateException("Aucun utilisateur connecté.");
        }
        return utilisateur;
    }

    private ResultatScan refuser(String contenu, String motif, Integer membreId,
                                 int utilisateurId, String source) {
        depot.journaliserScan(contenu, "REFUSE", motif, membreId, utilisateurId);
        depot.notifierRefus(contenu, motif, membreId, utilisateurId);
        return ResultatScan.refuse(motif);
    }

    private ResultatScan refuserAvecIdentite(String contenu, String motif,
                                             DepotPresence.AdherentQr adherent,
                                             int utilisateurId, String source) {
        depot.enregistrerScan(adherent.id(), utilisateurId, source, "REFUSE", motif);
        depot.journaliserScan(contenu, "REFUSE", motif, adherent.id(), utilisateurId);
        depot.notifierRefus(contenu, motif, adherent.id(), utilisateurId);
        return ResultatScan.refuse(motif, adherent);
    }

    /** Source affichée : seules les valeurs connues sont conservées. */
    private static String sourceValide(String source) {
        if (source == null) {
            return "QR_CODE";
        }
        return switch (source.trim().toUpperCase(Locale.ROOT)) {
            case "USB", "CAMERA", "CAMÉRA" -> source.trim().toUpperCase(Locale.ROOT)
                    .replace("CAMÉRA", "CAMERA");
            case "MANUEL" -> "MANUEL";
            default -> "QR_CODE";
        };
    }
}
