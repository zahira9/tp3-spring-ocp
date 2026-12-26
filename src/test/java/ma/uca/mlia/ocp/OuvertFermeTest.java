package ma.uca.mlia.ocp;

import static extensions.StrategiesDeTest.enregistrer;
import static extensions.StrategiesDeTest.incoherente;
import static extensions.StrategiesDeTest.taux;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import extensions.ReglesSansPrimaire;
import ma.uca.mlia.ocp.config.ConfigOcp;
import ma.uca.mlia.ocp.domaine.Commande;
import ma.uca.mlia.ocp.domaine.LigneCommande;
import ma.uca.mlia.ocp.service.ServiceCaisse;
import ma.uca.mlia.ocp.strategie.RemisePromo;
import ma.uca.mlia.ocp.strategie.StrategieRemise;

class OuvertFermeTest {

    private static AnnotationConfigApplicationContext contexte(String profil, String regleDemandee) {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        if (profil != null) {
            ctx.getEnvironment().setActiveProfiles(profil);
        }
        if (regleDemandee != null) {
            ctx.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("test", java.util.Map.of("app.remise.strategie", regleDemandee)));
        }
        ctx.register(ConfigOcp.class);
        ctx.refresh();
        return ctx;
    }

    private static Commande commande(double premier, double second) {
        return new Commande("client", List.of(
                new LigneCommande("article", 1, BigDecimal.valueOf(premier)),
                new LigneCommande("article", 1, BigDecimal.valueOf(second))));
    }

    @Test
    @DisplayName("Sans regle designee, la resolution par type seul est ambigue")
    void injectionParTypeAmbigue() {
        try (AnnotationConfigApplicationContext ctx = ReglesSansPrimaire.contexte()) {
            assertThatThrownBy(() -> ctx.getBean(StrategieRemise.class))
                    .isInstanceOf(NoUniqueBeanDefinitionException.class)
                    .hasMessageContaining("expected single matching bean but found 2");
            assertThat(ctx.getBean("a", StrategieRemise.class).nom()).isEqualTo("regle-a");
        }
    }

    @Test
    @DisplayName("Le service depend de l'interface, pas d'une implementation")
    void leServiceDependDeLInterface() {
        try (AnnotationConfigApplicationContext ctx = contexte(null, null)) {
            ServiceCaisse caisse = ctx.getBean(ServiceCaisse.class);
            assertThat(caisse.getStrategie()).isInstanceOf(StrategieRemise.class);
            assertThat(caisse.nomsDisponibles()).containsExactly("fidelite-10%", "sans-remise");
        }
    }

    @Test
    @DisplayName("La remise fidelite ne s'applique qu'a partir de 1000 DH")
    void seuilDeLaRemiseFidelite() {
        try (AnnotationConfigApplicationContext ctx = contexte(null, "fidelite-10%")) {
            StrategieRemise fidelite = ctx.getBean(ServiceCaisse.class).getStrategie();

            assertThat(fidelite.remise(commande(499, 500))).isEqualByComparingTo("0");
            assertThat(fidelite.remise(commande(500, 500))).isEqualByComparingTo("100.00");
            assertThat(fidelite.remise(commande(1000, 1000))).isEqualByComparingTo("200.00");
        }
    }

    @Test
    @DisplayName("Le profil promo remplace la regle sans modifier le service")
    void leProfilChangeLaStrategieSansModifierLeService() {
        Commande c = commande(600, 600);

        try (AnnotationConfigApplicationContext normal = contexte(null, null)) {
            assertThat(normal.getBean(ServiceCaisse.class).totalAPayer(c)).isEqualByComparingTo("1080.00");
        }
        try (AnnotationConfigApplicationContext promo = contexte("promo", "promo-20%")) {
            ServiceCaisse caisse = promo.getBean(ServiceCaisse.class);
            assertThat(caisse.getStrategie()).isInstanceOf(RemisePromo.class);
            assertThat(caisse.totalAPayer(c)).isEqualByComparingTo("960.00");
        }
    }

    @Test
    @DisplayName("Un bean marque d'un profil inactif n'existe pas")
    void isolationDesProfils() {
        try (AnnotationConfigApplicationContext ctx = contexte(null, null)) {
            assertThat(ctx.getEnvironment().getActiveProfiles()).isEmpty();
            assertThat(ctx.containsBean("remiseFidelite")).isTrue();
            assertThat(ctx.containsBean("remisePromo")).isFalse();
            assertThatThrownBy(() -> ctx.getBean(RemisePromo.class))
                    .isInstanceOf(NoSuchBeanDefinitionException.class);
        }
        try (AnnotationConfigApplicationContext ctx = contexte("promo", null)) {
            assertThat(ctx.getEnvironment().getActiveProfiles()).containsExactly("promo");
            assertThat(ctx.containsBean("remisePromo")).isTrue();
        }
    }

    @Test
    @DisplayName("La liste injectee reflete exactement les implementations du profil actif")
    void laListeInjecteeSuitLesProfils() {
        try (AnnotationConfigApplicationContext ctx = contexte(null, null)) {
            assertThat(ctx.getBean(ServiceCaisse.class).nomsDisponibles())
                    .containsExactly("fidelite-10%", "sans-remise");
        }
        try (AnnotationConfigApplicationContext ctx = contexte("promo", null)) {
            assertThat(ctx.getBean(ServiceCaisse.class).nomsDisponibles())
                    .containsExactly("fidelite-10%", "promo-20%", "sans-remise");
        }
    }

    @Test
    @DisplayName("La regle appliquee est choisie par la configuration, sans recompilation")
    void laRegleEstChoisieParLaConfiguration() {
        Commande c = commande(600, 600);
        try (AnnotationConfigApplicationContext ctx = contexte(null, "sans-remise")) {
            ServiceCaisse caisse = ctx.getBean(ServiceCaisse.class);
            assertThat(caisse.getStrategie().nom()).isEqualTo("sans-remise");
            assertThat(caisse.totalAPayer(c)).isEqualByComparingTo("1200.00");
        }
        try (AnnotationConfigApplicationContext ctx = contexte(null, "fidelite-10%")) {
            assertThat(ctx.getBean(ServiceCaisse.class).totalAPayer(c)).isEqualByComparingTo("1080.00");
        }
    }

    @Test
    @DisplayName("OCP : une nouvelle regle s'ajoute sans toucher a ServiceCaisse")
    void nouvelleStrategieSansModifierLeService() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(ConfigOcp.class);
            enregistrer(ctx, "remiseBlackFriday", taux(new BigDecimal("0.30"), "black-friday-30%"), true);
            ctx.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("test", java.util.Map.of("app.remise.strategie", "black-friday-30%")));
            ctx.refresh();

            ServiceCaisse caisse = ctx.getBean(ServiceCaisse.class);
            assertThat(caisse.nomsDisponibles())
                    .containsExactly("black-friday-30%", "fidelite-10%", "sans-remise");
            assertThat(caisse.totalAPayer(commande(100, 100))).isEqualByComparingTo("140.00");
        }
    }

    @Test
    @DisplayName("Une regle demandee absente retombe sur la premiere regle non nulle")
    void regleInconnueRetombeSurUnDefaut() {
        try (AnnotationConfigApplicationContext ctx = contexte(null, "regle-qui-nexiste-pas")) {
            assertThat(ctx.getBean(ServiceCaisse.class).getStrategie().nom()).isEqualTo("fidelite-10%");
        }
    }

    @Test
    @DisplayName("Une remise incoherente est refusee plutot que d'afficher un total negatif")
    void remiseIncoherenteRefusee() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
            ctx.register(ConfigOcp.class);
            enregistrer(ctx, "remiseAbsurde", incoherente(), true);
            ctx.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("test", java.util.Map.of("app.remise.strategie", "absurde")));
            ctx.refresh();

            ServiceCaisse caisse = ctx.getBean(ServiceCaisse.class);
            assertThatThrownBy(() -> caisse.totalAPayer(commande(50, 50)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Remise superieure");
        }
    }
}