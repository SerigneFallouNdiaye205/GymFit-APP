package com.sallesport.outils;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/**
 * Photos de profil DEMO - illustrations de profil soignees, recuperees depuis
 * l'API DiceBear (style « personas », licence CC0).
 *
 * <p>Les versions precedentes dessinaient les visages a la main en Java2D :
 * carres colores aux initiales, puis silhouettes grises, puis portraits
 * traces — aucun ne se lisait comme une vraie photo de profil. Le style
 * « personas » de DiceBear donne a place des illustrations plates
 * soignees, du meme esprit que les avatars de Notion ou Slack.</p>
 *
 * <p>Chaque visage est deterministe : il derive de la « graine » (seed)
 * associee a la personne, donc la meme personne garde toujours la meme
 * apparence d'une regeneration a l'autre, et deux personnes differentes ne
 * se ressemblent pas.</p>
 *
 * <p><b>Le sexe est impose, il n'est pas laisse au hasard.</b> DiceBear ne
 * deduit rien d'un nom : sans contrainte, il tire la coiffure et la barbe au
 * hasard dans une liste mixte de vingt coiffures, si bien qu'une adherente
 * sort barbue ou avec une coupe de jeune homme, et qu'un adherent
 * sort avec des tresses. C'est exactement le derapage corrige ici : chaque
 * profil porte son sexe, et les parametres {@code hair}, {@code mouth} et
 * {@code facialHairProbability} restreignent la tirage a des variantes qui se
 * lisent sans ambiguite comme feminines ou masculines.</p>
 *
 * <p>Reproductible : {@code mvn -B -DskipTests test-compile} puis
 * {@code java -cp target\test-classes com.sallesport.outils.GenerateurPhotosDemo
 * <racine du projet>} regenere tous les fichiers (connexion internet
 * requise). Les images sont ecrites a la fois dans {@code photos/} (chemin
 * relatif suivi par la base) et dans {@code src/main/resources/photos/}
 * (repli embarque de l'Avatar).</p>
 */
public final class GenerateurPhotosDemo {

    /** Taille des images : 512 px, comme les photos choisies sur l'ecran. */
    private static final int TAILLE = 512;

    /** Fonds doux et desatures proposes a DiceBear : la couleur vit avec la photo. */
    private static final String FONDS = "d9dee7,e3e6ec,cfd6e0";

    /** Qualite JPEG : lisible a l'ecran sans peser dans les ressources. */
    private static final float QUALITE = 0.92f;

    /**
     * Coiffures du style personas qui se lisent sans ambiguite comme
     * feminines : carres, longueurs portees, chignons et tresses — jamais de
     * coupe rasee.
     */
    private static final List<String> CHEVEUX_FEMME = List.of(
            "bobBangs", "bobCut", "curly", "curlyBun",
            "extraLong", "long", "pigtails", "straightBun");

    /**
     * Coiffures courtes du style personas, complementaires de la liste
     * feminine : la liste complete ne contient aucune chevelure longue.
     *
     * <p>{@code sideShave} est exclude : cette variante dessine une unique
     * meche jusqu'a la poitrine, qui se lit comme une chevelure longue.</p>
     */
    private static final List<String> CHEVEUX_HOMME = List.of(
            "bald", "balding", "beanie", "buzzcut", "cap", "curlyHighTop",
            "fade", "mohawk", "shortCombover", "shortComboverChops");

    /**
     * Teintes naturelles imposees : la palette par defaut du style propose du
     * rose et du lilas, qui detonnent sur une fiche adherent et font douter du
     * sexe du visage autant que de la vraie photo.
     */
    private static final String CHEVEUX_TEINTES = "2f2a28,362c47,6c4545,9a6b4a,f29c65";

    /** Levres marquees reservees aux femmes, jamais rendues sur un homme. */
    private static final List<String> BOUCHES_FEMME =
            List.of("bigSmile", "lips", "smile", "surprise");

    /** Bouches masculines : ni levres ni sucette. */
    private static final List<String> BOUCHE_HOMME =
            List.of("bigSmile", "frown", "smile", "smirk", "surprise");

    /** Barbe presente chez la majorite des hommes, jamais chez les femmes. */
    private static final int BARBE_HOMME = 60;

    /**
     * Fichier de sortie -> personne.
     *
     * <p>Les graines portent le nom reel de chaque personne : relire la liste
     * dit qui est qui, et l'ordre d'insertion fixe l'ordre des messages pendant
     * la regeneration. Le sexe est celui de la fiche en base
     * ({@code database/gestion_salle_sport.sql}) : c'est lui qui choisit les
     * variantes, pas le nom.</p>
     */
    private record Profil(String graine, boolean femme) {
    }

    private static final Map<String, Profil> PERSONNES = new LinkedHashMap<>();

    static {
        PERSONNES.put("MB0001", new Profil("Awa Ndiaye", true));
        PERSONNES.put("MB0002", new Profil("Boubacar Fall", false));
        PERSONNES.put("MB0003", new Profil("Mariam Sow", true));
        PERSONNES.put("MB0004", new Profil("Cheikh Diop", false));
        PERSONNES.put("MB0005", new Profil("Fatou Sarr", true));
        PERSONNES.put("MB0006", new Profil("Ousmane Ndiaye", false));
        PERSONNES.put("MB0007", new Profil("Moussa Diop", false));
        PERSONNES.put("MB0008", new Profil("Adzo Zo", true));
        // Comptes agents : le compte coach est rattache a la fiche coach
        // « Awa Fall » (espace_coach_photos.sql), d'ou un visage feminin.
        PERSONNES.put("agent-admin", new Profil("Gymfit Admin", false));
        PERSONNES.put("agent-coach", new Profil("Gymfit Coach", true));
        PERSONNES.put("agent-reception", new Profil("Gymfit Accueil", true));
    }

    private GenerateurPhotosDemo() {
        // Classe utilitaire : aucune instanciation.
    }

    public static void main(String[] args) throws Exception {
        File racine = new File(args.length > 0 ? args[0] : ".");
        File dossierRessources = new File(racine, "src/main/resources/photos");
        File dossierPhotos = new File(racine, "photos");

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();

        for (Map.Entry<String, Profil> personne : PERSONNES.entrySet()) {
            String nomFichier = personne.getKey();
            Profil profil = personne.getValue();

            String url = construireUrl(profil);

            HttpRequest requete = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(90))
                    .GET()
                    .build();

            HttpResponse<byte[]> reponse =
                    client.send(requete, HttpResponse.BodyHandlers.ofByteArray());
            if (reponse.statusCode() != 200) {
                throw new IllegalStateException(nomFichier + " : DiceBear repond "
                        + reponse.statusCode() + " pour « " + profil.graine() + " ».");
            }

            // Le PNG est re-encode en JPEG : le dossier « photos » est
            // historiquement en .jpg et la base pointe ces chemins.
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(reponse.body()));
            if (source == null) {
                throw new IllegalStateException(nomFichier + " : reponse illisible.");
            }
            BufferedImage plat = new BufferedImage(TAILLE, TAILLE, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = plat.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, TAILLE, TAILLE);
            g.drawImage(source, 0, 0, TAILLE, TAILLE, null);
            g.dispose();

            ecrireJpeg(plat, new File(dossierPhotos, nomFichier + ".jpg"));
            ecrireJpeg(plat, new File(dossierRessources, nomFichier + ".jpg"));
            System.out.println(nomFichier + " <- « " + profil.graine() + " » ("
                    + (profil.femme() ? "femme" : "homme") + ")");
        }

        System.out.println(PERSONNES.size() + " avatars regeneres.");
    }

    /**
     * URL DiceBear (API 9.x) : la graine, le fond, puis les variantes imposees
     * par le sexe. Sur la 9.x les options portent {@code hair}, {@code mouth}
     * et {@code facialHairProbability} — les noms <em>Variant</em> de la 10.x y
     * sont ignores silencieusement, ce qui laisserait la tirade au hasard.
     */
    private static String construireUrl(Profil profil) {
        StringBuilder url = new StringBuilder("https://api.dicebear.com/9.x/personas/png?seed=")
                .append(encoder(profil.graine()))
                .append("&size=").append(TAILLE)
                .append("&backgroundColor=").append(FONDS);

        List<String> cheveux = profil.femme() ? CHEVEUX_FEMME : CHEVEUX_HOMME;
        List<String> bouche = profil.femme() ? BOUCHES_FEMME : BOUCHE_HOMME;

        url.append("&hair=").append(encoder(String.join(",", cheveux)));
        url.append("&mouth=").append(encoder(String.join(",", bouche)));
        url.append("&hairColor=").append(CHEVEUX_TEINTES);
        url.append("&facialHairProbability=")
                .append(profil.femme() ? 0 : BARBE_HOMME);

        return url.toString();
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }

    /** Ecrit le JPEG en conservant une qualite constante d'une regeneration a l'autre. */
    private static void ecrireJpeg(BufferedImage image, File sortie) throws Exception {
        ImageWriter writer = ImageIO.getImageWritersByMIMEType("image/jpeg").next();
        try (ImageOutputStream flux = ImageIO.createImageOutputStream(sortie)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITE);
            writer.setOutput(flux);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
