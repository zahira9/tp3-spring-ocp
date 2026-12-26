package ma.uca.mlia.ocp.domaine;

import java.math.BigDecimal;
import java.util.List;

public record Commande(String client, List<LigneCommande> lignes) {

    public BigDecimal sousTotal() {
        return lignes.stream()
                .map(LigneCommande::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
