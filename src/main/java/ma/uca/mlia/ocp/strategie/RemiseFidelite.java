package ma.uca.mlia.ocp.strategie;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Component;

import ma.uca.mlia.ocp.domaine.Commande;

/** Regle par defaut : 10 % au-dela de 1000 DH de sous-total. */
@Component("remiseFidelite")
public class RemiseFidelite implements StrategieRemise {

    private static final BigDecimal SEUIL = new BigDecimal("1000");
    private static final BigDecimal TAUX = new BigDecimal("0.10");

    @Override
    public String nom() {
        return "fidelite-10%";
    }

    @Override
    public BigDecimal remise(Commande commande) {
        BigDecimal sousTotal = commande.sousTotal();
        if (sousTotal.compareTo(SEUIL) < 0) {
            return BigDecimal.ZERO;
        }
        return sousTotal.multiply(TAUX).setScale(2, RoundingMode.HALF_UP);
    }
}