# Meltdown-Tracker (Android)

Native Android-App für den Meltdown-Tracker des Familien-Webstacks. Ein
Eintrag ist ein **Kind**, ein **Zeitpunkt**, eine **Intensität von 1 (mild)
bis 10 (maximal)** und ein optionaler **Auslöser**. Dazu gibt es einen
chronologischen Verlauf, wie in der Weboberfläche bewusst ohne Dauer,
Diagnose oder Auswertung.

Kotlin, Jetpack Compose (Material 3), AGP 9 mit Built-in Kotlin. Aufbau,
Werkzeuge folgen **StillzeitTracker-Android**, die Oberfläche dem
Designsystem **Minze & Honig 2.0** wie die Web-Version.

| | |
|---|---|
| applicationId | `org.dwarftsch.meltdown` |
| minSdk / targetSdk | 26 / 37 |
| Server-Gegenstück | `meltdown-tracker/api.php` auf dem Webserver (nicht Teil dieses Repos, siehe „REST-API (Server)“) |

---

## Funktionen

- **Erfassen:** Wie im Web steht „Neuer Eintrag“ oben auf der Startseite:
  Kind, Zeitpunkt („Jetzt“ oder anderer Zeitpunkt per Datum + Uhrzeit),
  Intensität 1–10 und Auslöser (höchstens 200 Zeichen), dann „Eintrag
  speichern“. Vorausgewählt ist das gefilterte, zuletzt verwendete bzw.
  einzige Kind.
- **Verlauf:** Darunter, neueste zuerst, nach Tagen gruppiert, nach Kind
  filterbar. Ältere Einträge kommen seitenweise (50 Stück) per „Ältere Einträge
  laden“. Bearbeiten über den Stift (eigene Ansicht „Eintrag bearbeiten“ mit
  „Eintrag löschen“); Löschen auch über den Papierkorb oder durch Wischen nach
  links, immer mit Rückfrage.
- **Kinder verwalten** (Personen-Symbol oben): anlegen, umbenennen, löschen.
  Ein Kind mit Einträgen wird wie im Web nicht gelöscht (Server: 409) und zeigt
  ein Schloss.
- **Einstellungen** sind immer über das Regler-Symbol oben erreichbar, auch
  wenn keine Verbindung besteht. Die Fehleransicht hat zusätzlich einen
  eigenen Einstellungen-Button.

## Datenquellen

| Modus | Auth | Prefs-Schlüssel |
|---|---|---|
| **Server (mTLS)**, Standard | Client-Zertifikat (`client.crt` + `client.key` aus einem per Dateiauswahl freigegebenen Ordner), optional zusätzlich `X-API-Key` | `mtls_url`, `mtls_api_key`, `cert_folder_uri` |
| **Server (Cloudflare Access)** | `CF-Access-Client-Id` + `CF-Access-Client-Secret`, optional zusätzlich `X-API-Key` | `cloudflare_url`, `cf_access_client_id`, `cf_access_client_secret`, `cloudflare_api_key` |
| **Lokal (SQLite)** | – | `meltdown.db` |

**Adresse:** Es genügt der Ordner, z. B. `https://<host>/meltdown-tracker/`;
`api.php` ergänzt die App (`AppSettings.endpunkt`). Nur `https://`.
Server-Adressen und Zugangsdaten haben **keinen** Vorgabewert im Code. Sie
gehören zu einer Familie und werden auf dem Gerät eingetragen.

**Welcher Modus für welchen Host:** mTLS-Hosts (Client-Zertifikat am
Reverse-Proxy) → Modus mTLS. Hosts hinter Cloudflare Access → Modus Cloudflare.
Der braucht ein Service Token, dem die Access-Anwendung per
Service-Auth-Regel Zugang gewährt, und in der Regel zusätzlich den
Meltdown-API-Key der Familie.

„Verbindung testen“ in den Einstellungen ruft `?action=children` direkt auf,
ohne Offline-Hülle, und zeigt damit den echten Zustand.

Fehlerbilder, die die App gezielt übersetzt:
- **400 ohne JSON** (NPMplus ohne Zertifikat) → Hinweis aufs Zertifikat.
- **Weiterleitung auf `*.cloudflareaccess.com`** oder **403 mit `cf-ray`** →
  Hinweis aufs Service Token.

## REST-API (Server)

Nur GET und POST mit `?action=…`. Schreibzugriffe schicken ein JSON-Objekt
mit **genau** den erlaubten Feldern, denn unbekannte Felder lehnt der Server mit
400 ab.

| Aufruf | Zweck |
|---|---|
| `GET ?action=children` | Kinder (`id`, `name`, `entries`) |
| `GET ?action=entries[&child_id][&limit≤500][&offset]` | Verlauf, neueste zuerst |
| `GET ?action=entry&id=` | Ein einzelner Eintrag. Die App ruft das nicht auf, es ist für andere Programme da. |
| `POST ?action=child_create {name}` / `child_rename {id, name}` / `child_delete {id}` | Kinder |
| `POST ?action=entry_create {child_id, intensity[, create_time][, trigger]}` | Eintrag anlegen |
| `POST ?action=entry_update {id, child_id, create_time, intensity, trigger}` | Eintrag ändern (`trigger: null` löscht den Auslöser). Die App schickt immer alle fünf Felder, der Server nimmt auch `id` plus mindestens ein weiteres. |
| `POST ?action=entry_delete {id}` | Eintrag löschen |

**Zeitpunkte:**
- Beim Erfassen mit „Jetzt“ schickt die App **kein** `create_time`; der
  Server setzt seine eigene Uhrzeit. Er weist Zeitpunkte mehr als 60 s in der
  Zukunft ab, und eine vorgehende Handyuhr würde sonst scheitern.
- Sonst sendet die App immer RFC 3339 **mit Offset und Sekunden**
  (`2026-10-25T02:30:00+01:00`). Eine Berliner Ortszeit ohne Offset in der
  doppelten Stunde der Zeitumstellung würde der Server als mehrdeutig
  ablehnen.
- Ein unveränderter Zeitpunkt bleibt beim Bearbeiten sekundengenau erhalten.

**Antworten:** immer ein JSON-Objekt, auch nach dem Löschen.

| Aufruf | Antwort |
|---|---|
| `children` | `{"children": [{"id": 1, "name": "Anna", "entries": 12}]}`, nach Namen sortiert |
| `entries`, `entry` | `{"entries": [Eintrag, …]}` bzw. `{"entry": Eintrag}` |
| `child_create` (201), `child_rename` | `{"child": {"id", "name", "entries"}}` |
| `entry_create` (201), `entry_update` | `{"entry": Eintrag}` |
| `child_delete`, `entry_delete` | `{"ok": true, "deleted": <id>}` |

Ein Eintrag: `id`, `child_id`, `child_name`, `create_time` (UTC, `2026-06-10T12:30:00Z`), `create_time_local`
(Europe/Berlin, von der App nicht ausgewertet), `intensity`, `trigger` (oder `null`).

Fehler: `{"error": "…"}` mit 400 (Eingabe), 401 (Key), 404 (Aufruf, Kind oder Eintrag unbekannt), 405 (falsche
Methode), 409 (Name vergeben, Kind hat noch Einträge), 413 (Body über 16384 Bytes), 503 (nicht verfügbar).

Die App holt den Verlauf in Seiten zu 50 (`limit=50`); kommen weniger zurück, gilt das als Ende.

### Eigenen Server einrichten

Die Server-Seite gehört nicht zu diesem Repo. Wer einen eigenen Server betreiben will, braucht HTTPS, PHP und
MariaDB/MySQL, die zwei Tabellen unten und eine `api.php`, die die Aufrufe oben beantwortet und den Header
`X-API-Key` prüft (sonst `401`). Dieselbe Anleitung steht in der App unter Einstellungen → „Aufbau API“ und
„Aufbau Datenbank“.

Eine Datenquelle nur für den API-Key hat die App nicht. Bleiben im Modus „Server (Cloudflare Access)“
Client-ID und Client-Secret leer, sendet sie nur `X-API-Key`. Das ist der einfachste Weg für einen eigenen
Server ohne mTLS und ohne Cloudflare.

```sql
CREATE TABLE meltdown_children (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  name VARCHAR(50) NOT NULL,                 -- 1 bis 50 Zeichen, jeder Name nur einmal
  PRIMARY KEY (id),
  UNIQUE KEY uq_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE meltdown_entries (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  child_id INT UNSIGNED NOT NULL,
  create_time DATETIME NOT NULL,             -- UTC
  intensity TINYINT UNSIGNED NOT NULL,       -- 1 (mild) bis 10 (maximal)
  trigger_text VARCHAR(200) NULL DEFAULT NULL, -- in der API: trigger
  PRIMARY KEY (id),
  KEY idx_time (create_time, id),
  KEY idx_child_time (child_id, create_time),
  CONSTRAINT chk_intensity CHECK (intensity BETWEEN 1 AND 10),
  CONSTRAINT fk_child FOREIGN KEY (child_id) REFERENCES meltdown_children (id)
    ON DELETE RESTRICT ON UPDATE CASCADE     -- Kind mit Einträgen bleibt, API: 409
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

## Offline-Betrieb (Server-Modi)

`OfflineService` legt sich über die Server-Quelle; Verhalten wie in der
Stillzeit-App:

- **Lesen:** Kinder und die erste Verlaufsseite je Filter liegen nach jedem
  erfolgreichen Laden in `filesDir/offline/`. Bei einem Netzwerkfehler zeigt
  die App diesen Stand mit Hinweisleiste.
- **Schreiben (nur Einträge):** Was den Server **nachweislich nie erreicht**
  hat (DNS, Verbindungsaufbau, TLS, siehe `Netzfehler`), landet in einer
  Warteschlange mit negativer lokaler ID und Uhr-Symbol. Bei
  Zeitüberschreitung oder Abbruch mitten in der Übertragung bleibt es bei
  einer Fehlermeldung, weil die API keinen Idempotenz-Schlüssel kennt und
  sonst Duplikate entstünden.
- **Reihenfolge:** Solange etwas wartet, gehen neue Schreibzugriffe hinten dran.
  Änderungen und Löschungen eines noch wartenden Eintrags werden direkt in
  dessen Anlegen eingearbeitet.
- **Abarbeiten:** vor jedem Laden und sobald wieder ein Netz da ist. Weist der
  Server eine Aktion inhaltlich zurück, fliegt sie raus und wird gemeldet.
- **Kinder verwalten geht nur online.** Ein offline angelegtes Kind bräuchte
  eine lokale ID für wartende Einträge, und Namenskonflikte fielen erst beim
  Nachholen auf. Ein Kind mit wartenden Einträgen lässt sich nicht löschen.
- **Ablage je Zugang:** Die Ablage hängt an Modus + Endpunkt. Ein Serverwechsel
  zeigt keine fremden Daten und lädt keine Warteschlange zum falschen Server.

## Lokaler Modus (SQLite)

`meltdown.db` hat dieselben Felder wie die Tabellen des Servers (dort `meltdown_children` und
`meltdown_entries`, siehe „Eigenen Server einrichten“):
- `children(id, name UNIQUE COLLATE NOCASE)`
- `entries(id, child_id → children ON DELETE RESTRICT, create_time TEXT UTC, intensity 1–10, trigger_text)`

Die Grenzen sind dieselben wie auf dem Server (`Grenzen` in `Models.kt`):
Name 1–50, Auslöser bis 200 Zeichen (gezählt in Codepoints wie `mb_strlen`),
keine Steuerzeichen, Zeitpunkt ab 2000 und nicht in der Zukunft.

**JSON-Backup** (Einstellungen → Backup) für Kinder + Einträge. Das Format
steht in `LocalBackupService`; der Import ist auf 16 MB begrenzt, wird vor dem
Ersetzen vollständig geprüft und läuft in einer Transaktion.

## Sicherung & Gerätewechsel

`res/xml/data_extraction_rules.xml` (API 31+) und `backup_rules.xml` sind als
**Whitelist** gepflegt:

| | Cloud-Backup | Geräte-Transfer |
|---|---|---|
| `meltdown.db` (ganzer Datenbank-Ordner, wegen WAL) | ✅ | ✅ |
| `meltdown_settings.xml` (URLs, **API-Keys, Service Token**) | ❌ | ✅ |
| `filesDir/offline` (Zwischenspeicher, Warteschlange) | ❌ | ❌ |

Die Freigabe des Zertifikats-Ordners überlebt keinen Gerätewechsel;
`CertSource` prüft das und fragt den Ordner neu ab. **Jedes neue `<include>`
erweitert die Whitelist, und jede neue Prefs-Datei fehlt sonst
stillschweigend.** Die In-App-Erklärung (`DB_INFO_TEXT`) mitziehen.

## Bauen & Testen

```bash
./gradlew :app:testDebugUnitTest      # Unit-Tests (JVM, inkl. MockWebServer)
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease :app:bundleRelease -PbuildNumber=123
```

- **JDK:** Der Gradle-Daemon provisioniert JDK 25 selbst
  (`gradle/gradle-daemon-jvm.properties`). Zum Starten genügt ein JDK 17–25.
- **Signing:** `key.properties` nach `key.properties.example` anlegen. Ohne die
  Datei signieren Release-Builds mit dem Debug-Key (lokal baubar, nicht
  Play-tauglich). `key.properties` und `*.jks` sind gitignored.
- **Tests:** Sie decken Validierung, Endpunkt-Bildung, DST-sichere Zeitformate,
  Anfrageformat gegen `api.php` (MockWebServer), Warteschlange,
  Offline-Hülle und Backup-Prüfung ab.

## Versionierung

- `versionName` steht manuell in `app/build.gradle.kts`; Workflow und Tag lesen
  ihn von dort.
- `versionCode` = `-PbuildNumber`; die CI übergibt `github.run_number`, lokal
  gilt der Fallback 2. Branch-Builds und Releases laufen bewusst in **derselben**
  Workflow-Datei und teilen sich damit den Zähler. Getrennte Dateien hätten
  eigene Zähler, und Play lehnt einen schon einmal verwendeten `versionCode` ab.

## CI / Releases (`.github/workflows/build-release.yml`)

**Branch-Builds:** Jeder Push auf einen Branch außer `main` startet Tests und
baut eine signierte APK + AAB. Beide liegen 14 Tage als Artefakt am Lauf
(Actions → Lauf → *Artifacts*), ohne Release und ohne Play-Upload. So
entsteht z. B. das AAB für den ersten, manuellen Upload in der Play Console.

**Release** manuell per *workflow_dispatch*. Ein Lauf:
1. führt die Unit-Tests aus,
2. baut eine signierte **APK** und hängt sie an ein GitHub-Release
   (`v<version>-<run_number>`),
3. baut optional (`play_upload`, Standard an) ein **App Bundle** und lädt es in
   den gewählten Play-Track (`play_track`: internal/alpha/beta/production,
   Standard `alpha`; `play_status`: `completed` oder `draft`).

Benötigte **Repository-Secrets** (nur Namen, Werte niemals dokumentieren):
`PLAY_KEYSTORE_BASE64`, `PLAY_KEYSTORE_PASSWORD`, `PLAY_KEY_ALIAS`,
`PLAY_KEY_PASSWORD`, `PLAY_SERVICE_ACCOUNT_JSON`.

**Play-Besonderheiten bei einer neuen App:**
- Die App muss in der Play Console angelegt sein, und das **erste** Bundle
  wird dort einmal **von Hand** hochgeladen. Erst danach nimmt die API Uploads
  an.
- Solange die App in Play noch nie veröffentlicht wurde, akzeptiert Play nur
  Releases mit Status `draft` („Only releases with status draft may be created
  on draft app“). Dann `play_status = draft` wählen.
- Der Service-Account braucht in der Play Console Release-Rechte für diese
  App.
- Track-Namen sind case-sensitiv.
- Die Warnung „Dieses App Bundle enthält nativen Code und du hast keine
  Symbole zum Debuggen hochgeladen“ lässt sich nicht beheben und kann
  ignoriert werden. Der einzige native Code ist
  `libandroidx.graphics.path.so` (`androidx.graphics:graphics-path`, kommt mit
  Compose). Google liefert sie bereits gestrippt aus; `ndk.debugSymbolLevel`
  erzeugt daraus nichts (AGP: „native debug metadata has already been
  stripped“).
- Play signiert mit eigenem App-Signing-Key. Der Keystore hier ist nur der
  **Upload-Key**. APKs aus dem GitHub-Release tragen den Upload-Key und lassen
  sich deshalb nicht über eine Play-Installation drüberinstallieren (und
  umgekehrt).

## Architektur

```
Models.kt                    Child, Entry, EntryInput, EntryPage, Grenzen, Zeitformate
MainActivity.kt              Ansichten Start / Kinder / Einstellungen
data/MeltdownService.kt      gemeinsames Interface + ApiException
data/ApiService.kt           REST-Client (OkHttp, mTLS, CF-Token, X-API-Key)
data/LocalService.kt         SQLite (meltdown.db) + Backup-Zugriff
data/OfflineService.kt       Offline-Hülle, Verbindungswache
data/Warteschlange.kt        wartende Schreibzugriffe (rein, testbar)
data/OfflineSpeicher.kt      Ablage je Zugang (filesDir/offline)
data/Netzfehler.kt           nie gesendet vs. mehrdeutig
data/ClientCertificates.kt   PEM (crt/key) → SSLSocketFactory, inkl. PKCS#1→#8
data/CertSource.kt           Zertifikats-Ordner über die Android-Dateiauswahl (SAF)
data/CloudflareServiceToken.kt  Header + Erkennung der Access-Abweisung
data/AppSettings.kt          Prefs, Endpunkt-Bildung, Zugangskennung
data/LocalBackupService.kt   JSON-Backup (Import max. 16 MB)
data/ServiceFactory.kt       Datenquelle nach Einstellung
ui/MhTheme.kt, MhBausteine.kt  Minze & Honig 2.0: Rollen, Figtree, Bausteine
ui/…                         Compose-UI (Start, Eintrag, Kinder, Einstellungen, Dialoge)
```

## Design-System „Minze & Honig 2.0“

Wie die Web-Version (`DesignGuide`, Version 2.0): `ui/MhTheme.kt` enthält die
Rollen-Tokens hell/dunkel aus `design-tokens.json`, die Typo-Skala mit
**Figtree** (nur 400/500/600, Lizenz in `licenses/Figtree-OFL.txt`) und die
Material-Zuordnung; `ui/MhBausteine.kt` die gemeinsamen Bausteine (Kopf,
Buttons, Auswahl, Listen, Hinweise, Felder). Komponenten benutzen nur Rollen
(`Mh.farben.*`, `MhTypo.*`), nie Skalenwerte. Hell/Dunkel folgt dem System,
Dynamic Color bleibt aus.

- Farbe ist Signal, keine Fläche: eine Hauptaktion je Ansicht (Minze-700,
  im Dunkeln Minze-400), sonst Haarlinie oder Text.
- Kind, Zeitpunkt und Intensität sind ruhige Auswahl-Optionen
  (gewählt = `selectedBg`/`onSelected`), der Verlauf eine Liste mit Haarlinien.
- Symbole sind die Liniensymbole des Guides (`res/drawable/ic_mh_*.xml`),
  keine Material-Icons und keine Emojis.

Die Intensität zeigt im Verlauf einen Punkt in der Datenfarbe, immer mit der
Zahl daneben (Farbe ist nie der einzige Informationsträger), Stufen wie im Web:

| Stufe | Rolle |
|---|---|
| 1–3 | `data1` (Minze) |
| 4–7 | `data2` (Honig) |
| 8–10 | `data3` (Flieder) |

Rot bleibt Fehlern und Löschen vorbehalten. Das App-Icon ist ein weißes Herz
auf Flieder-Verlauf und als Themed Icon verfügbar.

## Store-Grafiken (`play/`)

- `icon.svg`: Quelle des Play-Store-Icons. Es ist derselbe Verlauf und dasselbe
  Herz wie im adaptiven Launcher-Icon, im sichtbaren 72er-Ausschnitt des
  108er-Rasters, damit Store und Startbildschirm gleich aussehen.
- `icon-512.png`: Upload-Datei für die Play Console (512 × 512, 32-Bit-PNG
  mit Alpha, ohne eigene Rundung; die Ecken rundet Play selbst).
- Neu erzeugen nach Änderungen an `icon.svg`: `python3 play/render_icon.py`
  (nur Pillow nötig).

## Was nie ins Repo darf

`key.properties`, `*.jks`, Play-Service-Account-JSON, API-Keys, Service
Tokens, Client-Zertifikate, Server-URLs von Familien. Die `.gitignore` deckt
die Dateien ab. Bei neuen Secrets zuerst dort eintragen, dann anlegen.
