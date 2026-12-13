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
   - `sourceUrl` = Webseite des Originalrezepts (nicht die Druckansicht): aus Kopf-/Fußzeile des PDFs (`pdftotext`),
     abgeschnittene oder Druck-URLs (`wprm_print`, `/drucken/`) über die Seite bzw. Websuche auflösen und auf 200 prüfen.
   - Zutaten in der Reihenfolge der Schritte; Mengen als Zahl mit Punkt (½ -> 0.5), Einheit getrennt; Salz immer mit Menge.
   - Schritte in einzelne Handgriffe zerlegen („3 Zwiebeln hacken“, „1 Knoblauchzehe pressen“), je Schritt `ingredientPositions` (0-basiert) setzen, Dauer wenn genannt.
   - **Mise en place** (der Nutzer ist kein Profikoch und braucht fürs Schneiden länger): erst alle Vorbereitungs-Schritte
     mit Präfix „Vorbereiten:“ (schneiden, schälen, Paste stampfen, Gewürze, die gleichzeitig in den Topf kommen, gemeinsam
     in ein Schälchen, Dosen öffnen, Dips anrühren), danach die Koch-Schritte. Kein Schritt verlangt Schneiden, während
     schon Öl oder Zwiebeln auf dem Herd sind. Ausnahme: was von allein läuft (Reiskocher, Schnellkochtopf, Eier kochen),
     darf früh starten. Eine Zutat darf in Vorbereitungs- und Koch-Schritt referenziert werden.
   - **Mengen im Schritttext markieren** (Portionenumrechnung): jede Menge, die mit den Portionen wächst, in doppelte
     geschweifte Klammern: „{{200 g}} Mung Dal waschen“, „{{3}} Zwiebeln würfeln“, „{{½ TL}} Salz dazugeben“,
     „{{1–2}} Chilis“. Teilmengen einer Zutat genauso („{{½ TL}} vom Salz jetzt, den Rest später“). **Nicht** markieren:
     Zeiten, Temperaturen, Stufen, Größen („1,5-cm-Würfel“, „28er Form“), Anzahl Portionen/Schälchen und persönliche
     Teller-Portionen („Dein Teller: 100 g Penne“). Format im Marker: Zahl (½, 1,5, 1 ½) + optional Einheit.
     Stückzahlen beim Formen/Teilen der Masse markieren („in {{16}} Portionen zu je 60 g“, „{{10}} Bällchen formen“),
     das Gewicht pro Stück, Stück je Pfannendurchgang und Schneiden einer Form („in 8 Stücke schneiden“) nicht.
   - **Backofen:** immer Umluft angeben (Wunsch des Nutzers). Ober-/Unterhitze aus dem Original um 20 °C senken
     (240 °C -> 220 °C Umluft); nur wenn ein Gericht Ober-/Unterhitze wirklich braucht, dabei bleiben und es begründen.
   - Passende Kategorien vergeben (vorhandene zuerst: `GET /api/v1/categories`).
3. Senden: `powershell -File D:\claude\kochbuch\scripts\cookbook.ps1 -Recipe <datei.json>`.
4. Ergebnis (Titel, id) melden; Webinterface zeigt es unter `/recipes/<id>`.

Varianten eines vorhandenen Rezepts: `baseRecipeId` setzen.

## Vorrat pflegen (Grocy)
Grocy führt den Bestand, nur **Hauptzutaten** (Gemüse, Obst, Fleisch/Fisch, Milchprodukte, Eier, Hülsenfrüchte, Nudeln,
Reis, Mehl, Dosen). Salz, Gewürze, Öl, Essig, Brühe-Pulver werden nicht geführt (im Kochbuch unter „Vorrat“ als
„nicht geführt“ markieren: `PUT /api/v1/pantry/mappings` mit `{"ingredientName": "Salz", "tracked": false}`).
Skript: `powershell -File D:\claude\kochbuch\scripts\grocy.ps1` (Hilfe im Kopf des Skripts).
- **Einkauf** („habe 1 kg Möhren gekauft“, Foto vom Kassenbon): Posten den Grocy-Produkten zuordnen (`-Products`),
  Hauptzutaten als JSON-Liste `[{"product", "amount", "unit", "bestBefore"}]` ins Scratchpad schreiben und mit
  `-Purchase <datei>` buchen. Mengen in Einheiten, die Grocy umrechnen kann (kg → g, Stück → g); Packungsgrößen
  vom Bon übernehmen (z. B. 500 g Nudeln). Nicht geführte Posten weglassen und kurz nennen.
  Unbekannte Hauptzutat: nach Rückfrage über `-Setup` anlegen (Einheit, Lagerort, Umrechnung Stück → g).
- **Inventur** („im Kühlschrank sind noch 3 Möhren“): `-Inventory <datei>` setzt den Ist-Bestand.
- **Bestand/Einkaufsliste** anzeigen: `-Stock`, `-ShoppingList`; ablaufende Chargen einzeln: `-Expiring -Days 60`.
- Neue Produkte: Lager-Einheit `g` (bzw. `ml`, `Stück` für Eier/Dosen, `Zehe` für Knoblauch) und Umrechnung für die
  Einheiten der Rezepte (z. B. Zwiebel 1 Stück = 80 g, Möhre 1 Stück = 70 g, Dose Tomaten 1 Dose = 400 g). Produktname
  wie in den Rezepten (Plural, z. B. „Zwiebeln“), dann ordnet das Kochbuch gleichnamige Zutaten selbst zu; andere
  Schreibweisen per `PUT /api/v1/pantry/mappings` mit `productId` verknüpfen. Offene Namen: `GET /api/v1/pantry/mappings`.
- Ergebnis knapp melden (gebucht, nicht zugeordnet, Rückfragen).

## Konfiguration für Skripte
`git config --global cookbook.url http://loki.fritz.box:8888` (extern `https://cookbook.tiktak.de`) und `git config --global cookbook.apikey <key>`.
Grocy: `git config --global grocy.url <url>` und `git config --global grocy.apikey <key>`.
