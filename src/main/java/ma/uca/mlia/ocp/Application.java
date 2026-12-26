package ma.uca.mlia.ocp;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import ma.uca.mlia.ocp.config.ConfigOcp;
import ma.uca.mlia.ocp.domaine.Commande;
import ma.uca.mlia.ocp.domaine.LigneCommande;
import ma.uca.mlia.ocp.service.ServiceCaisse;

/**
 * Demonstration : la regle appliquee est choisie par la configuration
 * (profil + fichier de proprietes), jamais par le code metier.
 */
public class Application {

    public static void main(String[] args) throws Exception {
        Commande commande = new Commande("Zahira", List.of(
                new LigneCommande("Clavier mecanique", 1, new BigDecimal("450")),
                new LigneCommande("Ecran 27 pouces", 2, new BigDecimal("380"))));

        System.out.println("=== contexte par defaut (application.properties) ===");
        decrire(contexte(null, null), commande);

        System.out.println();
        System.out.println("=== profil promo (application-promo.properties) ===");
        decrire(contexte("promo", null), commande);

        System.out.println();
        System.out.println("=== surcharge explicite app.remise.strategie=sans-remise ===");
        decrire(contexte(null, "sans-remise"), commande);
    }

    private static AnnotationConfigApplicationContext contexte(String profil, String strategie)
            throws Exception {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        if (profil != null) {
            ctx.getEnvironment().setActiveProfiles(profil);
        }
        charger(ctx, "application.properties");
        if (profil != null) {
            charger(ctx, "application-" + profil + ".properties");
        }
        if (strategie != null) {
            ctx.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("surcharge",
                            java.util.Map.of("app.remise.strategie", strategie)));
        }
        ctx.register(ConfigOcp.class);
        ctx.refresh();
        return ctx;
    }

    private static void charger(AnnotationConfigApplicationContext ctx, String fichier) throws Exception {
        ClassPathResource ressource = new ClassPathResource(fichier);
        if (!ressource.exists()) {
            return;
        }
        PropertiesPropertySource source = new PropertiesPropertySource(
                fichier, PropertiesLoaderUtils.loadProperties(ressource));
        if (fichier.contains("-promo")) {
            // Les proprietes du profil doivent primer sur application.properties.
            ctx.getEnvironment().getPropertySources().addFirst(source);
        } else {
            ctx.getEnvironment().getPropertySources().addLast(source);
        }
    }

    private static void decrire(AnnotationConfigApplicationContext ctx, Commande commande) {
        try (ctx) {
            ServiceCaisse caisse = ctx.getBean(ServiceCaisse.class);
            System.out.printf("Sous-total          : %.2f DH%n", commande.sousTotal());
            System.out.println("Regle appliquee     : " + caisse.getStrategie().nom());
            System.out.printf("Remise              : %.2f DH%n", caisse.getStrategie().remise(commande));
            System.out.printf("Total a payer       : %.2f DH%n", caisse.totalAPayer(commande));
            System.out.println("Regles disponibles  : " + caisse.nomsDisponibles());
        }
    }
}