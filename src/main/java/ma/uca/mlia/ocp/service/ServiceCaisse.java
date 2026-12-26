package ma.uca.mlia.ocp.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import ma.uca.mlia.ocp.domaine.Commande;
import ma.uca.mlia.ocp.strategie.StrategieRemise;

/**
 * Le service ne reference AUCUNE classe concrete de strategie : il ne connait
 * que l'interface et la liste injectee par le conteneur (principe
 * Ouvert/Ferme). Ajouter une regle ne demande aucune modification ici.
 *
 * La regle appliquee est designee par app.remise.strategie. Le defaut depend du
 * profil actif (promo-20% sous "promo", fidelite-10% sinon) : changer de profil
 * suffit donc a changer de regle, sans recompilation ni modification du code.
 */
@Service
public class ServiceCaisse {

    private final List<StrategieRemise> disponibles;
    private final String nomDemande;

    public ServiceCaisse(List<StrategieRemise> disponibles,
            @Value("${app.remise.strategie:fidelite-10%}") String nomDemande) {
        if (disponibles.isEmpty()) {
            throw new IllegalStateException("Aucune StrategieRemise dans le contexte");
        }
        this.disponibles = List.copyOf(disponibles);
        this.nomDemande = nomDemande;
    }

    /**
     * Regle demandee si elle est active, sinon la premiere regle non neutre,
     * sinon n'importe laquelle : le service degrade proprement au lieu de lever
     * une exception quand une regle disparait de la configuration.
     */
    public StrategieRemise getStrategie() {
        return disponibles.stream()
                .filter(s -> s.nom().equals(nomDemande))
                .findFirst()
                .orElseGet(() -> disponibles.stream()
                        .filter(s -> !s.nom().equals("sans-remise"))
                        .findFirst()
                        .orElse(disponibles.get(0)));
    }

    public BigDecimal totalAPayer(Commande commande) {
        BigDecimal sousTotal = commande.sousTotal();
        BigDecimal remise = getStrategie().remise(commande);
        if (remise.compareTo(sousTotal) > 0) {
            throw new IllegalStateException("Remise superieure au sous-total : " + remise);
        }
        return sousTotal.subtract(remise);
    }

    /** Toutes les regles presentes dans le conteneur, triees par nom. */
    public List<String> nomsDisponibles() {
        return disponibles.stream().map(StrategieRemise::nom).sorted().toList();
    }
}