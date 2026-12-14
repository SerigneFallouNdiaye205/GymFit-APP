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
import com.sallesport.security.AuthorizationService;
import com.sallesport.shared.enums.Permission;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Regles metier de la creation, du renouvellement et de la modification des
 * abonnements.
 *
 * <p>Un abonnement n'existe jamais sans son paiement : les deux ecritures
 * passent par la meme transaction. Un echec du paiement annule l'abonnement
 * et inversement.</p>
 */
public class AbonnementService {

    /** Tout ce qu'il faut pour ouvrir un contrat et encaisser le tarif. */
    public record Demande(int membreId, String type, double prix,
                          LocalDate dateDebut, LocalDate dateFin, String modePaiement) { }

    private final AbonnementDAO abonnementDAO;
    private final PaiementDAO paiementDAO;
    private final FactureService factureService = new FactureService();

    public AbonnementService() {
        this(new AbonnementDAO(), new PaiementDAO());
    }

    public AbonnementService(AbonnementDAO abonnementDAO, PaiementDAO paiementDAO) {
        this.abonnementDAO = abonnementDAO;
        this.paiementDAO = paiementDAO;
    }

    /**
     * Ouvre un nouvel abonnement. Refuse si l'adherent a deja un contrat
     * actif a la date de debut demandee.
     */
    public Abonnement creer(Demande demande) {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_CREATE);
        return enregistrer(demande, 0, false, null, null, null);
    }

    public Abonnement creerEnAttente(Demande demande, String reference, String token, String url) {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_CREATE);
        return enregistrer(demande, 0, true, reference, token, url);
    }

    /**
     * Renouvelle un contrat existant. Le nouveau contrat peut demarrer le
     * jour de l'echeance de l'ancien : celui-ci est exclu du controle de
     * chevauchement.
     */
    public Abonnement renouveler(int abonnementSourceId, Demande demande) {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_CREATE);
        return enregistrer(demande, abonnementSourceId, false, null, null, null);
    }

    public Abonnement renouvelerEnAttente(int abonnementSourceId, Demande demande,
                                          String reference, String token, String url) {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_CREATE);
        return enregistrer(demande, abonnementSourceId, true, reference, token, url);
    }

    private Abonnement enregistrer(Demande demande, int abonnementSourceId, boolean enAttente,
                                   String reference, String token, String url) {
        ModePaiement mode = ModePaiement.fromCode(demande == null ? null : demande.modePaiement());
        if (enAttente == mode.isCash()) {
            throw new ValidationException(enAttente
                    ? "Un paiement en attente doit utiliser un mode de paiement en ligne."
                    : "Un paiement en ligne doit passer par le checkout PayDunya.");
        }
        if (enAttente && (reference == null || reference.isBlank()
                || token == null || token.isBlank() || url == null || url.isBlank())) {
            throw new ValidationException("Le lien PayDunya doit être créé avant l'abonnement.");
        }

        Abonnement abonnement = valider(demande,
                enAttente ? Abonnement.EN_ATTENTE_PAIEMENT : "ACTIF");
        String modePaiement = mode.getCode();

        return TransactionManager.executer(cnx -> {
            abonnementDAO.verrouillerMembre(cnx, abonnement.getMembreId());
            if (abonnementDAO.aUnContratEnCours(cnx, abonnement.getMembreId(),
                    abonnement.getDateDebut(), abonnement.getDateFin(), abonnementSourceId)) {
                throw new ConflictException(
                        "Cet adhérent a déjà un abonnement actif ou en attente sur une période qui chevauche celle-ci.");
            }

            if (!abonnementDAO.ajouter(cnx, abonnement)) {
                throw new DatabaseException("L'abonnement n'a pas pu être enregistré.");
            }

            Paiement paiement = new Paiement();
            paiement.setMembreId(abonnement.getMembreId());
            paiement.setAbonnementId(abonnement.getId());
            paiement.setMontant(abonnement.getPrix());
            paiement.setDatePaiement(LocalDateTime.now());
            paiement.setModePaiement(modePaiement);
            paiement.setStatut(enAttente ? "EN_ATTENTE" : "PAYE");
            paiement.setReference(reference == null || reference.isBlank()
                    ? "PAY-" + abonnement.getId() + "-" + System.currentTimeMillis() : reference);
            paiement.setTokenPaydunya(token);
            paiement.setUrlPaydunya(url);

            if (!paiementDAO.ajouter(cnx, paiement)) {
                throw new DatabaseException(
                        "Le paiement de l'abonnement n'a pas pu être enregistré.");
            }

            if (!enAttente) {
                factureService.creerPourPaiement(cnx, paiement, 0d);
            }
            abonnementDAO.rafraichirStatutMembre(cnx, abonnement.getMembreId());
            return abonnement;
        });
    }

    /** Modifie un contrat existant sans creer de nouveau paiement. */
    public boolean modifier(Abonnement abonnement) {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_UPDATE);
        Abonnement valide = valider(new Demande(abonnement.getMembreId(), abonnement.getType(),
                abonnement.getPrix(), abonnement.getDateDebut(), abonnement.getDateFin(), null),
                abonnement.getStatut());
        valide.setId(abonnement.getId());
        valide.setStatut(abonnement.getStatut() == null || abonnement.getStatut().isBlank()
                ? "ACTIF" : abonnement.getStatut());

        return TransactionManager.executer(cnx -> {
            Abonnement existant = abonnementDAO.rechercherParId(cnx, valide.getId());
            if (existant == null) {
                throw new ValidationException("L'abonnement à modifier est introuvable.");
            }
            if (Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(existant.getStatut())) {
                throw new ValidationException(
                        "Un abonnement en attente de paiement ne peut pas être modifié.");
            }
            if (paiementDAO.aUnPaiementPayePourAbonnement(cnx, valide.getId())
                    && (!existant.getType().equalsIgnoreCase(valide.getType())
                            || Math.round(existant.getPrix()) != Math.round(valide.getPrix())
                            || !java.util.Objects.equals(existant.getDateDebut(), valide.getDateDebut())
                            || !java.util.Objects.equals(existant.getDateFin(), valide.getDateFin()))) {
                throw new ValidationException(
                        "Un contrat déjà facturé ne peut pas être modifié sans réémettre sa facture.");
            }
            if (Abonnement.EN_ATTENTE_ACTIVATION.equalsIgnoreCase(existant.getStatut())
                    && "ACTIF".equalsIgnoreCase(valide.getStatut())
                    && !paiementDAO.aUnPaiementPayePourAbonnement(cnx, valide.getId())) {
                throw new ValidationException(
                        "Un abonnement ne peut être activé qu'après le règlement du paiement.");
            }
            abonnementDAO.verrouillerMembre(cnx, valide.getMembreId());
            if ("ACTIF".equalsIgnoreCase(valide.getStatut())
                    && abonnementDAO.aUnContratEnCours(cnx, valide.getMembreId(),
                            valide.getDateDebut(), valide.getDateFin(), valide.getId())) {
                throw new ConflictException(
                        "L'adhérent possède déjà un abonnement actif qui chevauche cette période.");
            }
            boolean modifie = abonnementDAO.modifier(cnx, valide);
            if (modifie) {
                abonnementDAO.rafraichirStatutMembre(cnx, valide.getMembreId());
            }
            return modifie;
        });
    }

    /**
     * Suspend un contrat, ou le reactive en tenant compte de sa date de fin.
     *
     * @return vrai si le statut a bien ete ecrit
     */
    public boolean basculerSuspension(Abonnement abonnement) {
        AuthorizationService.exiger(Permission.SUBSCRIPTION_UPDATE);
        if (Abonnement.EN_ATTENTE_PAIEMENT.equalsIgnoreCase(abonnement.getStatut())
                || Abonnement.EN_ATTENTE_ACTIVATION.equalsIgnoreCase(abonnement.getStatut())) {
            throw new ValidationException(
                    "Un abonnement en attente de paiement ou d'activation ne peut pas être suspendu.");
        }
        LocalDate aujourdHui = LocalDate.now();
        Abonnement copie = new Abonnement(abonnement.getId(), abonnement.getMembreId(),
                abonnement.getType(), abonnement.getPrix(), abonnement.getDateDebut(),
                abonnement.getDateFin(),
                abonnement.estSuspendu()
                        ? abonnement.statutApresReactivation(aujourdHui)
                        : "SUSPENDU");

        return TransactionManager.executer(cnx -> {
            abonnementDAO.verrouillerMembre(cnx, copie.getMembreId());
            if ("ACTIF".equalsIgnoreCase(copie.getStatut())
                    && abonnementDAO.aUnContratEnCours(cnx, copie.getMembreId(),
                            copie.getDateDebut(), copie.getDateFin(), copie.getId())) {
                throw new ConflictException(
                        "La réactivation créerait un chevauchement avec un autre abonnement actif ou en attente.");
            }
            boolean modifie = abonnementDAO.modifier(cnx, copie);
            if (modifie) {
                abonnementDAO.rafraichirStatutMembre(cnx, copie.getMembreId());
            }
            return modifie;
        });
    }

    private Abonnement valider(Demande demande, String statut) {
        if (demande == null) {
            throw new ValidationException("Les informations de l'abonnement sont incomplètes.");
        }
        if (demande.membreId() <= 0) {
            throw new ValidationException("Choisissez l'adhérent à abonner.");
        }
        String type = demande.type() == null ? "" : demande.type().trim().toUpperCase(Locale.ROOT);
        if (type.isBlank()) {
            throw new ValidationException("Choisissez la formule de l'abonnement.");
        }
        if (demande.prix() <= 0) {
            throw new ValidationException("Le montant de l'abonnement doit être supérieur à zéro.");
        }

        LocalDate debut = demande.dateDebut() == null ? LocalDate.now() : demande.dateDebut();
        LocalDate fin = demande.dateFin() == null
                ? Abonnement.dateFinPourDuree(debut, 30)
                : demande.dateFin();
        if (fin.isBefore(debut)) {
            throw new ValidationException("La date de fin doit être postérieure au début de la période.");
        }

        return new Abonnement(0, demande.membreId(), type, demande.prix(), debut, fin, statut);
    }
}
