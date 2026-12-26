package ma.uca.mlia.ocp.strategie;

import java.math.BigDecimal;

import ma.uca.mlia.ocp.domaine.Commande;

/**
 * Point d'extension du calcul du prix.
 * Ajouter une nouvelle remise ne demande AUCUNE modification des classes
 * existantes : il suffit de fournir une nouvelle implementation de cette
 * interface (principe Ouvert/Ferme).
 */
public interface StrategieRemise {

    /** Nom lisible, utilise pour le diagnostic et l'API de consultation. */
    String nom();

    /** Montant de la remise, toujours positif ou nul. */
    BigDecimal remise(Commande commande);
}
