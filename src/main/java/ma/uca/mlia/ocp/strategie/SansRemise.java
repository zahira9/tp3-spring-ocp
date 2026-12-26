package ma.uca.mlia.ocp.strategie;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

import ma.uca.mlia.ocp.domaine.Commande;

/** Remise nulle : comportement par defaut. */
@Component("sansRemise")
public class SansRemise implements StrategieRemise {

    @Override
    public String nom() {
        return "sans-remise";
    }

    @Override
    public BigDecimal remise(Commande commande) {
        return BigDecimal.ZERO;
    }
}
