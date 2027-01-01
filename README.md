# Digital Banking

Application bancaire pour le personnel d'une agence : clients, comptes courants et épargne, débits, crédits et virements.

**Backend** : Java 17, Spring Boot 3, Spring Security (JWT), Spring Data JPA, H2
**Frontend** : Angular 17, Bootstrap 5

## Fonctionnalités

- Connexion par JWT avec deux rôles : `USER` consulte, `ADMIN` modifie
- Clients : liste, recherche, ajout, suppression (refusée si le client a encore des comptes)
- Comptes courants avec découvert autorisé, comptes épargne avec taux d'intérêt
- Débit, crédit, virement et historique des opérations
- Un virement est complet ou annulé, même si plusieurs opérations arrivent en même temps
- Documentation Swagger

L'interface Angular couvre la connexion et les clients. Les comptes et les opérations sont disponibles par l'API (Swagger).

## Démarrage

Prérequis : Java 17+ et Node.js 18+ (20+ recommandé).

### Backend

```bash
./mvnw spring-boot:run
```

Sous Windows : `.\mvnw.cmd spring-boot:run`, ou `.\start-backend.ps1` pour arrêter d'abord une ancienne instance.

Cette commande active le profil `local` : comptes de test, données fictives et console H2. Depuis un IDE, activez le profil `local` dans la configuration de lancement.

### Frontend

```bash
cd digital-banking-front
npm install
npm start
```

| Service | URL |
|---------|-----|
| Application | http://localhost:4200 |
| API | http://localhost:8085 |
| Swagger | http://localhost:8085/swagger-ui.html |
| Console H2 (profil `local`) | http://localhost:8085/h2-console |

### Comptes de test (profil `local` uniquement)

| Utilisateur | Mot de passe | Rôles |
|-------------|--------------|-------|
| `user1` | `12345` | USER |
| `admin` | `12345` | USER + ADMIN |

Dans Swagger : appelez `POST /login`, copiez `access-token`, puis collez-le dans **Authorize**.

Console H2 : JDBC URL `jdbc:h2:mem:banking`, utilisateur `sa`, mot de passe vide.

## Hors développement

Sans le profil `local`, l'application refuse de démarrer si ces variables manquent :

| Variable | Rôle |
|----------|------|
| `APP_JWT_SECRET` | Clé de signature, 64 caractères minimum (par exemple `openssl rand -hex 32`) |
| `APP_USER_PASSWORD` | Mot de passe de `user1` |
| `APP_ADMIN_PASSWORD` | Mot de passe de `admin` |
| `APP_CORS_ALLOWED_ORIGINS` | Adresse du frontend (par défaut `http://localhost:4200`) |

La base H2 est en mémoire : les données sont perdues à l'arrêt.

## Tests

```bash
./mvnw test
cd digital-banking-front && npm test -- --watch=false --browsers=ChromeHeadless
```

## Crédits

Projet d'apprentissage ; l'interface Angular s'inspire du tutoriel de M. Youssfi.
