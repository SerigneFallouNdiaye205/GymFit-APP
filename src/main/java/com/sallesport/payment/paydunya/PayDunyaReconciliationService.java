package com.sallesport.payment.paydunya;

import com.sallesport.dao.PaiementDAO;
import com.sallesport.model.Paiement;
import com.sallesport.service.PaiementService;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class PayDunyaReconciliationService {

    private static final Logger LOG = Logger.getLogger(PayDunyaReconciliationService.class.getName());

    private final PaiementDAO paiementDAO;
    private final PayDunyaClient client;
    private final PaiementService paiementService;

    public PayDunyaReconciliationService(PaiementDAO paiementDAO, PayDunyaClient client) {
        this(paiementDAO, client, new PaiementService());
    }

    public PayDunyaReconciliationService(PaiementDAO paiementDAO, PayDunyaClient client,
                                        PaiementService paiementService) {
        this.paiementDAO = paiementDAO;
        this.client = client;
        this.paiementService = paiementService;
    }

    public static void lancerAuDemarrage() {
        Thread thread = new Thread(() -> {
            try {
                PayDunyaConfig config = PayDunyaConfig.depuisEnvironnement();
                if (!config.estConfigure()) {
                    return;
                }
                new PayDunyaReconciliationService(new PaiementDAO(), new PayDunyaClient(config))
                        .reconcilierEnAttente();
            } catch (Exception e) {
                LOG.log(Level.FINE, "Réconciliation PayDunya ignorée au démarrage", e);
            }
        }, "gymfit-paydunya-reconciliation");
        thread.setDaemon(true);
        thread.start();
    }

    public void reconcilierEnAttente() {
        List<Paiement> paiements = paiementDAO.enAttenteAvecToken();
        for (Paiement paiement : paiements) {
            try {
                PayDunyaClient.Statut statut = client.confirmerPour(paiement);
                String nouveauStatut = mapperStatut(statut);
                if (nouveauStatut != null) {
                    paiementService.appliquerStatutPayDunya(paiement, statut);
                }
            } catch (PayDunyaException e) {
                LOG.log(Level.FINE, "Réconciliation PayDunya différée pour " + paiement.getReference(), e);
            } catch (RuntimeException e) {
                LOG.log(Level.FINE, "Réconciliation PayDunya ignorée pour " + paiement.getReference(), e);
            }
        }
    }

    static String mapperStatut(PayDunyaClient.Statut statut) {
        if (statut == null || statut.statut() == null) {
            return null;
        }
        return switch (statut.statut().toUpperCase()) {
            case "COMPLETED" -> "PAYE";
            case "PENDING" -> null;
            case "CANCELLED", "CANCELED" -> "ANNULE";
            case "FAILED" -> "ECHEC";
            case "EXPIRED" -> "EXPIRE";
            default -> null;
        };
    }
}
