# CartSmart Android

**Smarte, 100 % eigenständige Offline-Einkaufsliste für Android (Kotlin & Jetpack Compose)**

Entwickelt als eigenständige native Android-App auf Basis von [HA-CartSmart](https://github.com/keesedip/HA-CartSmart) — komplett ohne Home Assistant, ohne Cloud und ohne Account.

[![Android CI & APK Build](https://github.com/keesedip/CartSmart-Android/actions/workflows/android.yml/badge.svg)](https://github.com/keesedip/CartSmart-Android/actions/workflows/android.yml)
[![GitHub Page](https://img.shields.io/badge/Projektseite-Live--Demo-1fa368.svg)](https://keesedip.github.io/CartSmart-Android/)
[![License: MIT](https://img.shields.io/badge/License-MIT-2d8659.svg)](LICENSE)

🌐 **Projektseite & interaktive Live-Demo:** [keesedip.github.io/CartSmart-Android](https://keesedip.github.io/CartSmart-Android/)

---

## Funktionen

- **Liquid Bento Glass Design (Hell & Dunkel)** — moderne, halbtransparente Glas-Karten auf sanftem Mesh-Hintergrund, schwebende Such-/Eingabekapsel und ergonomisches **Einhand-Glas-Dock** ganz unten (optional Material You ab Android 12)
- **Mehrere Einkaufslisten mit eigenen Kategorien pro Liste** — beliebig viele Listen (z. B. *Supermarkt*, *Drogerie*, *Baumarkt*, *Packliste*) mit eigenem Icon anlegen, umbenennen, wechseln, löschen und Artikel verschieben; **jede Liste hat komplett eigene Kategorien, einen eigenen Ladenweg und eigene gelernte Zuordnungen** — wählbar als **Supermarkt (Standard + eigene)**, **Nur eigene Kategorien** oder **Ohne (flache Liste)**, inkl. Übernehmen von Kategorien aus anderen Listen
- **Spracheingabe** — Mikrofon-Button in der Eingabekapsel zum schnellen Diktieren neuer Artikel (auch mehrere durch Komma getrennt)
- **Einzelne Produktsymbolbilder** — über 150 lokale Produktsymbole (🍎 Äpfel, 🍅 Tomaten, 🥛 Milch, 🥩 Hackfleisch, 🥖 Brot, 🫧 Spülmaschinentabs u. v. m.) in abgerundeten Glas-Kacheln neben jedem Artikel
- **Gemeinsamer Echtzeit-Live-Sync per Messenger (Optional)** — teile jede Liste mit 1 Tipp per WhatsApp, Signal oder Telegram über einen **kurzen Link (`https://cartsmart.cloud.run/j/…`)** mit Android App Links (direkter App-Start ohne Konto via Firebase Anonymous Auth + Firestore Offline-Cache); synchronisiert **Artikel, Artikelreihenfolge, eigene Kategorien, Ladenweg-Reihenfolge, Modus und gelernte Zuordnungen** beim Teilen und live bei allen Teilnehmern
- **Direktes Sortieren am ⋮⋮-Griff (ohne Gedrückthalten)** — Produkte innerhalb einer Kategorie **und** Kategorien im Ladenweg sofort beim Berühren des `⋮⋮`-Griffs verschieben (0 ms Verzögerung, ohne Scroll-Konflikte)
- **Automatische lokale Kategorisierung** — 17 Standardkategorien mit Icons, Farben und umfangreicher deutscher Wortliste sowie automatischer Erkennung eigener Kategorienamen (100 % lokal, keine KI/Cloud)
- **Live-Kategorievorschau & Autovervollständigung** — erkannte Kategorie direkt beim Tippen sehen, bei Bedarf vorab ändern oder Vorschläge aus „Schon mal gekauft“ übernehmen
- **Mengen-Badges & Artikelnotizen** — voran- und nachgestellte Mengen (`2 l Milch`, `500g Hackfleisch`, `Sahne 2x`, `1/2 Brot`) werden als saubere Pill rechts neben dem Artikel dargestellt; optionale Notizen direkt pro Artikel
- **Lernfähige Zuordnung & Verlauf-Verwaltung (pro Liste)** — alle gelernten Zuordnungen der aktiven Liste in den Optionen einsehen, einzeln verlernen oder zurücksetzen; „Schon mal gekauft“-Einträge per langem Druck entfernen oder komplett leeren
- **Kategorieverwaltung pro Liste** — eigene Kategorien mit 18 Farben & 50 Emojis pro Liste anlegen, Standardkategorien je Liste bearbeiten/ausblenden/wiederherstellen oder Kategorien aus einer anderen Liste übernehmen
- **Einkaufswagen & Abschluss mit Rückgängig** — optionaler Fortschrittsbalken im Kopf-Badge, einklappbare Kategorien, daumenfreundliche Zeilen, „Wagen leeren“ und „Einkauf abschließen“ mit Rückgängig-Snackbar
- **Teilen, Offline-First & Offline-Sync (JSON v3)** — lokale Room-SQLite-Datenbank (verlustfreie Migration); aktuelle Liste als Text teilen oder alle Listen inkl. individueller Kategorien, Ladenweg & gelernter Zuordnungen als `.json` sichern, teilen, geräteübergreifend **zusammenführen (Merge)** oder wiederherstellen

---

## Installation (APK)

1. Lade die aktuelle `CartSmart.apk` (signiertes Release-Build) aus den [GitHub Releases](https://github.com/keesedip/CartSmart-Android/releases) oder den [GitHub Actions Artifacts](https://github.com/keesedip/CartSmart-Android/actions) herunter.
2. Öffne die APK auf deinem Android-Gerät (Android 8.0 / API 26 oder neuer) und installiere sie.

---

## Selbst bauen, testen & signierte Releases

Voraussetzungen: **JDK 17 oder 21** und Android SDK (`compileSdk 35`).

```bash
# Unit-Tests ausführen (Kategorieerkennung, Produktsymbole, Mengen-Parser, Offline-Merge)
./gradlew testDebugUnitTest

# Debug-APK bauen
./gradlew assembleDebug
```

### Signierte Release-APKs in GitHub Actions einrichten
Damit zukünftige Updates direkt über eine bestehende Installation drüberinstalliert werden können (ohne Deinstallation & Datenverlust), einmalig einen eigenen Keystore erzeugen und als **GitHub Repository Secrets** (*Settings → Secrets and variables → Actions*) hinterlegen:

```bash
# 1. Keystore lokal erzeugen (sicher aufbewahren, niemals committen!)
keytool -genkey -v -keystore cartsmart-release.keystore \
  -alias cartsmart -keyalg RSA -keysize 2048 -validity 10000

# 2. Base64-String für das GitHub Secret erzeugen
base64 -w 0 cartsmart-release.keystore
```

Folgende 4 Repository Secrets anlegen:
- `KEYSTORE_BASE64` — der Base64-String aus Schritt 2
- `KEYSTORE_PASSWORD` — dein Keystore-Passwort
- `KEY_ALIAS` — `cartsmart`
- `KEY_PASSWORD` — dein Key-Passwort (meist identisch zum Keystore-Passwort)

Sobald diese Secrets gesetzt sind, baut GitHub Actions automatisch optimierte, konsistent signierte **`CartSmart.apk`**-Dateien (~4–6 MB) und hängt sie bei `v*`-Tags direkt ans GitHub Release an.

---

## Architektur

- **UI**: Jetpack Compose + Material 3 (`ShoppingListScreen`, `StoreRouteScreen`, `SettingsScreen`)
- **State**: Unidirektionaler Datenfluss über `CartSmartViewModel` + `StateFlow`
- **Persistenz**: Room SQLite (`CartSmartDatabase`) + Jetpack DataStore (`SettingsRepository`)
- **Offline-Sync**: `BackupCodec` (`kotlinx.serialization`) mit zeitstempelbasierter Merge-Logik

---

## Lizenz
MIT — siehe [LICENSE](LICENSE).
