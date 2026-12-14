package com.sallesport.payment;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.sallesport.ui.format.Formats;

public final class PaiementDemoServeur {

    private static final String CHEMIN = "/paiement";
    private static final String RESSOURCE_PAGE = "/web/paiement-demo.html";

    private static final int DELAI_LECTURE_MS = 30_000;

    private static final int DELAI_ARRET_MS = 1_000;

    private static final List<String> CARTES_VIRTUELLES = List.of(
            "vmware", "virtualbox", "vbox", "hyper-v", "vethernet", "loopback",
            "tap-", "tun", "vpn", "hamachi", "docker", "wsl", "bluetooth", "pseudo");

    private static ServerSocket serveur;
    private static Thread fil;
    private static int port;
    private static String hote;

    private PaiementDemoServeur() {
    }

    public static synchronized String urlPaiement(ModePaiement mode, long montant,
                                                  String reference, String membre) throws IOException {
        demarrer();
        String base = "http://" + hote + ":" + port + CHEMIN;
        return OperateurPaiement.forMode(mode).buildPaymentUrl(base, montant, reference, membre);
    }

    public static synchronized void arreter() {
        ServerSocket local = serveur;
        Thread thread = fil;
        serveur = null;
        fil = null;

        if (local != null) {
            try {
                local.close();
            } catch (IOException ignore) {
                // Rien a faire : le serveur est deja ferme.
            }
        }

        if (thread != null && thread != Thread.currentThread()) {
            thread.interrupt();
            try {
                thread.join(DELAI_ARRET_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void demarrer() throws IOException {
        if (serveur != null && !serveur.isClosed()) {
            return;
        }
        ServerSocket nouveau = new ServerSocket(0, 50, InetAddress.getByName("0.0.0.0"));
        serveur = nouveau;
        port = nouveau.getLocalPort();
        hote = adresseLocale();

        Thread nouveauFil = new Thread(() -> boucle(nouveau), "paiement-demo");
        nouveauFil.setDaemon(true);
        fil = nouveauFil;
        nouveauFil.start();
    }

    private static void boucle(ServerSocket local) {
        while (!local.isClosed()) {
            try (Socket client = local.accept()) {
                client.setSoTimeout(DELAI_LECTURE_MS);
                repondre(client);
            } catch (IOException e) {
                if (local.isClosed()) {
                    return;
                }

            }
        }
    }

    private static void repondre(Socket client) throws IOException {
        BufferedReader lecteur = new BufferedReader(
                new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        String ligne = lecteur.readLine();
        if (ligne == null) {
            return;
        }

        String[] morceaux = ligne.split(" ");
        if (morceaux.length < 2) {
            return;
        }

        String cible = morceaux[1];
        int interrogation = cible.indexOf('?');
        String route = interrogation < 0 ? cible : cible.substring(0, interrogation);
        String requete = interrogation < 0 ? "" : cible.substring(interrogation + 1);

        if ("/".equals(route)) {
            envoyer(client, 302, "text/html; charset=utf-8", "",
                    "Location: " + CHEMIN + (requete.isBlank() ? "" : "?" + requete) + "\r\n");
            return;
        }

        if (!CHEMIN.equals(route)) {
            envoyer(client, 404, "text/plain; charset=utf-8", "Page introuvable.");
            return;
        }

        Map<String, String> params = parametres(requete);
        ModePaiement mode = ModePaiement.fromCode(params.getOrDefault("provider", ""));
        long montant = montant(params.get("amount"));
        String reference = params.getOrDefault("reference", "");
        String membre = params.getOrDefault("member", "");

        envoyer(client, 200, "text/html; charset=utf-8", page(mode, montant, reference, membre));
    }

    private static String page(ModePaiement mode, long montant, String reference, String membre)
            throws IOException {
        String modele;
        try (InputStream entree = PaiementDemoServeur.class.getResourceAsStream(RESSOURCE_PAGE)) {
            if (entree == null) {
                throw new IOException("Page de demonstration introuvable.");
            }
            modele = new String(entree.readAllBytes(), StandardCharsets.UTF_8);
        }

        return modele
                .replace("{{operateur}}", echapper(mode.getLibelle()))
                .replace("{{montant}}", echapper(formaterMontant(montant)))
                .replace("{{reference}}", echapper(valeurOuTiret(reference)))
                .replace("{{membre}}", echapper(valeurOuTiret(membre)));
    }

    private static void envoyer(Socket client, int code, String type, String corps)
            throws IOException {
        envoyer(client, code, type, corps, "");
    }

    private static void envoyer(Socket client, int code, String type, String corps, String entetes)
            throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        String statut = switch (code) {
            case 200 -> "200 OK";
            case 302 -> "302 Found";
            default -> "404 Not Found";
        };
        String entete = "HTTP/1.1 " + statut + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + octets.length + "\r\n"
                + "Connection: close\r\n"
                + entetes
                + "\r\n";
        OutputStream sortie = client.getOutputStream();
        sortie.write(entete.getBytes(StandardCharsets.UTF_8));
        sortie.write(octets);
        sortie.flush();
    }

    private static Map<String, String> parametres(String requete) {
        Map<String, String> params = new HashMap<>();
        if (requete == null || requete.isBlank()) {
            return params;
        }
        for (String paire : requete.split("&")) {
            int egal = paire.indexOf('=');
            String cle = egal < 0 ? paire : paire.substring(0, egal);
            String valeur = egal < 0 ? "" : paire.substring(egal + 1);
            params.put(decoder(cle), decoder(valeur));
        }
        return params;
    }

    private static String decoder(String valeur) {
        try {
            return URLDecoder.decode(valeur, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return valeur;
        }
    }

    private static long montant(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return 0;
        }
        try {
            return Long.parseLong(valeur.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String formaterMontant(long montant) {
        return Formats.montant(montant);
    }

    private static String valeurOuTiret(String valeur) {
        return valeur == null || valeur.isBlank() ? "-" : valeur.trim();
    }

    private static String echapper(String valeur) {
        return valeur
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String adresseLocale() {
        String force = System.getProperty("gymfit.paiement.demo.hote");
        if (force != null && !force.isBlank()) {
            return force.trim();
        }

        String sortie = adresseDeSortie();
        if (sortie != null) {
            return sortie;
        }

        String privee = premiereAdressePrivee();
        return privee != null ? privee : "127.0.0.1";
    }

    private static String adresseDeSortie() {
        try (DatagramSocket sonde = new DatagramSocket()) {
            sonde.connect(InetAddress.getByName("8.8.8.8"), 53);
            InetAddress locale = sonde.getLocalAddress();
            if (locale instanceof Inet4Address
                    && !locale.isAnyLocalAddress()
                    && !locale.isLoopbackAddress()) {
                return locale.getHostAddress();
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    private static String premiereAdressePrivee() {
        String repli = null;
        try {
            for (NetworkInterface carte : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!carte.isUp() || carte.isLoopback() || carte.isPointToPoint()) {
                    continue;
                }
                for (InetAddress adresse : Collections.list(carte.getInetAddresses())) {
                    if (!(adresse instanceof Inet4Address) || !adresse.isSiteLocalAddress()) {
                        continue;
                    }
                    String ip = adresse.getHostAddress();
                    if (carte.isVirtual() || carteVirtuelle(carte)) {
                        if (repli == null) {
                            repli = ip;
                        }
                    } else {
                        return ip;
                    }
                }
            }
        } catch (Exception ignore) {}
        return repli;
    }

    private static boolean carteVirtuelle(NetworkInterface carte) {
        String nom = (carte.getName() + " " + carte.getDisplayName()).toLowerCase(Locale.ROOT);
        for (String mot : CARTES_VIRTUELLES) {
            if (nom.contains(mot)) {
                return true;
            }
        }
        return false;
    }
}
