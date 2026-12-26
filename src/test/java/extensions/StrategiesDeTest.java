package extensions;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import ma.uca.mlia.ocp.domaine.Commande;
import ma.uca.mlia.ocp.strategie.StrategieRemise;

/**
 * Strategies de test placees hors du package scanne par ConfigOcp
 * ("ma.uca.mlia.ocp") : elles ne polluent donc jamais les contextes normaux.
 * Un plugin reel vivrait de la meme facon dans un jar exterieur.
 */
public final class StrategiesDeTest {

    private StrategiesDeTest() {
    }

    public static StrategieRemise taux(BigDecimal taux, String nom) {
        return new StrategieRemise() {
            @Override
            public String nom() {
                return nom;
            }

            @Override
            public BigDecimal remise(Commande commande) {
                return commande.sousTotal().multiply(taux).setScale(2, RoundingMode.HALF_UP);
            }
        };
    }

    /** Remise superieure au sous-total : doit etre refusee par ServiceCaisse. */
    public static StrategieRemise incoherente() {
        return new StrategieRemise() {
            @Override
            public String nom() {
                return "absurde";
            }

            @Override
            public BigDecimal remise(Commande commande) {
                return commande.sousTotal().add(BigDecimal.TEN);
            }
        };
    }

    public static StrategieRemise nulle(String nom) {
        return taux(BigDecimal.ZERO, nom);
    }

    public static void enregistrer(AnnotationConfigApplicationContext ctx, String nom,
            StrategieRemise implementation, boolean primaire) {
        org.springframework.beans.factory.support.BeanDefinitionBuilder definition =
                org.springframework.beans.factory.support.BeanDefinitionBuilder
                        .genericBeanDefinition(StrategieRemise.class, () -> implementation);
        if (primaire) {
            definition.setPrimary(true);
        }
        ctx.registerBeanDefinition(nom, definition.getBeanDefinition());
    }
}