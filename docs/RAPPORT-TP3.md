# Rapport TP 3 — Spring IoC & OCP

## 1. Objectif

Appliquer le **principe Ouvert/Ferme** (Open/Closed Principle) à l'aide du conteneur Spring :
une famille d'algorithmes interchangeables (les règles de remise), sélectionnés par la
configuration, sans qu'aucune classe existante n'ait besoin d'être modifiée.

C'est la suite directe du TP 2 : le conteneur sait injecter ; reste à décider *quelle*
implémentation injecter quand plusieurs existent.

## 2. Énoncé du problème

```java
public BigDecimal totalAPayer(Commande c) {
    if (c.sousTotal().compareTo(SEUIL) > 0) {
        return c.sousTotal().multiply(new BigDecimal("0.90"));
    }
    return c.sousTotal();
}
```

Trois défauts :

1. **Fermé à l'extension** : chaque nouvelle règle exige de modifier la méthode.
2. **Effet de bord** : modifier une méthode oblige à re-tester toutes les règles existantes.
3. **Non testable isolément** : une règle ne peut pas être vérifiée sans entraîner les autres.

La solution OCP consiste à transformer la branche conditionnelle en **polymorphisme** :
une interface, N implémentations, un mécanisme de sélection externe au code métier.

## 3. Conception

| Élément | Rôle |
|---|---|
| `StrategieRemise` | contrat : `nom()` et `remise(Commande)` |
| `SansRemise` | remise nulle (neutre, toujours disponible) |
| `RemiseFidelite` | 10 % au-delà de 1 000 DH |
| `RemisePromo` | 20 % sans condition, `@Profile("promo")` |
| `ServiceCaisse` | calcule le total, ne connaît que l'interface |
| `application[-promo].properties` | désigne la règle active |

Le service reçoit deux choses du conteneur :

```java
public ServiceCaisse(List<StrategieRemise> disponibles,
                     @Value("${app.remise.strategie:fidelite-10%}") String nomDemande)
```

- `List<StrategieRemise>` : Spring injecte **toutes** les implémentations actives du type. La
  liste est donc un point d'extension automatique : une nouvelle classe apparaît sans que
  personne ne l'enregistre explicitement.
- `nomDemande` : le nom de la règle à privilégier, issu de la configuration.

`getStrategie()` applique une politique de repli en trois temps : règle demandée → première
règle non neutre → première de la liste. Le service ne peut donc pas échouer au démarrage
parce qu'une règle a été retirée, ce qui est le comportement souhaité pour un composant
déployé dans des environnements hétérogènes.

## 4. Les mécanismes de sélection, comparés

### 4.1 Injection par type seul

Fonctionne uniquement avec une seule implémentation. À deux, l'échec est immédiat et explicite :

```
NoUniqueBeanDefinitionException: expected single matching bean but found 2
```

C'est un **avantage** : l'erreur survient au démarrage, pas en production. Le test
`injectionParTypeAmbigue` le vérifie sur un contexte dédié (`extensions.ReglesSansPrimaire`)
qui déclare deux règles sans arbitrage.

### 4.2 `@Qualifier`

```java
public ServiceCaisse(@Qualifier("remiseFidelite") StrategieRemise strategie)
```

Choix explicite et lisible, mais **figé dans le bytecode**. Deux limites observées en pratique :

1. Le nom de bean devient une dépendance de compilation implicite : renommer le bean casse
   l'injection au démarrage.
2. Si l'implémentation visée disparaît du contexte (profil inactif), tout le contexte échoue :

```
UnsatisfiedDependencyException ... No qualifying bean of type StrategieRemise
Dependency annotations: {@Qualifier("remiseFidelite")}
```

Cette erreur a réellement bloqué la première version du TP : `remiseFidelite` était annotée
`@Profile("!promo")` et `ServiceCaisse` exigeait ce nom sous tous les profils. Le service
était donc fermé à l'extension, contrairement à l'objectif du TP.

### 4.3 `@Primary`

Plusieurs candidats, un désigné par défaut. Utile quand une implémentation est *toujours*
le bon choix par défaut.

Piège vérifié : **deux `@Primary` actifs rendent le contexte invalide** —

```
more than one 'primary' bean found among candidates: [remiseFidelite, remisePromo, sansRemise]
```

C'est la raison pour laquelle `RemisePromo` et `RemiseFidelite` n'en portent pas.

### 4.4 `@Profile` + propriété (retenu)

Le profil contrôle **quelles** règles existent, la propriété contrôle **laquelle** est
appliquée. Les deux dimensions sont indépendantes, ce qui permet par exemple de tester la
règle promo hors du profil promo (les tests le font via une `MapPropertySource`).

## 5. Validation

### 5.1 Tests — 10/10

```
mvn clean test
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
```

### 5.2 Démonstration — trois configurations, une seule commande

Sous-total 1 210 DH (1 × 450 + 2 × 380) :

| Configuration | Règle | Remise | Total |
|---|---|---|---|
| `application.properties` | `fidelite-10%` | 121,00 | **1 089,00** |
| profil `promo` | `promo-20%` | 242,00 | **968,00** |
| `app.remise.strategie=sans-remise` | `sans-remise` | 0,00 | **1 210,00** |

Le code métier est identique dans les trois cas ; seuls les fichiers de configuration
changent. C'est la démonstration concrète de l'OCP.

## 6. Incidents rencontrés et corrections

| Incident | Cause | Correction |
|---|---|---|
| `@Primary` en conflit sous profil promo | deux règles marquées `@Primary` | aucun `@Primary` ; arbitrage par propriété |
| Beans `a`, `b` présents dans tous les contextes | implémentations anonymes de test dans le package scanné | déplacement dans `extensions` |
| `ReglesSansPrimaire` lui-même injecté | la classe héritait d'`ApplicationContext` **et** portait `@Configuration` | configuration séparée du contexte |
| Profil promo sans effet dans la démo | `application.properties` chargé **après** le fichier de profil | `addFirst` pour la version profilée |
| Démo affichait `fidelite-10%` sous profil promo | défaut de propriété unique | `application-promo.properties` dédié |

Les deux premiers incidents sont les plus instructifs : ils montrent que le conteneur est
un espace global, et que des éléments de test peuvent y fuiter s'ils sont mal placés.

## 7. Portée et limites

- **Pas de mise à jour dynamique** : changer de règle exige un redémarrage. Une version
  production ajouterait `@RefreshScope` ou un rafraîchissement piloté par `/actuator/refresh`.
- **Sélection par nom** : les noms de règles sont des chaînes, donc non vérifiés à la
  compilation. La politique de repli compense, mais une énumération serait plus sûre.
- **Pas de chaînage de remises** : une seule règle s'applique. Une vraie caisse appliquerait
  éventuellement plusieurs remises cumulables, ce qui demanderait une stratégie
  « composite » (patron décorateur) et une règle d'ordre explicite.
- **Pas de persistance** : la commande est construite en mémoire ; Hibernate arrive au TP 4.
