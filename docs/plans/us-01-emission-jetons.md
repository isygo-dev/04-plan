# Plan US-01 : protéger l'émission de jetons

Spec : `docs/specs/ims-kms-securite-iam-ciam-fraude.md` (US-01). Statut : **développé, à tester**.

## Constat
- `TokenServiceApi.buildToken` est publiée en `POST /api/v1/private/token/public/builder` : elle échappe au filtre JWT.
- Seul appelant métier trouvé : IMS, `AccountService` (liste des applications, deux appels, et connexion QR).
- La connexion QR appelle sans jeton utilisateur.
- L'écran « Token Builder » de l'UI KMS (et ceux de modules Edyra désactivés) l'appelle aussi avec le jeton de l'utilisateur.
- Sans `/public/` et sans jeton, le filtre KMS répond 401 : les appels de service doivent être traités explicitement.

## Solution
Seul un service présentant une clé dédiée peut émettre un jeton. Un jeton utilisateur ne suffit pas : sinon tout utilisateur connecté pourrait en fabriquer un pour n'importe quel tenant.

- Propriété `app.kms.builder.service-key`, fournie par variable d'environnement (`KMS_BUILDER_SERVICE_KEY`), sans valeur par défaut.
- En-tête dédié `X-KMS-BUILDER-KEY`, comparé en temps constant.
- Clé absente ou vide côté KMS : toute émission est refusée.
- La clé `app.feign.api.internal-key` n'est pas réutilisée : elle est versionnée et partagée par tous les services.

## Étapes (réalisées)
1. `TokenServiceApi` : chemin `/public/builder` remplacé par `/builder`.
2. KMS : le filtre JWT ignore ce chemin ; `TokenController` exige la clé et répond 401 sinon.
3. IMS et UI KMS : la clé est ajoutée par une configuration Feign propre à `KmsTokenService`.
4. Configuration : `app.kms.builder.service-key` dans `key-service`, `identity-service` et `key-ui`.
5. Gateway : la route du builder répond 404.

## Décision : écran « Token Builder »
Conservé. L'UI KMS est interne, non accessible de l'extérieur. Tout utilisateur connecté à cette UI peut émettre un jeton tant que US-04 n'est pas faite.

## Vérifications manuelles
- Appel sans clé, avec mauvaise clé ou avec un jeton utilisateur seul : 401.
- Appel par la gateway : refusé.
- IMS : liste des applications et connexion QR fonctionnent.
- KMS démarré sans clé : aucune émission possible.

## Effets de bord
- KMS et IMS doivent être livrés ensemble, avec la même variable d'environnement.
- `TokenServiceApi` est partagée : reconstruire depuis l'agrégateur racine.

## Hors périmètre
`/public/password/access` permet encore au client de choisir ses droits (US-03).
