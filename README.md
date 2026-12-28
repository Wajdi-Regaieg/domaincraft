# DomainCraft — studio de modélisation tactique DDD

**Auteur :** REGAIEG Wajdi — ING-A2-GL-01, Sous-groupe 2 — *Développement Avancé* (Mme KHEMAJA Maha)

## L'idée

DomainCraft est la partie **« modélisation tactique »** d'une application d'aide au DDD : elle prend la suite de
l'Event Storming. Les agrégats, objets valeur et événements découverts pendant l'atelier sont décrits dans un modèle,
**vérifiés contre les règles du DDD**, puis transformés en **squelette de code Java**.

```
Event Storming  ->  [ DomainCraft : décrire -> valider -> générer ]  ->  code Java (entités, records, repositories)
```

Le projet applique lui-même le DDD : son propre domaine (la modélisation tactique) est modélisé avec les briques
qu'il aide à enseigner.

## Bounded Context : « Tactical Modeling »

### Langage ubiquitaire

| Terme | Sens dans ce contexte |
|---|---|
| **ContextModel** | Le modèle tactique d'*un* bounded context (celui de l'utilisateur) |
| **AggregateSpec** | Description d'un agrégat : entité racine, entités enfants, invariants |
| **EntitySpec** | Description d'une entité : un nom, une **identité**, des champs |
| **ValueObjectSpec** | Description d'un objet valeur : des champs, **pas d'identité** |
| **EventSpec** | Description d'un événement de domaine émis par un agrégat |
| **Invariant** | Règle métier qu'un agrégat doit garder vraie, écrite en langage métier |
| **Référence par identité** (`AggregateIdRef`) | Un champ qui désigne un *autre* agrégat par son identifiant |
| **Violation** | Un problème trouvé dans un modèle (erreur bloquante ou avertissement) |

*Spec = description immuable ; ce n'est pas l'objet métier de l'utilisateur, c'est ce qu'on en dit dans le modèle.*

### Briques tactiques utilisées

| Brique DDD | Dans DomainCraft |
|---|---|
| **Aggregate root** | `ContextModel` : seul point d'entrée, tout passe par lui |
| **Entity** | `ContextModel` (identité `ModelId`) et `AggregateSpec` (identité = nom de sa racine) |
| **Value Objects** | `ModelId`, `ElementName`, `FieldName`, `ContextName`, `PackageName`, `Invariant`, `Field`, `FieldType`, `EntitySpec`, `ValueObjectSpec`, `EventSpec`, `ValidationReport`... — ils **se valident eux-mêmes** à la construction |
| **Factory** | `ContextModel.create(...)` (nouveau modèle) et `rehydrate(...)` (reconstruction depuis la base) |
| **Domain Services** | `ModelValidator` (vérifie le modèle entier), `JavaSkeletonGenerator` (génère le code) — sans état, car leur logique compare plusieurs éléments |
| **Repository** | `ContextModelRepository` (interface dans le domaine, implémentation à venir dans l'infrastructure) |
| **Domain Events** | `ModelCreated`, `ElementAdded`, `ElementRemoved`, `ModelValidated`, `ModelRejected`, `CodeGenerated` — au passé, collectés par l'agrégat (`pullEvents()`) |

### Invariants de l'agrégat `ContextModel`

1. **Un nom = un sens** : deux éléments du contexte ne peuvent pas porter le même nom (langage ubiquitaire).
2. Un événement est **émis par un agrégat qui existe** ; un agrégat qui émet encore des événements ne peut pas être supprimé.
3. **Cycle de vie** : `DRAFT → VALIDATED → GENERATED`. Le code n'est généré que depuis un modèle validé,
   et **toute modification ramène le modèle à `DRAFT`**.
4. L'intérieur de l'agrégat n'est pas modifiable de l'extérieur (collections non modifiables, mutateurs non publics).

> **Pourquoi un seul agrégat assez grand ?** Les invariants 1 et 3 portent sur *tous* les éléments à la fois : ils
> doivent être vérifiés dans une seule frontière de cohérence. Le modèle est édité par une personne à la fois et
> contient quelques dizaines d'éléments, donc la taille reste raisonnable. (Compromis assumé : DomainCraft prêche des
> agrégats petits mais ne peut pas se le permettre ici sans perdre l'invariant « un nom = un sens ».)

### Règles DDD vérifiées par `ModelValidator`

| Règle | Gravité | Idée DDD derrière la règle |
|---|---|---|
| `EMPTY_MODEL` | Erreur | Un modèle sans agrégat n'a rien à valider |
| `UNKNOWN_REFERENCE` | Erreur | Une référence doit viser un élément qui existe |
| `CROSS_AGGREGATE_OBJECT_REFERENCE` | Erreur | On ne tient **pas** un objet d'un autre agrégat : on le référence **par identité** |
| `AGGREGATE_ID_REF_NOT_A_ROOT` | Erreur | De l'extérieur, on ne référence qu'une **racine** d'agrégat |
| `VALUE_OBJECT_REFERENCES_ENTITY` | Erreur | Un objet valeur ne dépend pas d'une entité |
| `EVENT_REFERENCES_ENTITY` | Erreur | Un événement est un fait immuable : il porte des identifiants et des objets valeur |
| `AGGREGATE_WITHOUT_INVARIANT` | Avertissement | Un agrégat existe pour protéger une règle |
| `AGGREGATE_TOO_LARGE` | Avertissement | Garder les agrégats petits (plus de 4 entités) |
| `EVENT_NAME_NOT_PAST_TENSE` | Avertissement | Un événement s'est déjà produit : nom au passé |
| `IDENTITY_FIELD_IN_VALUE_OBJECT` | Avertissement | Un champ `id` dans un objet valeur : c'est peut-être une entité |
| `UNUSED_VALUE_OBJECT` | Avertissement | Objet valeur jamais utilisé |
| `SELF_AGGREGATE_ID_REFERENCE` | Avertissement | Un agrégat qui se référence lui-même (arbre ?) |

Les erreurs bloquent la validation ; les avertissements n'empêchent pas la génération.

### Code généré

Pour un modèle de base `com.example.library` :

```
com.example.library.<agregat>        entités + <Racine>Repository  (un repository par racine seulement)
com.example.library.valueobjects     objets valeur (records, constructeur compact qui contrôle les champs)
com.example.library.domainevents     interface DomainEvent + un record par événement
```

Une référence vers un autre agrégat devient le **type de son identité** (ex. `Loan` contient un `Isbn book`, pas un `Book`).
Un test compile réellement le code généré avec le compilateur du JDK.

## Architecture

Architecture en couches / hexagonale : **le domaine ne dépend d'aucun framework** (Java pur).

```
domain/            <- FAIT : modèle, événements, services de domaine, port ContextModelRepository
application/       <- FAIT : cas d'usage, journal des événements (Spring Events)
infrastructure/    <- FAIT : adaptateur JDBC, base H2 (fichier), un document JSON par agrégat
interfaces/rest/   <- FAIT : API REST (Spring Boot), gestion des erreurs, page web
```

## Feuille de route

1. **Domaine** (fait) : modèle, règles, génération, 42 tests unitaires.
2. **Application + REST + persistance** (fait) : Spring Boot, H2, contrôleurs, gestion des erreurs.
3. **Événements** (fait) : publication par Spring Events, journalisation.
4. **Plus tard, si le temps le permet** : Outbox + Kafka, petit front, import d'un export Event Storming.

## Lancer les tests

Prérequis : JDK 21 (pas seulement un JRE : un test compile du code Java) et Maven.

```bash
mvn test
```

## Lancer l’application

Exécuter `DomainCraftApplication`, puis ouvrir :

- http://localhost:8080 : la page web (saisir le modèle, le valider, générer le code) ;
- http://localhost:8080/swagger-ui.html : l’API REST.

## Références

Eric Evans, *Domain-Driven Design Reference* (2015) ; support de cours DDD (Bounded Context, Building Blocks,
Context Mapping, Event Storming).
