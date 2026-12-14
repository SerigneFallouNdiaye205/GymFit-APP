package com.sallesport.service;

import com.sallesport.security.CurrentUser;
import com.sallesport.security.SessionManager;
import com.sallesport.shared.enums.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Règles du pointage QR : format, abonnement, anti-doublon et jeton. */
class PresenceServiceTest {

    private static final String JETON = "0123456789abcdef0123456789abcdef";
    private static final String CONTENU = "GYM-000001|" + JETON;

    private FauxDepot depot;
    private PresenceService service;

    @BeforeEach
    void ouvrirSession() {
        SessionManager.ouvrirSession(new CurrentUser(
                42, "accueil", Role.RECEPTIONNISTE, "Awa Accueil"));
        depot = new FauxDepot();
        service = new PresenceService(depot);
    }

    @AfterEach
    void fermerSession() {
        SessionManager.fermerSession();
    }

    @Test
    void unContenuHorsFormatEstRefuseSansToucherALaBase() {
        ResultatScan resultat = service.pointerParQr("GYMFIT:MB0001");
        assertEquals(ResultatScan.Statut.REFUSE, resultat.statut());
        assertEquals("QR invalide", resultat.message());
        assertFalse(depot.ecriture);
        assertEquals(List.of("REFUSE"), depot.journaux);
    }

    @Test
    void unJetonInvalideEstRefuseMemeAvecUnBonMatricule() {
        depot.adherent = adherent("ACTIF", 12);
        depot.jetonAttendu = "ffffffffffffffffffffffffffffffff";

        ResultatScan resultat = service.pointerParQr(CONTENU);
        assertEquals(ResultatScan.Statut.REFUSE, resultat.statut());
        assertEquals("Adhérent introuvable", resultat.message());
        assertFalse(depot.ecriture);
    }

    @Test
    void unAbonnementExpireEstRefuseSansEnregistrerDePresence() {
        depot.adherent = adherent("EXPIRE", 0);
        depot.jetonAttendu = JETON;

        ResultatScan resultat = service.pointerParQr(CONTENU);
        assertEquals(ResultatScan.Statut.REFUSE, resultat.statut());
        assertEquals("Abonnement expiré", resultat.message());
        // Le refus garde l'identité : le comptoir peut montrer qui est refusé.
        assertEquals("Awa Diallo", resultat.nomComplet());
        assertEquals("MB0001", resultat.numeroMembre());
        // Le refus connu est aussi visible dans la liste du jour.
        assertTrue(depot.ecriture);
        assertEquals("REFUSE", depot.dernierResultat);
        assertEquals(List.of("REFUSE"), depot.journaux);
    }

    @Test
    void unSecondScanMoinsDeCinqMinutesApresEstUnDoublon() {
        depot.adherent = adherent("ACTIF", 12);
        depot.jetonAttendu = JETON;
        depot.derniere = LocalDateTime.now().minusMinutes(2);

        ResultatScan resultat = service.pointerParQr(CONTENU);
        assertEquals(ResultatScan.Statut.DEJA_POINTE, resultat.statut());
        assertEquals("Déjà pointé il y a 2 min", resultat.message());
        assertTrue(depot.ecriture);
        assertEquals(List.of("DEJA_POINTE"), depot.journaux);
        // Le doublon n'est pas une erreur silencieuse : il est aussi journalisé
        // et il n'est pas notifié comme un refus.
        assertEquals(0, depot.notifications);
        // Le doublon reste visible dans la liste du jour.
        assertEquals("DOUBLON", depot.dernierResultat);
    }

    @Test
    void laFenetreAntiDoublonVientDeLaConfiguration() {
        depot.adherent = adherent("ACTIF", 12);
        depot.jetonAttendu = JETON;
        depot.fenetre = 10;
        depot.derniere = LocalDateTime.now().minusMinutes(8);

        ResultatScan resultat = service.pointerParQr(CONTENU);
        assertEquals(ResultatScan.Statut.DEJA_POINTE, resultat.statut());
        assertEquals("Déjà pointé il y a 8 min", resultat.message());
        assertEquals(10, service.fenetreDoublonMinutes());
    }

    @Test
    void uneFenetreInvalideRetombeSurCinqMinutes() {
        depot.fenetre = 0;
        assertEquals(5, service.fenetreDoublonMinutes());
    }

    @Test
    void unRefusNotifieLesAdministrateurs() {
        depot.adherent = adherent("EXPIRE", 0);
        depot.jetonAttendu = JETON;

        service.pointerParQr(CONTENU);

        assertEquals(1, depot.notifications);
    }

    @Test
    void unFormatManuelInvalideEstRefuseSansRequete() {
        ResultatScan resultat = service.pointerManuel("ABC-123");
        assertEquals(ResultatScan.Statut.REFUSE, resultat.statut());
        assertEquals("Format de matricule invalide (GYM-000001 ou MB0001)",
                resultat.message());
        assertFalse(depot.ecriture);
        assertEquals(researchCount(depot), 0);
        assertEquals(List.of("REFUSE"), depot.journaux);
    }

    @Test
    void lesCompteursSontCeuxDuDepot() {
        depot.compteurs = new DepotPresence.CompteursPresence(12, 15, 3, 40);

        DepotPresence.CompteursPresence compteurs = service.compteurs();

        assertEquals(12, compteurs.presents());
        assertEquals(15, compteurs.passages());
        assertEquals(3, compteurs.refuses());
        assertEquals(40, compteurs.abonnementsActifs());
    }

    @Test
    void unAbonnementProcheDeLExpirationResteAccepteMaisSignale() {
        depot.adherent = adherent("ACTIF", 3);
        depot.jetonAttendu = JETON;

        ResultatScan resultat = service.pointerParQr(CONTENU);

        assertTrue(resultat.accepte());
        assertTrue(resultat.expireBientot());
    }

    @Test
    void unScanCameraConserveSaSource() {
        depot.adherent = adherent("ACTIF", 12);
        depot.jetonAttendu = JETON;

        ResultatScan resultat = service.pointerParQr(CONTENU, "CAMERA");

        assertTrue(resultat.accepte());
        assertEquals("CAMERA", resultat.source());
        assertEquals("CAMERA", depot.source);
        assertEquals("ACCEPTE", depot.dernierResultat);
    }

    @Test
    void unMembreInactifEstRefusePourAbsenceDAbonnement() {
        depot.adherent = adherent("INACTIF", 0);
        depot.jetonAttendu = JETON;

        ResultatScan resultat = service.pointerParQr(CONTENU);

        assertEquals(ResultatScan.Statut.REFUSE, resultat.statut());
        assertEquals("Aucun abonnement", resultat.message());
        assertEquals("REFUSE", depot.dernierResultat);
    }

    private static int researchCount(FauxDepot depot) {
        return depot.recherches;
    }


    @Test
    void apresLaFenetreDeCinqMinutesLePointageEstAccepte() {
        depot.adherent = adherent("ACTIF", 12);
        depot.jetonAttendu = JETON;
        depot.derniere = LocalDateTime.now().minusMinutes(6);

        ResultatScan resultat = service.pointerParQr(CONTENU);
        assertEquals(ResultatScan.Statut.ACCEPTE, resultat.statut());
        assertEquals("QR_CODE", depot.source);
        assertEquals(42, depot.utilisateurId);
        assertTrue(resultat.message().contains("12 jour(s)"));
        assertEquals(List.of("ACCEPTE"), depot.journaux);
    }

    @Test
    void lePointageManuelAccepteLesDeuxEcrituresDuMatricule() {
        depot.adherent = adherent("ACTIF", 3);

        ResultatScan resultat = service.pointerManuel("GYM-000001");
        assertEquals(ResultatScan.Statut.ACCEPTE, resultat.statut());
        assertEquals("MANUEL", depot.source);

        depot.ecriture = false;
        depot.derniere = null;
        ResultatScan technique = service.pointerManuel("MB0001");
        assertEquals(ResultatScan.Statut.ACCEPTE, technique.statut());
        assertEquals("MANUEL", depot.source);
    }

    private static DepotPresence.AdherentQr adherent(String statut, int joursRestants) {
        return new DepotPresence.AdherentQr(
                7, "MB0001", "Diallo", "Awa", "+221770000000",
                null, statut, joursRestants, "MENSUEL");
    }

    /** Dépôt mémoire : aucune base de données n'est nécessaire. */
    private static final class FauxDepot implements DepotPresence {

        private DepotPresence.AdherentQr adherent;
        private String jetonAttendu = JETON;
        private LocalDateTime derniere;
        private boolean ecriture;
        private String source;
        private String dernierResultat;
        private String dernierMotif;
        private int utilisateurId;
        private int fenetre = 5;
        private int notifications;
        private int recherches;
        private DepotPresence.CompteursPresence compteurs = DepotPresence.CompteursPresence.vides();
        private final List<String> journaux = new ArrayList<>();

        @Override
        public Optional<AdherentQr> trouverParQr(String numeroMembre, String jeton) {
            recherches++;
            if (adherent == null
                    || !adherent.numeroMembre().equals(numeroMembre)
                    || !jetonAttendu.equals(jeton)) {
                return Optional.empty();
            }
            return Optional.of(adherent);
        }

        @Override
        public Optional<AdherentQr> trouverParMatricule(String numeroMembre) {
            recherches++;
            if (adherent == null || !adherent.numeroMembre().equals(numeroMembre)) {
                return Optional.empty();
            }
            return Optional.of(adherent);
        }

        @Override
        public LocalDateTime dernierePresence(int membreId) {
            return derniere;
        }

        @Override
        public void enregistrerScan(int membreId, int utilisateurId, String source) {
            assertNotNull(adherent);
            this.ecriture = true;
            this.source = source;
            this.utilisateurId = utilisateurId;
        }

        @Override
        public void enregistrerScan(int membreId, int utilisateurId, String source,
                                    String resultat, String motif) {
            enregistrerScan(membreId, utilisateurId, source);
            this.dernierResultat = resultat;
            this.dernierMotif = motif;
        }

        @Override
        public void journaliserScan(String contenu, String statut, String motif,
                                    Integer membreId, int utilisateurId) {
            journaux.add(statut);
        }

        @Override
        public int fenetreDoublonMinutes() {
            return fenetre;
        }

        @Override
        public void notifierRefus(String contenu, String motif, Integer membreId,
                                  int utilisateurId) {
            notifications++;
        }

        @Override
        public CompteursPresence compteurs() {
            return compteurs;
        }
    }
}
