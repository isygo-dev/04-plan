# IMS / KMS : sécurité, IAM, CIAM et lutte contre la fraude

Date : 2026-12-28. Périmètre : `02-wams-core/01-kms-core`, `02-wams-core/02-ims-core` et les filtres de `01-wams-stack` qu'ils utilisent.

**Origine des constats :** lecture statique du code et de la configuration versionnée. Rien n'a été exécuté, les modules UI n'ont pas été relus.

- **[V]** : constat revérifié dans le code.
- **[A]** : constat issu de l'audit, à confirmer avant correction.
- **[M]** : fonction manquante (aucune implémentation trouvée).

Domaines : **IAM**, **CIAM**, **FRAUDE**.

## Synthèse

| Criticité | US |
|---|---|
| P0 Critique | US-01 à US-05 |
| P1 Haute | US-06 à US-13 |
| P2 Moyenne | US-14 à US-22 |
| P3 Basse | US-23 à US-28 |

---

# P0 : Critique

## US-01 · Protéger l'émission de jetons · IAM · [V]
**En tant que** responsable sécurité, **je veux** que seuls les services de confiance puissent émettre un jeton, **afin que** personne ne puisse se fabriquer une identité.

**Constat :** `/api/v1/private/token/public/builder` échappe au filtre JWT ; tenant et attributs viennent de l'appelant (`TokenServiceApi.java`, commentaire « TBD secure »).

**Critères d'acceptation**
- Un appel sans preuve d'identité de service reçoit 401.
- L'URL ne contient plus `/public/` et n'est pas routée par la gateway.
- Les appels internes légitimes continuent de fonctionner.

## US-02 · Refuser le jeton quand la validation échoue · IAM · [V]
**En tant que** responsable sécurité, **je veux** qu'une requête soit refusée si KMS ne peut pas valider son jeton, **afin qu'** une panne n'ouvre pas l'accès.

**Constat :** `JwtKmsClientAuthFilter` intercepte toute exception et accepte la requête ; un corps de réponse vide est aussi accepté.

**Critères d'acceptation**
- KMS injoignable, réponse en erreur ou corps vide : requête refusée (401 ou 503).
- La signature du jeton est vérifiée avant d'utiliser ses attributs.
- Les autres services utilisant ce filtre sont recensés et vérifiés.

## US-03 · Calculer les droits côté serveur · IAM · [V]
**En tant que** responsable sécurité, **je veux** que le statut administrateur et les droits viennent de la base d'identités, **afin qu'** un utilisateur ne puisse pas s'élever lui-même.

**Constat :** `/public/password/access` reprend `isAdmin` et `authorities` du corps de la requête (`trust-client-claims=true` par défaut).

**Critères d'acceptation**
- Les valeurs `isAdmin` et `authorities` envoyées par un client non fiable sont ignorées.
- IMS reste capable de transmettre les droits (appelant de confiance authentifié).
- La valeur par défaut est la valeur sûre.

## US-04 · Contrôler les rôles sur les opérations d'administration · IAM · [V]
**En tant qu'** administrateur de tenant, **je veux** que les opérations sensibles exigent un rôle, **afin qu'** un utilisateur ordinaire ne puisse pas administrer les comptes.

**Constat :** aucune autorisation active sur `createTenantAdmin`, `updateAccountIsAdmin`, `updateAccountAdminStatus`. Les droits du contexte Spring sont vides.

**Critères d'acceptation**
- Un utilisateur sans le rôle requis reçoit 403.
- Un administrateur ne peut pas agir sur un compte d'un autre tenant.
- Les autorités du jeton alimentent le contexte Spring Security.
- La génération de mots de passe (`/private/password/generate*`) suit la même règle.

## US-05 · Sécuriser la clé interne HMAC · IAM · [A]
**En tant que** responsable sécurité, **je veux** une clé interne secrète et des signatures non rejouables, **afin que** l'identité ne puisse pas être usurpée par des en-têtes.

**Constat :** clé laissée à sa valeur publique dans la configuration versionnée ; signature sans horodatage ni nonce ; comparaison non constante.

**Critères d'acceptation**
- Le service refuse de démarrer avec la valeur par défaut.
- La signature couvre la requête et expire ; un rejeu est refusé.
- La clé est fournie hors du dépôt Git et a été changée.

---

# P1 : Haute

## US-06 · Sortir les secrets du dépôt · IAM · [A]
**En tant qu'** exploitant, **je veux** des secrets forts hors du dépôt, **afin qu'** une lecture du code ne donne pas accès aux systèmes.

**Critères d'acceptation**
- Aucun mot de passe ni secret JWT en clair dans les fichiers versionnés.
- Secrets JWT HS256 d'au moins 256 bits, renouvelés.
- `PBEWithMD5AndDES` remplacé par un algorithme actuel.

## US-07 · Chiffrer les clés et secrets au repos · IAM · [A]
**En tant que** responsable sécurité, **je veux** que la clé maître soit obligatoire, **afin qu'** aucune clé ne soit stockée en clair.

**Critères d'acceptation**
- Démarrage refusé sans clé maître en production.
- `TokenConfig.secretKey` est chiffré et n'est plus renvoyé par l'API.

## US-08 · Verrouiller les comptes correctement · FRAUDE · [A]
**En tant qu'** utilisateur, **je veux** un verrouillage temporaire après plusieurs échecs, **afin qu'** une erreur de saisie ne me bloque pas et que la force brute soit freinée.

**Constat :** un seul mot de passe faux passe le mot de passe à `BAD`, et le bon est ensuite refusé.

**Critères d'acceptation**
- Seuil et durée de blocage configurables, compteur remis à zéro après succès.
- Le blocage expire automatiquement.

## US-09 · Ne plus journaliser les codes à usage unique · CIAM · [A]
**Critères d'acceptation**
- Aucun OTP, mot de passe ou jeton n'apparaît dans les logs.

## US-10 · Authentifier l'approbation par QR · CIAM · [A]
**En tant qu'** utilisateur, **je veux** être seul à pouvoir approuver une connexion QR avec mon compte.

**Critères d'acceptation**
- `/public/auth/qr/approve` exige un jeton valide ; l'identité ne vient plus des en-têtes.
- Le parcours QR aboutit de bout en bout.

## US-11 · Empêcher l'énumération des utilisateurs · CIAM · [A]
**Critères d'acceptation**
- Réponses identiques que le compte existe ou non (connexion, mot de passe oublié, recherche par e-mail).
- Aucun nom, rôle ou tenant renvoyé sans authentification.

## US-12 · Appliquer une politique de mot de passe · IAM · [A]
**Critères d'acceptation**
- La politique est appliquée à l'enregistrement et au changement, pas seulement à la vérification.
- Hachage Argon2id ou bcrypt, avec migration à la connexion suivante.

## US-13 · Durcir le périmètre par défaut · IAM · [A]
**Critères d'acceptation**
- `strict-perimeter` activé ; CORS limité aux origines connues.
- Autorisation des clés KMS en mode bloquant ; une clé sans politique est refusée.

---

# P2 : Moyenne

## US-14 · Ajouter un second facteur · IAM / CIAM · [M]
**En tant qu'** utilisateur, **je veux** activer un second facteur (TOTP, code e-mail), **afin de** protéger mon compte même si mon mot de passe fuit.

**Critères d'acceptation**
- Enrôlement, codes de secours, obligation configurable par tenant et pour les administrateurs.

## US-15 · Proposer les passkeys · CIAM · [M]
**Critères d'acceptation**
- Enregistrement et connexion WebAuthn/FIDO2 ; plusieurs passkeys par compte, supprimables.

## US-16 · Fiabiliser la récupération de compte · CIAM · [A]
**Critères d'acceptation**
- Le lien fonctionne, expire et n'est utilisable qu'une fois.
- L'URL du lien est configurée par environnement.

## US-17 · Gérer sessions et déconnexion · IAM · [A]
**Critères d'acceptation**
- La déconnexion révoque les jetons.
- Renouvellement avec rotation du refresh token.
- L'utilisateur voit ses sessions et peut les fermer.

## US-18 · Vérifier l'e-mail et le téléphone · CIAM · [M]
**Critères d'acceptation**
- Un compte non vérifié ne peut pas se connecter ; le code expire.

## US-19 · Tracer les événements d'authentification · FRAUDE · [A]
**Critères d'acceptation**
- Succès, échecs, blocages et changements de droits sont enregistrés avec date, compte, tenant, IP et appareil.
- L'IP n'est lue dans `X-Forwarded-For` que derrière un proxy de confiance.
- Une alerte est émise au-delà d'un seuil d'échecs.

## US-20 · Limiter le débit partout · FRAUDE · [A]
**Critères d'acceptation**
- Limite active par défaut sur les routes publiques et l'émission de jetons, partagée entre instances.

## US-21 · Exposer OIDC / OAuth2 · IAM · [M]
**Critères d'acceptation**
- Authorize, token, JWKS, discovery et PKCE, avec un composant éprouvé (Spring Authorization Server ou Keycloak).

## US-22 · Gérer consentements et droits RGPD · CIAM · [M]
**Critères d'acceptation**
- Consentements datés et retirables ; export et effacement des données d'un utilisateur.

---

# P3 : Basse

## US-23 · Évaluer le risque d'une connexion · FRAUDE · [M]
**En tant que** responsable fraude, **je veux** un score de risque par connexion (appareil, localisation, vitesse), **afin de** demander un second facteur ou bloquer.

**Critères d'acceptation**
- Décision autoriser / renforcer / refuser, tracée.
- Le fournisseur (par exemple Transmit Security) est remplaçable et son indisponibilité a un comportement défini.

## US-24 · Détecter les robots · FRAUDE · [M]
**Critères d'acceptation**
- CAPTCHA ou détection de bots sur l'inscription, la connexion et la récupération.

## US-25 · Renforcer les actions sensibles · FRAUDE · [M]
**Critères d'acceptation**
- Nouvelle authentification avant un changement d'e-mail, de facteur ou de droits.

## US-26 · Vérifier l'identité (KYC) · FRAUDE · [M]
À réaliser seulement si le métier l'exige.

**Critères d'acceptation**
- Contrôle de pièce d'identité et de présence par un prestataire.

## US-27 · Fédérer les identités · IAM · [M]
**Critères d'acceptation**
- SAML, LDAP ou SCIM selon les besoins clients confirmés.

## US-28 · Connexion sociale et liaison de comptes · CIAM · [M]
**Critères d'acceptation**
- Connexion via un fournisseur externe ; liaison à un compte existant après preuve de possession.

---

## Questions ouvertes
1. Quel référentiel est exigé : NIST SP 800-63B-4, OWASP ASVS, RGPD, DSP2 ?
2. Ces services sont-ils exposés sur un réseau non maîtrisé ?
3. Le KYC et la signature de transactions font-ils partie du besoin ?
4. Transmit Security est-il imposé ou à comparer avec d'autres solutions ?
