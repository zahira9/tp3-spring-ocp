package ma.uca.mlia.ocp.domaine;

import java.math.BigDecimal;

public record LigneCommande(String produit, int quantite, BigDecimal prixUnitaire) {

    public BigDecimal total() {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }
}
