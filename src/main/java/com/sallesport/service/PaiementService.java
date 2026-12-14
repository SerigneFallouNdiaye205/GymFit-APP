package com.sallesport.service;

import com.sallesport.dao.AbonnementDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.database.TransactionManager;
import com.sallesport.exception.ConflictException;
import com.sallesport.exception.DatabaseException;
import com.sallesport.exception.ValidationException;
import com.sallesport.model.Abonnement;
import com.sallesport.model.Paiement;
import com.sallesport.payment.ModePaiement;
import com.sallesport.payment.paydunya.PayDunyaClient;
import com.sallesport.security.AuthorizationService;
import com.sallesport.shared.enums.Permission;

import java.util.Locale;
import java.util.Objects;

public final class PaiementService {

    private final PaiementDAO paiementDAO;
    private final AbonnementDAO abonnementDAO;
    private final FactureService factureService;

    public PaiementService() {
        this(new PaiementDAO(), new AbonnementDAO(), new FactureService());
    }

    public PaiementService(PaiementDAO paiementDAO, AbonnementDAO abonnementDAO,
                          FactureService factureService) {
        this.paiementDAO = Objects.requireNonNull(paiementDAO);
        this.abonnementDAO = Objects.requireNonNull(abonnementDAO);
        this.factureService = Objects.requireNonNull(factureService);
    }

    public Paiement enregistrer(Paiement paiement) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        verifierPaiement(paiement);
        if (estPaye(paiement.getStatut()) && !estEspeces(paiement)) {
            throw new ValidationException(
                    "Un paiement en ligne doit être confirmé par PayDunya avant validation.");
        }
        if (!estEspeces(paiement)
                && (vide(paiement.getTokenPaydunya()) || vide(paiement.getUrlPaydunya()))) {
            throw new ValidationException(
                    "Créez le lien PayDunya avant d'enregistrer un paiement en ligne.");
        }

        return TransactionManager.executer(cnx -> {
            if (!paiementDAO.ajouter(cnx, paiement)) {
                throw new DatabaseException("Le paiement n'a pas pu être enregistré.");
            }
            if (estPaye(paiement.getStatut())) {
                finaliserPaiement(cnx, paiement);
            }
            return paiement;
        });
    }

    public Paiement enregistrerConfirmePayDunya(Paiement paiement, PayDunyaClient.Statut confirmation) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        verifierConfirmation(paiement, confirmation);
        paiement.setStatut("PAYE");
        return enregistrerConfirme(paiement);
    }

    public String appliquerStatutPayDunya(Paiement paiement, PayDunyaClient.Statut statut) {
        Objects.requireNonNull(paiement, "paiement");
        Objects.requireNonNull(statut, "statut PayDunya");
        if (statut.statut() == null || statut.statut().isBlank()) {
            throw new ValidationException("PayDunya n'a pas renvoyé le statut du paiement.");
        }
        String nouveauStatut = switch (statut.statut().toUpperCase(Locale.ROOT)) {
            case "COMPLETED" -> {
                verifierConfirmation(paiement, statut);
                yield "PAYE";
            }
            case "CANCELLED", "CANCELED" -> "ANNULE";
            case "FAILED" -> "ECHEC";
            case "EXPIRED" -> "EXPIRE";
            case "PENDING" -> "EN_ATTENTE";
            default -> throw new ValidationException(
                    "Statut PayDunya inconnu : " + statut.statut());
        };
        if ("EN_ATTENTE".equals(nouveauStatut)) {
            return nouveauStatut;
        }

        return TransactionManager.executer(cnx -> {
            Paiement courant = paiementDAO.rechercherParId(cnx, paiement.getId());
            if (courant == null || !Objects.equals(courant.getTokenPaydunya(), paiement.getTokenPaydunya())) {
                throw new ConflictException(
                        "Le paiement PayDunya a changé depuis sa vérification. Rechargez la liste.");
            }
            if (!estEnAttente(courant.getStatut())) {
                throw new ConflictException(
                        "Ce paiement n'est plus en attente. Rechargez la liste avant de le rapprocher.");
            }
            if ("PAYE".equals(nouveauStatut)) {
                verifierConfirmation(courant, statut);
            }
            if (!paiementDAO.changerStatut(cnx, paiement.getId(), nouveauStatut)) {
                throw new DatabaseException("Le statut du paiement n'a pas pu être mis à jour.");
            }
            paiement.setStatut(nouveauStatut);
            return "PAYE".equals(nouveauStatut) ? finaliserPaiement(cnx, paiement) : null;
        });
    }

    public String validerManuellement(Paiement paiement) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        if (!peutValiderManuellement(paiement)) {
            throw new ValidationException(
                    "Un paiement en ligne doit être confirmé par PayDunya, pas validé manuellement.");
        }
        return TransactionManager.executer(cnx -> {
            Paiement courant = paiementDAO.rechercherParId(cnx, paiement.getId());
            if (courant == null || !estEnAttente(courant.getStatut())
                    || !estEspeces(courant) || !vide(courant.getTokenPaydunya())) {
                throw new ConflictException(
                        "Seul un paiement en espèces en attente peut être validé manuellement.");
            }
            if (!paiementDAO.changerStatut(cnx, paiement.getId(), "PAYE")) {
                throw new DatabaseException("Le statut du paiement n'a pas pu être mis à jour.");
            }
            paiement.setStatut("PAYE");
            return finaliserPaiement(cnx, paiement);
        });
    }

    public String modifierEnAttente(Paiement paiement) {
        AuthorizationService.exiger(Permission.PAYMENT_CREATE);
        verifierPaiement(paiement);
        return TransactionManager.executer(cnx -> {
            Paiement courant = paiementDAO.rechercherParId(cnx, paiement.getId());
            if (courant == null) {
                throw new ValidationException("Le paiement à modifier est introuvable.");
            }
            if (!estEnAttente(courant.getStatut()) || !vide(courant.getTokenPaydunya())
                    || !estEspeces(courant) || !estEspeces(paiement)) {
                throw new ValidationException(
                        "Un paiement encaissé ou en ligne ne peut pas être modifié.");
            }
            if (estPaye(paiement.getStatut())) {
                throw new ValidationException(
                        "Un paiement en espèces en attente doit être validé depuis la liste des paiements.");
            }
            if (!paiementDAO.modifier(cnx, paiement)) {
                throw new DatabaseException("Le paiement n'a pas pu être modifié.");
            }
            return null;
        });
    }

    private Paiement enregistrerConfirme(Paiement paiement) {
        if (vide(paiement.getTokenPaydunya()) || vide(paiement.getUrlPaydunya())) {
            throw new ValidationException("Le token ou le lien PayDunya du paiement est absent.");
        }
        return TransactionManager.executer(cnx -> {
            if (!paiementDAO.ajouter(cnx, paiement)) {
                throw new DatabaseException("Le paiement n'a pas pu être enregistré.");
            }
            finaliserPaiement(cnx, paiement);
            return paiement;
        });
    }

    private String finaliserPaiement(java.sql.Connection cnx, Paiement paiement)
            throws java.sql.SQLException {
        if (paiement.getAbonnementId() > 0) {
            String statut = abonnementDAO.activerSiPossible(
                    cnx, paiement.getAbonnementId(), paiement.getMembreId());
            if (statut == null) {
                throw new DatabaseException("L'abonnement lié au paiement n'a pas pu être activé.");
            }
        }
        factureService.creerPourPaiement(cnx, paiement, 0d);
        Abonnement abonnement = paiement.getAbonnementId() > 0
                ? abonnementDAO.rechercherParId(cnx, paiement.getAbonnementId()) : null;
        return abonnement == null ? null : abonnement.getStatut();
    }

    private static void verifierPaiement(Paiement paiement) {
        if (paiement == null || paiement.getMembreId() <= 0 || paiement.getMontant() <= 0
                || paiement.getModePaiement() == null || paiement.getModePaiement().isBlank()) {
            throw new ValidationException("Les informations du paiement sont incomplètes.");
        }
    }

    private static void verifierConfirmation(Paiement paiement, PayDunyaClient.Statut confirmation) {
        Objects.requireNonNull(paiement, "paiement");
        Objects.requireNonNull(confirmation, "confirmation");
        if (!confirmation.estPaye()) {
            throw new ValidationException("PayDunya n'a pas confirmé le règlement.");
        }
        if (vide(paiement.getTokenPaydunya())) {
            throw new ValidationException("Le token PayDunya du paiement est absent.");
        }
        if (confirmation.montant() != Math.round(paiement.getMontant())) {
            throw new ValidationException(
                    "Le montant confirmé par PayDunya ne correspond pas au paiement.");
        }
        if (vide(paiement.getReference())
                || !paiement.getReference().trim().equals(confirmation.reference())) {
            throw new ValidationException(
                    "La référence confirmée par PayDunya ne correspond pas au paiement.");
        }
    }

    private static boolean estEspeces(Paiement paiement) {
        return paiement != null && ModePaiement.fromCode(paiement.getModePaiement()).isCash();
    }

    private static boolean estPaye(String statut) {
        return "PAYE".equalsIgnoreCase(statut) || "VALIDE".equalsIgnoreCase(statut);
    }

    private static boolean estEnAttente(String statut) {
        return "EN_ATTENTE".equalsIgnoreCase(statut);
    }

    public static boolean peutValiderManuellement(Paiement paiement) {
        return estEnAttente(paiement == null ? null : paiement.getStatut())
                && estEspeces(paiement)
                && vide(paiement.getTokenPaydunya());
    }

    private static boolean vide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
