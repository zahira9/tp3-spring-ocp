package ma.uca.mlia.ocp.strategie;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import ma.uca.mlia.ocp.domaine.Commande;

/**
 * 20 % sans condition, actifs sous le profil "promo" uniquement.
 * Ce bean et RemiseFidelite partagent le meme contrat : c'est la configuration
 * du conteneur (profil + @Qualifier) qui decide lequel est injecte.
 */
@Component("remisePromo")
@Profile("promo")
public class RemisePromo implements StrategieRemise {

    private static final BigDecimal TAUX = new BigDecimal("0.20");

    @Override
    public String nom() {
        return "promo-20%";
    }

    @Override
    public BigDecimal remise(Commande commande) {
        return commande.sousTotal().multiply(TAUX).setScale(2, RoundingMode.HALF_UP);
    }
}