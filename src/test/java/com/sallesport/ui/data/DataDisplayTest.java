package com.sallesport.ui.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Logique pure du data display : pagination, statuts, resume de personnes. */
class DataDisplayTest {

    private static final int E = Pages.ELLIPSE;

    @Test
    void nombreDePages() {
        assertEquals(1, Pages.nombreDePages(0, 20));
        assertEquals(1, Pages.nombreDePages(20, 20));
        assertEquals(2, Pages.nombreDePages(21, 20));
        assertEquals(10, Pages.nombreDePages(184, 20));
    }

    @Test
    void peuDePagesToutesVisibles() {
        assertEquals(List.of(0, 1, 2, 3), Pages.visibles(0, 4));
    }

    @Test
    void ellipsesAutourDeLaPageCourante() {
        assertEquals(List.of(0, 1, 2, 3, 4, E, 18), Pages.visibles(1, 19));
        assertEquals(List.of(0, E, 7, 8, 9, E, 18), Pages.visibles(8, 19));
        assertEquals(List.of(0, E, 14, 15, 16, 17, 18), Pages.visibles(17, 19));
    }

    @Test
    void laBarreGardeUneLargeurStable() {
        for (int courante = 0; courante < 19; courante++) {
            assertEquals(7, Pages.visibles(courante, 19).size(), "page " + courante);
        }
    }

    @Test
    void resumeDitToujoursCombien() {
        assertEquals("1–20 sur 184", Pages.resume(0, 20, 184));
        assertEquals("181–184 sur 184", Pages.resume(9, 20, 184));
        assertEquals("0 résultat", Pages.resume(0, 20, 0));
    }

    @Test
    void statutsEnMotsEtExceptionFirst() {
        assertEquals(new Statuts.Rendu("Actif", Statuts.Ton.SUCCES), Statuts.rendu("ACTIF"));
        assertEquals(new Statuts.Rendu("Expiré", Statuts.Ton.ERREUR), Statuts.rendu("expire"));
        assertEquals(new Statuts.Rendu("En attente", Statuts.Ton.ALERTE), Statuts.rendu("EN_ATTENTE"));
        assertEquals(new Statuts.Rendu("À venir", Statuts.Ton.INFO), Statuts.rendu("A_VENIR"));
        assertEquals(new Statuts.Rendu("Inactif", Statuts.Ton.NEUTRE), Statuts.rendu("INACTIF"));
        // Un code inconnu reste lisible, jamais affiche brut en majuscules.
        assertEquals("Hors service", Statuts.rendu("HORS_SERVICE").libelle());
        assertEquals("Inconnu", Statuts.rendu(null).libelle());
    }

    @Test
    void statutsDePaiementEtDEntrainementRestentExplicites() {
        assertEquals(new Statuts.Rendu("Réussi", Statuts.Ton.SUCCES), Statuts.rendu("SUCCESS"));
        assertEquals(new Statuts.Rendu("Échoué", Statuts.Ton.ERREUR), Statuts.rendu("FAILED"));
        assertEquals(new Statuts.Rendu("Remboursé", Statuts.Ton.INFO), Statuts.rendu("REFUNDED"));
        assertEquals(new Statuts.Rendu("Manquée", Statuts.Ton.ERREUR), Statuts.rendu("MISSED"));
        assertEquals(new Statuts.Rendu("En cours", Statuts.Ton.INFO), Statuts.rendu("IN_PROGRESS"));
    }

    @Test
    void resumeDePilePourLecteurDEcran() {
        Personne a = new Personne("Moussa Sow", "Membre");
        Personne b = new Personne("Aïssatou Ndiaye", "Membre");
        Personne c = new Personne("Mamadou Diallo", "Membre");
        Personne d = new Personne("Fatou Ba", "Membre");
        assertEquals("Aucune personne", Personne.resume(List.of()));
        assertEquals("Moussa Sow", Personne.resume(List.of(a)));
        assertEquals("Moussa Sow et Aïssatou Ndiaye", Personne.resume(List.of(a, b)));
        assertEquals("Moussa Sow, Aïssatou Ndiaye et 1 autre", Personne.resume(List.of(a, b, c)));
        assertEquals("Moussa Sow, Aïssatou Ndiaye et 2 autres", Personne.resume(List.of(a, b, c, d)));
    }

    @Test
    void legendeDePersonne() {
        assertEquals("Membre · MB0004", new Personne(1, "Moussa Sow", "Membre", "MB0004", null).legende());
        assertEquals("Coach", new Personne("Fatou Ba", "Coach").legende());
    }

    @Test
    void seulesLesPhotosAbsentesAffichentLesInitiales() {
        assertTrue(Avatar.estPhotoAbsente(null));
        assertTrue(Avatar.estPhotoAbsente("  "));

        // Les dix portraits du jeu separe sont tous des photos valides :
        // aucun ne doit etre traite comme un portrait generique.
        for (String photo : List.of(
                "images/avatars/01_administrateur.png",
                "images/avatars/02_coach.png",
                "images/avatars/03_receptionniste.png",
                "images/avatars/04_adherent.png",
                "images/avatars/05_adherent_homme.png",
                "images/avatars/06_adherente.png",
                "images/avatars/07_adherent_sweat.png",
                "images/avatars/08_adherente_queue_cheval.png",
                "images/avatars/09_adherent_tshirt_noir.png",
                "images/avatars/10_adherente_bandeau.png")) {
            assertFalse(Avatar.estPhotoAbsente(photo), photo);
        }
        assertFalse(Avatar.estPhotoAbsente("photos/membre-15.png"));
    }
}
