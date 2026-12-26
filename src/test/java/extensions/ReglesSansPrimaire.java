package extensions;

import java.math.BigDecimal;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ma.uca.mlia.ocp.domaine.Commande;
import ma.uca.mlia.ocp.strategie.StrategieRemise;

/**
 * Regles de bibliotheque sans @Primary.
 *
 * ATTENTION : cette classe ne doit PAS heriter d'AnnotationConfigApplicationContext.
 * Une classe de configuration lue par @ComponentScan est scannee comme n'importe
 * quel bean ; si elle heritait du contexte, elle serait elle-meme un
 * ApplicationContext candidat a l'injection, et ses @Bean internes seraient
 * enregistres dans tous les contextes qui scannent le package. La configuration
 * est donc separee du contexte qui l'utilise.
 */
@Configuration
public class ReglesSansPrimaire {

    @Bean("a")
    StrategieRemise regleA() {
        return new Regle("regle-a");
    }

    @Bean("b")
    StrategieRemise regleB() {
        return new Regle("regle-b");
    }

    record Regle(String nom) implements StrategieRemise {

        @Override
        public BigDecimal remise(Commande commande) {
            return BigDecimal.ZERO;
        }
    }

    /** Contexte de test : deux strategies, aucun @Primary. */
    public static AnnotationConfigApplicationContext contexte() {
        return new AnnotationConfigApplicationContext(ReglesSansPrimaire.class);
    }
}