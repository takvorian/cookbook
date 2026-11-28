# Cookbook (Kochbuch)

Rezepte-App: `backend/` (Spring Boot 4, Java 25, Thymeleaf + htmx, MariaDB), `android/` (Kotlin, Compose, `de.tiktak.cookbook`).

## Regeln für Code
- Quellcode komplett englisch (Bezeichner, Kommentare, Logs). Nutzertexte nur in Ressourcen:
  Backend `messages.properties` (en) + `messages_de.properties`, Android `values/` + `values-de/`.
  `MessagesConsistencyTest` und Android-Lint (`MissingTranslation`) prüfen das.
- Clean Code, Tests zu jeder Änderung. Backend: `backend\gradlew test` (JAVA_HOME = `D:\tools\Java\Bellsoft Liberica\jdk-25.0.5.1-full`).
  Android: `android\gradlew testReleaseUnitTest lintRelease assembleRelease` (JDK 21).

## Rezept aus PDF oder Screenshot importieren
Der Nutzer gibt eine Datei (z. B. aus `D:\kdrive\Rezepte`) und bittet um Import:
1. Datei lesen (PDF über das Read-Werkzeug, Bilder direkt ansehen).
2. JSON nach `schema/recipe.schema.json` in eine Datei im Scratchpad schreiben:
   - `sourceType` = `PDF` bzw. `SCREENSHOT`, `sourceRef` = Dateiname.
   - Zutaten in der Reihenfolge der Schritte; Mengen als Zahl mit Punkt (½ -> 0.5), Einheit getrennt; Salz immer mit Menge.
   - Schritte in einzelne Handgriffe zerlegen („3 Zwiebeln hacken“, „1 Knoblauchzehe pressen“), je Schritt `ingredientPositions` (0-basiert) setzen, Dauer wenn genannt.
   - Passende Kategorien vergeben (vorhandene zuerst: `GET /api/v1/categories`).
3. Senden: `powershell -File D:\claude\kochbuch\scripts\cookbook.ps1 -Recipe <datei.json>`.
4. Ergebnis (Titel, id) melden; Webinterface zeigt es unter `/recipes/<id>`.

Varianten eines vorhandenen Rezepts: `baseRecipeId` setzen.

## Konfiguration für Skripte
`git config --global cookbook.url http://<server>:8081` und `git config --global cookbook.apikey <key>`.
