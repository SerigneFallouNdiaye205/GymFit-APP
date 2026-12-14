package com.sallesport.service;

import com.sallesport.dao.FacturePaiementDAO;
import com.sallesport.dao.FactureSourceDAO;
import com.sallesport.dao.PaiementDAO;
import com.sallesport.database.TransactionManager;
import com.sallesport.exception.AuthorizationException;
import com.sallesport.exception.ConflictException;
import com.sallesport.exception.NotFoundException;
import com.sallesport.exception.ValidationException;
import com.sallesport.model.FactureDetail;
import com.sallesport.model.FacturePaiement;
import com.sallesport.model.LigneFacture;
import com.sallesport.model.Paiement;
import com.sallesport.model.StatutFacture;
import com.sallesport.model.TypeFacture;
import com.sallesport.security.CurrentUser;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.Role;
import com.sallesport.util.NumeroFactureUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Service central des factures.
 *
 * <p>Responsabilités :</p>
 * <ul>
 *   <li>construire {@link FactureDetail} en une requête de jointure ;</li>
 *   <li>générer la facture dans la même transaction que le paiement, avec
 *       contrôle strict du montant ;</li>
 *   <li>annuler une facture (administrateur uniquement) ;</li>
 *   <li>tracer les opérations dans {@code logs_actions}.</li>
 * </ul>
 */
public class FactureService {

    private final FacturePaiementDAO factures;
    private final FactureSourceDAO sources;
    private final PaiementDAO paiements;

    public FactureService() {
        this(new FacturePaiementDAO(), new FactureSourceDAO(), new PaiementDAO());
    }

    public FactureService(FacturePaiementDAO factures, FactureSourceDAO sources,
                          PaiementDAO paiements) {
        this.factures = Objects.requireNonNull(factures, "factures");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.paiements = Objects.requireNonNull(paiements, "paiements");
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    /** Détail complet d'une facture (en-tête + lignes). */
    public FactureDetail detail(int factureId) {
        return TransactionManager.executer(connexion ->
                factures.trouverDetail(connexion, factureId)
                        .orElseThrow(() -> new NotFoundException(
                                "Facture n° " + factureId + " introuvable.")));
    }

    /** Facture attachée à un paiement, si elle existe. */
    public Optional<FactureDetail> trouverParPaiement(int paiementId) {
        return TransactionManager.executer(connexion -> {
            Optional<Integer> factureId = factures.trouverIdParPaiement(connexion, paiementId);
            if (factureId.isEmpty()) {
                return Optional.<FactureDetail>empty();
            }
            return factures.trouverDetail(connexion, factureId.get());
        });
    }

    /** Facture attachée à un paiement ; échoue si elle n'existe pas. */
    public FactureDetail detailPourPaiement(int paiementId) {
        return trouverParPaiement(paiementId)
                .orElseThrow(() -> new NotFoundException(
                        "Aucune facture n'est attachée au paiement n° " + paiementId + "."));
    }

    // ------------------------------------------------------------------
    // Création d'une facture à la validation d'un paiement
    // ------------------------------------------------------------------

    /**
     * Crée la facture d'un paiement déjà enregistré, dans une transaction
     * dédiée. Si une facture existe déjà pour ce paiement, elle est
     * simplement retournée.
     */
    public FactureDetail creerPourPaiement(Paiement paiement) {
        Objects.requireNonNull(paiement, "paiement");
        int factureId = TransactionManager.executer(connexion ->
                creerPourPaiement(connexion, paiement, 0d));
        return detail(factureId);
    }

    /**
     * Variante transactionnelle : la connexion appartient à l'appelant.
     * À utiliser depuis une transaction qui enregistre déjà le paiement,
     * afin de conserver l'atomicité « paiement + facture ».
     *
     * @return l'identifiant de la facture
     */
    public int creerPourPaiement(Connection connexion, Paiement paiement, double remise)
            throws SQLException {
        Objects.requireNonNull(connexion, "connexion");
        Objects.requireNonNull(paiement, "paiement");
        if (!estPaiementFacturable(paiement.getStatut())) {
            throw new ValidationException(
                    "Une facture ne peut être créée que pour un paiement encaissé.");
        }

        Optional<Integer> existante = factures.trouverIdParPaiement(connexion, paiement.getId());
        if (existante.isPresent()) {
            double montantFacture = factures.trouverMontantTotalParPaiement(connexion, paiement.getId())
                    .orElseThrow(() -> new ValidationException(
                            "La facture existante ne contient pas de montant vérifiable."));
            if (Math.round(montantFacture) != Math.round(paiement.getMontant())) {
                throw new ValidationException(
                        "Le montant du paiement a changé depuis l'émission de sa facture.");
            }
            return existante.get();
        }

        FactureSourceDAO.MembreFacture membre = sources
                .chargerMembre(connexion, paiement.getMembreId())
                .orElseThrow(() -> new NotFoundException(
                        "Le membre n° " + paiement.getMembreId() + " est introuvable."));
        if (paiement.getAbonnementId() <= 0) {
            throw new ValidationException(
                    "Le paiement doit être rattaché à un abonnement pour être facturé.");
        }
        FactureSourceDAO.AbonnementFacture abonnement = sources
                .chargerAbonnement(connexion, paiement.getAbonnementId())
                .orElseThrow(() -> new NotFoundException(
                        "L'abonnement n° " + paiement.getAbonnementId() + " est introuvable."));
        if (abonnement.membreId() != membre.id()) {
            throw new ValidationException("L'abonnement n'appartient pas à ce membre.");
        }

        List<LigneFacture> lignes = GenerateurLignesFacture.pourAbonnement(
                abonnement.typeFormule(), abonnement.dateDebut(), abonnement.dateFin(),
                paiement.getMontant());
        FactureCalculs.Totaux totaux = FactureCalculs.calculer(lignes, remise);
        if (totaux.remise() < 0 || totaux.remise() > totaux.sousTotal()) {
            throw new ValidationException(
                    "La remise doit être comprise entre 0 et le sous-total de la facture.");
        }
        FactureCalculs.verifierMontant(paiement.getMontant(), totaux.total());

        int factureId = insererFacture(connexion, paiement, TypeFacture.FACTURE_ABONNEMENT,
                lignes, totaux, null);
        journaliser(connexion, "EMISSION_FACTURE", "factures_paiement", factureId,
                "Facture émise pour le paiement " + reference(paiement) + ".");
        return factureId;
    }

    private static boolean estPaiementFacturable(String statut) {
        if (statut == null) {
            return false;
        }
        String valeur = statut.trim().toUpperCase(Locale.ROOT);
        return "PAYE".equals(valeur) || "VALIDE".equals(valeur);
    }

    private int insererFacture(Connection connexion, Paiement paiement, TypeFacture type,
                               List<LigneFacture> lignes, FactureCalculs.Totaux totaux,
                               Integer factureOrigineId) throws SQLException {
        LocalDate emission = paiement.getDatePaiement() == null
                ? LocalDate.now() : paiement.getDatePaiement().toLocalDate();
        String numero = genererNumeroUnique(connexion, emission.getYear());

        FacturePaiement facture = new FacturePaiement(
                numero, emission, type, StatutFacture.PAYEE,
                totaux.total(), totaux.sousTotal(), totaux.remise(),
                paiement.getId(), factureOrigineId);
        factures.inserer(connexion, facture);
        factures.insererLignes(connexion, facture.getId(), lignes);
        return facture.getId();
    }

    private String genererNumeroUnique(Connection connexion, int annee) throws SQLException {
        for (int tentative = 0; tentative < 20; tentative++) {
            int sequence = factures.prochainNumero(connexion, annee);
            String numero = NumeroFactureUtil.formater(annee, sequence);
            if (!factures.numeroExiste(connexion, numero)) {
                return numero;
            }
        }
        throw new SQLException(
                "Impossible de générer un numéro de facture unique pour " + annee + ".");
    }

    // ------------------------------------------------------------------
    // Annulation
    // ------------------------------------------------------------------

    /** Annulation par un administrateur uniquement, tracée dans logs_actions. */
    public void annuler(int factureId) {
        CurrentUser utilisateur = SessionManager.getUtilisateur();
        if (utilisateur.role() != Role.ADMINISTRATEUR) {
            throw new AuthorizationException(
                    "Seul un administrateur peut annuler une facture.");
        }
        TransactionManager.executer(connexion -> {
            FacturePaiement facture = factures.trouverEntite(connexion, factureId)
                    .orElseThrow(() -> new NotFoundException(
                            "Facture n° " + factureId + " introuvable."));
            if (facture.getStatut() == StatutFacture.ANNULEE) {
                throw new ConflictException(
                        "La facture " + facture.getNumeroFacture() + " est déjà annulée.");
            }
            boolean modifiee = factures.changerStatut(connexion, factureId, StatutFacture.ANNULEE);
            if (!modifiee) {
                throw new ConflictException(
                        "La facture " + facture.getNumeroFacture() + " est déjà annulée.");
            }
            journaliser(connexion, "ANNULATION_FACTURE", "factures_paiement", factureId,
                    "Facture " + facture.getNumeroFacture() + " annulée par "
                            + utilisateur.nomAffiche() + ".");
            return null;
        });
    }

    // ------------------------------------------------------------------
    // PDF
    // ------------------------------------------------------------------

    /** Met à jour le chemin du PDF exporté (colonne chemin_pdf). */
    public void enregistrerCheminPdf(int factureId, String chemin) {
        TransactionManager.executer(connexion -> {
            factures.enregistrerCheminPdf(connexion, factureId, chemin);
            return null;
        });
    }

    // ------------------------------------------------------------------
    // Journal
    // ------------------------------------------------------------------

    private static void journaliser(Connection connexion, String action, String entite,
                                    int entiteId, String detail) throws SQLException {
        String sql = "INSERT INTO logs_actions "
                + "(utilisateur_id, action, entite, entite_id, detail) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connexion.prepareStatement(sql)) {
            Integer utilisateurId = utilisateurCourantId();
            if (utilisateurId == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setInt(1, utilisateurId);
            }
            ps.setString(2, action);
            ps.setString(3, entite);
            ps.setInt(4, entiteId);
            ps.setString(5, detail);
            ps.executeUpdate();
        }
    }

    private static Integer utilisateurCourantId() {
        try {
            return SessionManager.getUtilisateur().id();
        } catch (AuthorizationException e) {
            return null;
        }
    }

    private static String reference(Paiement paiement) {
        String reference = paiement.getReference();
        return reference == null || reference.isBlank()
                ? "#" + paiement.getId() : reference;
    }
}
