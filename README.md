# Cookbook

**English** · [Deutsch](README.de.md)

Recipe app with a web interface, a REST API and an Android app for cooking step by step.

| Part | Technology |
|---|---|
| `backend/` | Spring Boot 4.2, Java 25, Thymeleaf + htmx, Spring Security, Flyway, MariaDB |
| `android/` | Kotlin, Jetpack Compose, Retrofit, DataStore – app ID `de.tiktak.cookbook` |
| `deploy/` | Compose file for openmediavault (`cookbook-app`, `cookbook-db`, `cookbook-backup`) |
| `scripts/cookbook.ps1` | Sends recipes and weekly meal plans via REST (Claude Code, meal plan workflow) |
| `scripts/grocy.ps1` | Pantry in Grocy: master data, purchases, inventory, stock, shopping list (Claude Code) |
| `schema/` | JSON schemas for recipe and meal plan |

## Features
- Create, edit and categorise recipes; ingredients and single steps, ingredients per step.
- Import: web pages with schema.org data (e.g. Chefkoch), pasted text; PDF/screenshot via Claude Code (see `CLAUDE.md`).
- Variants: "Derive variant" copies a recipe and keeps a reference to its base recipe; the detail page shows the ingredient differences.
- Meal plans: `PUT /api/v1/meal-plans/{weekStart}` stores the plan's recipes separately from the collection (idempotent, notes are kept). "Add to collection" copies a meal plan recipe.
- Notes per step from the app (typed or dictated), visible in the web interface.
- Servings conversion: amounts marked in step texts (`{{200 g}}`) are scaled with the ingredients.
- Pantry (optional, [Grocy](https://grocy.info)): stock per ingredient on the recipe page, "Cooked" books the
  ingredients for the chosen servings (undoable), meal plans fill the Grocy shopping list. Ingredient names are linked
  to Grocy products under "Pantry"; names equal to a product link themselves, staples can be marked as not kept in stock.
- German and English (browser language, DE/EN switch).

## REST API
Base path `/api/v1`, header `X-Api-Key`. Documentation after login at `/swagger-ui`.
Errors are RFC 9457 problem details in the language of `Accept-Language`.

## Local development
```powershell
$env:JAVA_HOME = 'D:\tools\Java\Bellsoft Liberica\jdk-25.0.5.1-full'
backend\gradlew -p backend test          # H2; the MariaDB test needs Docker (always runs in CI)
$env:JAVA_HOME = 'D:\tools\Java\Bellsoft Liberica\jdk-21.0.13.1-full'
android\gradlew -p android testReleaseUnitTest lintRelease assembleRelease
```
Running with profile `dev` (port 18080, login `admin`/`dev`, API key `dev-api-key`) needs a MariaDB
(`COOKBOOK_DB_HOST`, `COOKBOOK_DB_PASSWORD`).

## Deployment (openmediavault)
1. Push to `main` → GitHub Actions tests, builds the APK, embeds it into the backend and pushes the image to `ghcr.io/takvorian/cookbook`.
2. Once on the server (only if the image is private): `docker login ghcr.io` with a token limited to `read:packages`.
3. Paste `deploy/docker-compose.yml` into "Services → Compose → Files" and the variables from `deploy/.env.example` into the "Environment" field.
4. Updates: "Pull" in OMV and restart.

Pantry (optional): paste `deploy/grocy/docker-compose.yml` as a separate stack, log in with `admin`/`admin`, change
the password, create an API key and set `GROCY_URL` (address as seen from `cookbook-app`) and `GROCY_API_KEY` for the cookbook.

Create the password hash (once, e.g. with Docker on the server):
```sh
docker run --rm httpd:alpine htpasswd -nbBC 10 x 'MY-PASSWORD' | cut -d: -f2
```
Enter the result as `{bcrypt}<hash>` (write `$` as `$$` in OMV).

## Android app
- Download from the web interface (`/android`). Settings: server address and API key.
- Signed with a fixed key. The repository is public, so the keystore is **not** part of it:
  - locally: `android/app/cookbook.jks` + `android/keystore.properties` (both git-ignored; keep them safe, e.g. in a password manager),
  - CI: secrets `COOKBOOK_KEYSTORE_BASE64` (keystore as Base64) and `COOKBOOK_KEYSTORE_PASSWORD`.
  Without the key the release APK stays unsigned. If the keystore is lost, new builds can no longer be installed as updates.
- Register the package name `de.tiktak.cookbook` in the Android developer verification with the certificate's SHA-256:
  `99:72:AC:F2:33:19:D4:2D:9F:57:E4:C2:19:6D:B3:7E:F7:13:F6:0A:2C:5B:D5:4A:BA:50:20:C2:EC:AC:A9:41`
