# Kochbuch (Cookbook)

[English](README.md) · **Deutsch**

Rezepte-App mit Webinterface, REST-API und Android-App für das Kochen Schritt für Schritt.

| Teil | Technik |
|---|---|
| `backend/` | Spring Boot 4.2, Java 25, Thymeleaf + htmx, Spring Security, Flyway, MariaDB |
| `android/` | Kotlin, Jetpack Compose, Retrofit, DataStore – App-ID `de.tiktak.cookbook` |
| `deploy/` | Compose-Datei für openmediavault (`cookbook-app`, `cookbook-db`, `cookbook-backup`) |
| `scripts/cookbook.ps1` | Rezepte und Wochenpläne per REST senden (Claude Code, Wochenplan-Ablauf) |
| `scripts/grocy.ps1` | Vorrat in Grocy: Stammdaten, Einkäufe, Inventur, Bestand, Einkaufsliste (Claude Code) |
| `schema/` | JSON-Schemas für Rezept und Wochenplan |

## Funktionen
- Rezepte anlegen, bearbeiten, kategorisieren; Zutaten und einzelne Schritte, Zutaten je Schritt.
- Import: Webseiten mit schema.org-Daten (z. B. Chefkoch), eingefügter Text; PDF/Screenshot über Claude Code (siehe `CLAUDE.md`).
- Varianten: „Variante ableiten“ kopiert ein Rezept mit Verweis auf das Basisrezept; die Detailseite zeigt die Zutatenunterschiede.
- Wochenpläne: `PUT /api/v1/meal-plans/{weekStart}` legt die Plan-Rezepte getrennt von der Sammlung an (idempotent, Notizen bleiben erhalten). „In Rezeptsammlung übernehmen“ kopiert ein Plan-Rezept.
- Notizen je Schritt aus der App (getippt oder diktiert), im Webinterface sichtbar.
- Portionenumrechnung: in Schritttexten markierte Mengen (`{{200 g}}`) werden mit den Zutaten umgerechnet.
- Vorrat (optional, [Grocy](https://grocy.info)): Bestand je Zutat auf der Rezeptseite, „Gekocht“ bucht die Zutaten
  für die gewählten Portionen ab (rückgängig machbar), Wochenpläne füllen die Grocy-Einkaufsliste. Zutatennamen werden
  unter „Vorrat“ Grocy-Produkten zugeordnet; gleichnamige ordnen sich selbst zu, Grundzutaten lassen sich als „nicht geführt“ markieren.
- Deutsch und Englisch (Browser-Sprache, Umschalter DE/EN).

## REST-API
Basis `/api/v1`, Header `X-Api-Key`. Dokumentation nach Anmeldung unter `/swagger-ui`.
Fehler kommen als RFC-9457-Problem in der Sprache von `Accept-Language`.

## Lokal entwickeln
```powershell
$env:JAVA_HOME = 'D:\tools\Java\Bellsoft Liberica\jdk-25.0.5.1-full'
backend\gradlew -p backend test          # H2; der MariaDB-Test läuft nur mit Docker (CI)
$env:JAVA_HOME = 'D:\tools\Java\Bellsoft Liberica\jdk-21.0.13.1-full'
android\gradlew -p android testReleaseUnitTest lintRelease assembleRelease
```
Starten mit Profil `dev` (Port 18080, Login `admin`/`dev`, API-Key `dev-api-key`) braucht eine MariaDB
(`COOKBOOK_DB_HOST`, `COOKBOOK_DB_PASSWORD`).

## Deployment (openmediavault)
1. Push auf `main` → GitHub Actions testet, baut das APK, bettet es ins Backend ein und schiebt das Image nach `ghcr.io/takvorian/cookbook`.
2. Einmalig auf dem Server (nur wenn das Image privat ist): `docker login ghcr.io` mit einem Token, das nur `read:packages` darf.
3. `deploy/docker-compose.yml` unter „Dienste → Compose → Dateien“ einfügen, Variablen aus `deploy/.env.example` ins Feld „Environment“.
4. Updates: in OMV „Pull“ und neu starten.

Vorrat (optional): `deploy/grocy/docker-compose.yml` als eigenen Stack einfügen, mit `admin`/`admin` anmelden, Passwort
ändern, API-Key anlegen und beim Kochbuch `GROCY_URL` (Adresse aus Sicht von `cookbook-app`) und `GROCY_API_KEY` setzen.

Passwort-Hash erzeugen (einmalig, z. B. mit Docker auf dem Server):
```sh
docker run --rm httpd:alpine htpasswd -nbBC 10 x 'MEIN-PASSWORT' | cut -d: -f2
```
Ergebnis als `{bcrypt}<hash>` eintragen (`$` in OMV als `$$`).

## Android-App
- Download über das Webinterface (`/android`). Einstellungen: Server-Adresse und API-Key.
- Signiert mit einem festen Schlüssel. Das Repo ist öffentlich, deshalb liegt der Keystore **nicht** im Repo:
  - lokal: `android/app/cookbook.jks` + `android/keystore.properties` (beide in `.gitignore`; sicher aufbewahren, z. B. im Passwortmanager),
  - CI: Secrets `COOKBOOK_KEYSTORE_BASE64` (Keystore als Base64) und `COOKBOOK_KEYSTORE_PASSWORD`.
  Ohne Schlüssel entsteht ein unsigniertes Release-APK. Geht der Keystore verloren, lässt sich die App nicht mehr als Update installieren.
- Paketname `de.tiktak.cookbook` in der Android-Entwicklerverifizierung registrieren, SHA-256 des Zertifikats:
  `99:72:AC:F2:33:19:D4:2D:9F:57:E4:C2:19:6D:B3:7E:F7:13:F6:0A:2C:5B:D5:4A:BA:50:20:C2:EC:AC:A9:41`
