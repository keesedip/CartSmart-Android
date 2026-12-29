# CartSmart Android

**Smarte, 100 % eigenständige Offline-Einkaufsliste für Android (Kotlin & Jetpack Compose)**

Entwickelt als eigenständige native Android-App auf Basis von [HA-CartSmart](https://github.com/keesedip/HA-CartSmart) — komplett ohne Home Assistant, ohne Cloud und ohne Account.

[![Android CI & APK Build](https://github.com/keesedip/CartSmart-Android/actions/workflows/android.yml/badge.svg)](https://github.com/keesedip/CartSmart-Android/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-2d8659.svg)](LICENSE)

---

## Funktionen

- **Liquid Bento Glass Design (Hell & Dunkel)** — moderne, halbtransparente Glas-Karten auf sanftem Mesh-Hintergrund, schwebende Such-/Eingabekapsel und ergonomisches **Einhand-Glas-Dock** ganz unten (optional Material You ab Android 12)
- **Einzelne Produktsymbolbilder** — über 150 lokale Produktsymbole (🍎 Äpfel, 🍅 Tomaten, 🥛 Milch, 🥩 Hackfleisch, 🥖 Brot, 🫧 Spülmaschinentabs u. v. m.) in abgerundeten Glas-Kacheln neben jedem Artikel
- **Drag & Drop innerhalb der Kategorien** — Produkte direkt am `⋮⋮`-Griff mit Haptic Feedback und sanfter Anhebe-Animation neu anordnen
- **Automatische lokale Kategorisierung** — 17 Standardkategorien mit Icons, Farben und umfangreicher deutscher Wortliste (100 % lokal, keine KI/Cloud)
- **Live-Kategorievorschau & Autovervollständigung** — erkannte Kategorie direkt beim Tippen sehen, bei Bedarf vorab ändern oder Vorschläge aus „Schon mal gekauft“ übernehmen
- **Mengen-Badges & Artikelnotizen** — voran- und nachgestellte Mengen (`2 l Milch`, `500g Hackfleisch`, `Sahne 2x`, `1/2 Brot`) werden als saubere Pill rechts neben dem Artikel dargestellt; optionale Notizen direkt pro Artikel
- **Lernfähige Zuordnung** — manuelle Kategoriewahl wird gemerkt und lässt sich jederzeit wieder auf die automatische Erkennung zurücksetzen
- **Ladenweg & Kategorieverwaltung** — Reihenfolge für deinen Supermarkt sortieren (`▲`/`▼`), eigene Kategorien mit 18 Farben & 50 Emojis anlegen, Standardkategorien bearbeiten, ausblenden, wiederherstellen oder auf Standard zurücksetzen
- **Einkaufswagen & Abschluss mit Rückgängig** — Fortschrittsbalken im Kopf-Badge, einklappbare Kategorien, daumenfreundliche Zeilen, „Wagen leeren“ und „Einkauf abschließen“ mit Rückgängig-Snackbar
- **Offline-First & Offline-Sync (JSON)** — lokale Room-SQLite-Datenbank; Liste, Ladenweg & gelernte Kategorien jederzeit als `.json` teilen, sichern, geräteübergreifend **zusammenführen (Merge)** oder komplett wiederherstellen

---

## Installation (APK)

1. Lade die aktuelle `app-debug.apk` aus den [GitHub Releases](https://github.com/keesedip/CartSmart-Android/releases) oder den [GitHub Actions Artifacts](https://github.com/keesedip/CartSmart-Android/actions) herunter.
2. Öffne die APK auf deinem Android-Gerät (Android 8.0 / API 26 oder neuer) und installiere sie.

---

## Selbst bauen & testen

Voraussetzungen: **JDK 17 oder 21** und Android SDK (`compileSdk 35`).

```bash
# Unit-Tests ausführen (Kategorieerkennung, Mengen-Parser, Offline-Merge)
./gradlew testDebugUnitTest

# Debug-APK bauen
./gradlew assembleDebug
```

Die fertige APK liegt danach unter `app/build/outputs/apk/debug/app-debug.apk`.

---

## Architektur

- **UI**: Jetpack Compose + Material 3 (`ShoppingListScreen`, `StoreRouteScreen`, `SettingsScreen`)
- **State**: Unidirektionaler Datenfluss über `CartSmartViewModel` + `StateFlow`
- **Persistenz**: Room SQLite (`CartSmartDatabase`) + Jetpack DataStore (`SettingsRepository`)
- **Offline-Sync**: `BackupCodec` (`kotlinx.serialization`) mit zeitstempelbasierter Merge-Logik

---

## Lizenz
MIT — siehe [LICENSE](LICENSE).
