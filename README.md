# TP 3 — Spring IoC & OCP : stratégies d'injection et sélection d'implémentations

Projet Maven autonome (Spring 6, sans Spring Boot) qui applique le **principe Ouvert/Ferme**
au conteneur IoC : plusieurs implémentations d'un même contrat coexistent, et le conteneur
choisit laquelle injecter selon la configuration — **sans modifier le code métier**.

## Résultats

```
mvn clean test   →  Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
```

Démo (`mvn compile exec:java`) sur une commande de 1 210 DH :

| Contexte | Règle appliquée | Remise | Total à payer |
|---|---|---|---|
| par défaut (`application.properties`) | `fidelite-10%` | 121,00 DH | **1 089,00 DH** |
| profil `promo` (`application-promo.properties`) | `promo-20%` | 242,00 DH | **968,00 DH** |
| surcharge `app.remise.strategie=sans-remise` | `sans-remise` | 0,00 DH | **1 210,00 DH** |

## Le problème

Une caisse qui contient la règle de remise en dur viole l'OCP :

```java
public BigDecimal totalAPayer(Commande c) {
    if (c.sousTotal().compareTo(new BigDecimal("1000")) > 0) {
        return c.sousTotal().multiply(new BigDecimal("0.90"));   // règle figée
    }
    return c.sousTotal();                                        // chaque nouvelle remise
}                                                                // = modifier cette méthode
```

Chaque nouvelle règle (promo, black friday, fidélité) oblige à rouvrir la classe, donc à la
retester entièrement et à risquer une régression sur les règles existantes.

## La solution retenue

```
                  ┌──────────────────────────────┐
                  │  StrategieRemise (interface) │
                  └──────────────┬───────────────┘
        ┌────────────────────────┼───────────────────────────┐
        ▼                        ▼                           ▼
  SansRemise            RemiseFidelite              RemisePromo
  ("sans-remise")       ("fidelite-10%")            ("promo-20%")
                        toujours active             @Profile("promo")

                  ServiceCaisse
        reçoit List<StrategieRemise> + le nom demandé
        (app.remise.strategie), choisit, calcule
```

`ServiceCaisse` ne cite **aucune** classe concrète : il reçoit du conteneur la liste des
implémentations actives et le nom de celle à utiliser. Ajouter une règle = ajouter un
fichier ; le service reste inchangé (fermé à la modification, ouvert à l'extension).

```java
public ServiceCaisse(List<StrategieRemise> disponibles,
                     @Value("${app.remise.strategie:fidelite-10%}") String nomDemande) {
    ...
}

public StrategieRemise getStrategie() {
    return disponibles.stream()
            .filter(s -> s.nom().equals(nomDemande))
            .findFirst()
            .orElseGet(() -> /* première règle non neutre */);
}
```

## Les quatre mécanismes de sélection étudiés

| Mécanisme | Quand l'utiliser | Preuve dans le projet |
|---|---|---|
| Injection par type seul | une seule implémentation | `injectionParTypeAmbigue` montre l'échec à deux |
| `@Qualifier("nom")` | choix figé dans le code | variante examinée, puis écartée |
| `@Primary` | une implémentation désignée par défaut | `nouvelleStrategieSansModifierLeService` |
| `@Profile` + propriété | choix par environnement | `leProfilChangeLaStrategieSansModifierLeService` |

### Pourquoi la propriété a été préférée au `@Qualifier`

Avec `@Qualifier("remiseFidelite")` en dur dans le constructeur, le service **casse au
démarrage** dès que la règle nommée disparaît du contexte. C'est ce qui s'est produit
pendant le développement : sous le profil `promo`, `remiseFidelite` avait été annotée
`@Profile("!promo")`, et `ServiceCaisse` refusait de se construire :

```
UnsatisfiedDependencyException ... No qualifying bean of type StrategieRemise
Dependency annotations: {@Qualifier("remiseFidelite")}
```

Le service était donc **fermé à l'extension** : ajouter une règle exigeait de le modifier.
La version retenue résout la règle par son nom dans la liste injectée, avec repli sur une
règle non neutre — le service démarre quel que soit le profil.

## Piège découvert : `@Primary` multiples

Si deux beans actifs portent `@Primary`, le conteneur refuse de démarrer :

```
more than one 'primary' bean found among candidates: [remiseFidelite, remisePromo, sansRemise]
```

La règle par défaut et la règle promotionnelle ne doivent donc **pas** porter `@Primary`
simultanément. C'est la propriété qui arbitre ici. La variante `@Primary` reste couverte par
`nouvelleStrategieSansModifierLeService` (une seule règle marquée primaire est enregistrée).
En revanche, un scénario « deux `@Primary` » n'est pas figé en test : il empêcherait la
construction du contexte pour toutes les autres assertions, et la documentation Spring
suffit à en établir le comportement, vérifié une fois manuellement pendant le TP.

## Piège découvert : le `@ComponentScan` attrape les classes de test

Première version des tests : des implémentations anonymes `new StrategieRemise() { ... }`
étaient déclarées **dans le package scanné**. Spring les enregistrait comme beans dans
**tous** les contextes, y compris ceux des autres tests :

```
more than one 'primary' bean found among candidates: [..., a, b]
```

Les helpers ont été déplacés dans le package `extensions`, hors de `ma.uca.mlia.ocp`.
Un diagnostic (`ctx.getBeanDefinitionNames()`) a confirmé la fuite avant correction :

```
DIAG remiseFidelite -> class RemiseFidelite
DIAG a              -> class ReglesSansPrimaire$Regle     ← fuite
DIAG b              -> class ReglesSansPrimaire$Regle     ← fuite
```

Une classe de configuration ne doit par ailleurs **pas** hériter d'`ApplicationContext` :
elle serait alors elle-même un bean candidat à l'injection.

## Les 10 tests

| Test | Ce qu'il prouve |
|---|---|
| `injectionParTypeAmbigue` | deux implémentations sans arbitrage → `NoUniqueBeanDefinitionException` |
| `leServiceDependDeLInterface` | aucune référence à une classe concrète dans le service |
| `seuilDeLaRemiseFidelite` | 999 DH → 0 ; 1 000 DH → 100 DH ; 2 000 DH → 200 DH |
| `leProfilChangeLaStrategieSansModifierLeService` | 1 080 DH → 960 DH par simple changement de profil |
| `isolationDesProfils` | un bean de profil inactif est réellement absent |
| `laListeInjecteeSuitLesProfils` | la `List` injectée reflète exactement le profil actif |
| `laRegleEstChoisieParLaConfiguration` | `sans-remise` via propriété → 1 200 DH |
| `nouvelleStrategieSansModifierLeService` | ajout d'une règle à 30 % enregistrée hors du code métier |
| `regleInconnueRetombeSurUnDefaut` | dégradation propre si la règle demandée n'existe pas |
| `remiseIncoherenteRefusee` | remise > sous-total → exception, pas de total négatif |

## Structure

```
tp3-spring-ocp/
├── src/main/java/ma/uca/mlia/ocp/
│   ├── Application.java                 # démo : 3 configurations comparées
│   ├── domaine/{Commande, LigneCommande}.java
│   ├── strategie/{StrategieRemise, SansRemise,
│   │               RemiseFidelite, RemisePromo}.java
│   ├── service/ServiceCaisse.java       # sélection par configuration
│   └── config/ConfigOcp.java
├── src/main/resources/
│   ├── application.properties           # fidelite-10%
│   └── application-promo.properties     # promo-20%
└── src/test/java/
    ├── ma/uca/mlia/ocp/OuvertFermeTest.java
    └── extensions/{StrategiesDeTest, ReglesSansPrimaire}.java
```

## Exécution

```bash
mvn clean test
mvn compile exec:java
```

Analyse détaillée : [docs/RAPPORT-TP3.md](docs/RAPPORT-TP3.md).
