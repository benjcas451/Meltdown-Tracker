package org.dwarftsch.meltdown.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.dwarftsch.meltdown.R
import org.dwarftsch.meltdown.data.AppSettings
import org.dwarftsch.meltdown.data.CertSource
import org.dwarftsch.meltdown.data.DataSourceMode
import org.dwarftsch.meltdown.data.LocalBackupService
import org.dwarftsch.meltdown.data.LocalService
import org.dwarftsch.meltdown.data.createConfiguredService
import org.dwarftsch.meltdown.data.meldung

/** Beschreibung der REST-API (Dialog „Aufbau API“). */
private const val API_INFO_TEXT = """
Kurz gesagt

Im Modus "Lokal (SQLite)" bleibt alles auf diesem Gerät. Dann ist diese Seite nicht nötig.

In den Server-Modi speichert die App Kinder und Einträge auf einem eigenen Server, damit mehrere Geräte dieselben Daten sehen. Dafür braucht der Server eine kleine Schnittstelle (API), die die Aufrufe unten beantwortet. Diese Schnittstelle gehört nicht zur App, man richtet sie selbst ein.

Eigenen Server einrichten

1. Man braucht Webspace oder einen Server mit HTTPS, PHP und einer MariaDB- oder MySQL-Datenbank. Ein übliches Hosting-Paket genügt.
2. In der Datenbank die zwei Tabellen anlegen. Die Befehle dafür stehen unter "Aufbau Datenbank".
3. Einen Ordner anlegen, zum Beispiel https://example.org/meltdown-tracker/, und dort eine Datei api.php ablegen, die die Aufrufe unten beantwortet. Diese Seite enthält alles, was ein Entwickler oder eine KI braucht, um die Datei zu schreiben.
4. Einen langen, zufälligen API-Key festlegen. Der Server antwortet nur, wenn die Anfrage ihn im Header "X-API-Key" mitbringt, sonst mit dem Status 401.
5. Diese App hat keine eigene Datenquelle nur für den API-Key. Der einfachste Weg geht so: die Datenquelle "Server (Cloudflare Access)" wählen, Adresse und API-Key eintragen und die Felder "Client-ID" und "Client-Secret" leer lassen. Dann sendet die App nur den API-Key.
6. Als Adresse den Ordner eintragen (https://example.org/meltdown-tracker/). "api.php" hängt die App selbst an. Die Adresse muss mit https:// beginnen.
7. "Verbindung testen" antippen. Steht die Verbindung, über das Personen-Symbol oben das erste Kind anlegen.

Mehr Schutz bieten ein Client-Zertifikat oder Cloudflare Access vor dem Server. Beides ist deutlich mehr Aufwand, siehe "Anmeldung".

Grundregeln

• Gelesen wird mit GET, geschrieben mit POST. Beim Schreiben schickt die App ein JSON-Objekt mit dem Content-Type "application/json".
• Jede Antwort ist ein JSON-Objekt in UTF-8, auch nach dem Löschen. Kommt etwas anderes zurück, meldet die App einen Fehler.
• Fehler kommen als {"error": "Text"} mit passendem HTTP-Status: 400 bei falscher Eingabe, 401 bei fehlendem oder falschem Key, 404 bei unbekanntem Aufruf, Kind oder Eintrag, 409 bei einem Konflikt. Die App zeigt den Text an.
• Zeitpunkte speichert der Server in UTC.
• Name eines Kindes: 1 bis 50 Zeichen, jeder Name nur einmal (Groß- und Kleinschreibung zählt nicht).
• "intensity": ganze Zahl von 1 (mild) bis 10 (maximal).
• "trigger": der Auslöser, freiwillig, höchstens 200 Zeichen. Ohne Auslöser steht dort null.
• Zeitpunkt eines Eintrags: nicht vor dem Jahr 2000 und höchstens 60 Sekunden in der Zukunft.

So sieht ein Eintrag in den Antworten aus:

{"id": 42, "child_id": 1, "child_name": "Anna", "create_time": "2026-06-10T12:30:00Z", "create_time_local": "2026-06-10T14:30:00+02:00", "intensity": 7, "trigger": "Übermüdet"}

• "create_time" ist der Zeitpunkt in UTC. Die App rechnet ihn in die Zeit des Geräts um.
• "child_name" zeigt die App in der Liste an.
• "create_time_local" ist derselbe Zeitpunkt in deutscher Zeit (Europe/Berlin). Die App wertet das Feld nicht aus.

Diese Aufrufe braucht die App

• GET <Basis-URL>api.php?action=children
  Liste der Kinder, nach Namen sortiert. Auch "Verbindung testen" ruft das auf.
  Antwort: {"children": [{"id": 1, "name": "Anna", "entries": 12}]}
  "entries" ist die Zahl der Einträge des Kindes. Ist sie größer als 0, zeigt die App ein Schloss statt "Löschen".

• GET <Basis-URL>api.php?action=entries&limit=50&offset=0
  Die Liste "Verlauf", neueste zuerst. Ist ein Kind als Filter gewählt, kommt &child_id=1 dazu.
  Antwort: {"entries": [...]} mit Einträgen wie oben.
  Die App holt immer 50 Einträge. Für "Ältere Einträge laden" schickt sie den nächsten "offset". Kommen weniger als 50 zurück, bietet sie kein weiteres Laden an.

• POST <Basis-URL>api.php?action=child_create
  Legt ein Kind an. Body: {"name": "Anna"}
  Antwort mit Status 201: {"child": {"id": 1, "name": "Anna", "entries": 0}}
  Gibt es den Namen schon, kommt 409 mit {"error": "Diesen Namen gibt es bereits."}

• POST <Basis-URL>api.php?action=child_rename
  Benennt ein Kind um. Body: {"id": 1, "name": "Anna"}
  Antwort: {"child": {...}}. Bei vergebenem Namen 409, bei unbekanntem Kind 404.

• POST <Basis-URL>api.php?action=child_delete
  Löscht ein Kind. Body: {"id": 1}
  Antwort: {"ok": true, "deleted": 1}
  Hat das Kind noch Einträge, kommt 409 mit {"error": "Kind hat noch Einträge im Verlauf und wird nicht gelöscht."}

• POST <Basis-URL>api.php?action=entry_create
  Legt einen Eintrag an. Body: {"child_id": 1, "intensity": 7}
  Freiwillig dazu: "trigger": "Übermüdet" und "create_time": "2026-06-10T14:30:00+02:00".
  Bei "Jetzt" lässt die App "create_time" weg, dann setzt der Server seine eigene Uhrzeit. Sonst schickt sie den Zeitpunkt immer mit Sekunden und Zeitzonen-Abstand, wie im Beispiel.
  Antwort mit Status 201: {"entry": {...}}. Bei unbekanntem Kind 404.

• POST <Basis-URL>api.php?action=entry_update
  Ändert einen Eintrag. Body: {"id": 42, "child_id": 1, "create_time": "2026-06-10T14:30:00+02:00", "intensity": 7, "trigger": null}
  Die App schickt immer alle fünf Felder. "trigger": null entfernt den Auslöser.
  Antwort: {"entry": {...}}. Bei unbekanntem Eintrag oder Kind 404.

• POST <Basis-URL>api.php?action=entry_delete
  Löscht einen Eintrag. Body: {"id": 42}
  Antwort: {"ok": true, "deleted": 42}. Bei unbekanntem Eintrag 404.

Weitere Aufrufe des Servers

Die App nutzt ihn nicht. Er ist praktisch für andere Programme.

• GET <Basis-URL>api.php?action=entry&id=42
  Ein einzelner Eintrag: {"entry": {...}}. Bei unbekanntem Eintrag 404.

So streng ist der Server der Entwickler

Ein eigener Server muss das nicht nachbauen. Die App hält sich aber daran.

• Felder, die oben nicht genannt sind, lehnt er mit 400 ab.
• "id", "child_id" und "intensity" müssen Zahlen sein, keine Texte in Anführungszeichen.
• Bei "entry_update" genügen "id" und mindestens ein weiteres Feld.
• "limit" darf 1 bis 500 sein (ohne Angabe 100), "offset" 0 bis 1000000.
• Namen und Auslöser dürfen keine Steuerzeichen enthalten. Leerzeichen am Rand schneidet er ab.
• "create_time" nimmt er auch ohne Zeitzone als "2026-06-10T14:30" an und liest es dann als deutsche Zeit.
• Der Body darf höchstens 16384 Bytes groß sein, sonst kommt 413. Bei falscher Methode (GET statt POST oder umgekehrt) kommt 405.

Anmeldung

• Die App sendet den Header "X-API-Key: <Key>" in beiden Server-Modi mit, sobald ein Key eingetragen ist.
• "Server (Cloudflare Access)": Sind Client-ID und Client-Secret eingetragen, sendet die App zusätzlich die Header "CF-Access-Client-Id: <ID>" und "CF-Access-Client-Secret: <Secret>". Cloudflare prüft sie, bevor die Anfrage den Server erreicht. Der Server der Entwickler verlangt dahinter weiterhin den Key. Sind die beiden Felder leer, bleibt nur der Key als Schutz.
• "Server (mTLS)": Die App weist sich mit einem Client-Zertifikat aus. Dafür wählt man in den Einstellungen einen Ordner mit den Dateien client.crt und client.key (PEM-Format, Schlüssel ohne Passwort). Das Zertifikat prüft der Webserver, nicht die api.php. Ohne diese Dateien baut die App in diesem Modus keine Verbindung auf. Der Server der Entwickler verlangt bei gültigem Zertifikat keinen Key mehr.
• Ohne HTTPS verbindet sich die App nicht.
"""

/** Beschreibung der Datenbank auf dem Gerät und der Tabellen eines eigenen Servers (Dialog "Aufbau Datenbank"). */
private const val DB_INFO_TEXT = """
Es gibt zwei Datenbanken, je nach Datenquelle: eine auf diesem Gerät und eine auf dem eigenen Server.

Auf diesem Gerät (Modus "Lokal (SQLite)")

Die App speichert alles in der Datenbank meltdown.db im app-privaten Speicher. Andere Apps haben keinen Zugriff, es findet keine Synchronisation statt. Die App legt die Tabellen selbst an, man muss nichts einrichten.

Tabelle "children":
• id – INTEGER, Primärschlüssel
• name – TEXT, eindeutig (ohne Groß-/Kleinschreibung), 1–50 Zeichen

Tabelle "entries":
• id – INTEGER, Primärschlüssel
• child_id – Verweis auf children; ein Kind mit Einträgen lässt sich nicht löschen
• create_time – TEXT, ISO 8601 in UTC (chronologisch sortierbar), Anzeige in lokaler Zeit
• intensity – INTEGER, 1 (mild) bis 10 (maximal)
• trigger_text – TEXT, optionaler Auslöser, höchstens 200 Zeichen

Auf dem eigenen Server (Server-Modi)

Der Server braucht zwei Tabellen mit denselben Feldern. Auf dem Server der Entwickler heißen sie meltdown_children und meltdown_entries. Für MariaDB oder MySQL legen diese Befehle sie an, zuerst die Kinder, dann die Einträge:

CREATE TABLE meltdown_children (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  name VARCHAR(50) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE meltdown_entries (
  id INT UNSIGNED NOT NULL AUTO_INCREMENT,
  child_id INT UNSIGNED NOT NULL,
  create_time DATETIME NOT NULL,
  intensity TINYINT UNSIGNED NOT NULL,
  trigger_text VARCHAR(200) NULL DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_time (create_time, id),
  KEY idx_child_time (child_id, create_time),
  CONSTRAINT chk_intensity CHECK (intensity BETWEEN 1 AND 10),
  CONSTRAINT fk_child FOREIGN KEY (child_id) REFERENCES meltdown_children (id)
    ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

• name: 1 bis 50 Zeichen, jeder Name nur einmal
• create_time: Zeitpunkt in UTC
• intensity: 1 bis 10
• trigger_text: der Auslöser, ohne Auslöser NULL. In der API heißt das Feld "trigger".
• ON DELETE RESTRICT: Die Datenbank löscht kein Kind, das noch Einträge hat. Die API antwortet dann mit 409.

Welche Aufrufe der Server beantworten muss, steht unter "Aufbau API".

Sicherung & Gerätewechsel

• Cloud-Backup (Google-Konto): nur die lokale Datenbank. Die Einstellungen bleiben außen vor, weil dort API-Key und Service Token stehen.
• Direkter Gerätewechsel: zusätzlich die Einstellungen; die Übertragung läuft Ende-zu-Ende-verschlüsselt zwischen den Geräten.

Den Zertifikats-Ordner für mTLS muss man in beiden Fällen neu auswählen – die Leseberechtigung gilt nur auf dem Gerät, auf dem sie erteilt wurde.

Der Offline-Zwischenspeicher der Server-Modi wird nicht gesichert. Noch nicht übertragene Einträge gehen bei einer Wiederherstellung verloren.

Davon unabhängig gibt es im lokalen Modus das manuelle JSON-Backup (Import bis 16 MB).
"""

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    certSource: CertSource,
    meldungen: SnackbarHostState,
    onZurueck: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(settings.mode) }
    var mtlsUrl by remember { mutableStateOf(settings.mtlsUrl) }
    var mtlsApiKey by remember { mutableStateOf(settings.mtlsApiKey) }
    var cloudflareUrl by remember { mutableStateOf(settings.cloudflareUrl) }
    var cloudflareApiKey by remember { mutableStateOf(settings.cloudflareApiKey) }
    var cfClientId by remember { mutableStateOf(settings.cfAccessClientId) }
    var cfClientSecret by remember { mutableStateOf(settings.cfAccessClientSecret) }
    var certsOk by remember { mutableStateOf(false) }
    var beschaeftigt by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var restoreBestaetigen by remember { mutableStateOf(false) }

    fun zeige(text: String) {
        scope.launch { meldungen.showSnackbar(text) }
    }

    suspend fun pruefeZertifikate(): Boolean = runCatching { certSource.readCredentials() }.isSuccess

    LaunchedEffect(Unit) { certsOk = pruefeZertifikate() }

    /** Ruft mit den aktuellen Einstellungen die Kinder ab – ohne Offline-Hülle. */
    fun verbindungTesten() {
        beschaeftigt = true
        scope.launch {
            val dienst = createConfiguredService(context, settings, certSource, offlineFaehig = false)
            runCatching { dienst.getChildren() }.fold(
                onSuccess = { kinder ->
                    zeige(
                        when (kinder.size) {
                            0 -> "Verbindung steht, noch keine Kinder angelegt"
                            1 -> "Verbindung steht, 1 Kind"
                            else -> "Verbindung steht, ${kinder.size} Kinder"
                        },
                    )
                },
                onFailure = { zeige("Verbindung fehlgeschlagen: ${it.meldung()}") },
            )
            dienst.dispose()
            beschaeftigt = false
        }
    }

    // Ordner-Auswahl für die mTLS-Zertifikate (Storage Access Framework).
    val ordnerWahl = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { certSource.uebernehmeOrdner(uri) }
                .onFailure { zeige("Fehler bei der Ordnerauswahl: ${it.meldung()}") }
            scope.launch {
                certsOk = pruefeZertifikate()
                zeige(if (certsOk) "Zertifikate gefunden" else "Keine Zertifikate gefunden")
            }
        }
    }

    // Backup-Export: Ziel-Datei über den System-Speichern-Dialog wählen.
    val backupSpeichern = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            beschaeftigt = true
            scope.launch {
                runCatching {
                    val lokal = LocalService(context)
                    val (kinder, eintraege) = try { lokal.exportiere() } finally { lokal.dispose() }
                    val json = LocalBackupService.exportJson(kinder, eintraege)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                            ?: error("Datei ließ sich nicht schreiben.")
                    }
                    eintraege.size
                }.fold(
                    onSuccess = { zeige("Backup gespeichert ($it Einträge)") },
                    onFailure = { zeige("Backup fehlgeschlagen: ${it.meldung()}") },
                )
                beschaeftigt = false
            }
        }
    }

    // Backup-Import: Datei wählen, vollständig prüfen, dann Bestand ersetzen.
    val backupOeffnen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            beschaeftigt = true
            scope.launch {
                runCatching {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { LocalBackupService.leseBegrenzt(it) }
                            ?: error("Datei ließ sich nicht lesen.")
                    }
                    val (kinder, eintraege) = LocalBackupService.parseUndValidiere(text)
                    val lokal = LocalService(context)
                    try { lokal.ersetzeAlles(kinder, eintraege) } finally { lokal.dispose() }
                    kinder.size to eintraege.size
                }.fold(
                    onSuccess = { (k, e) -> zeige("Wiederhergestellt: $k Kinder, $e Einträge") },
                    onFailure = { zeige("Wiederherstellung fehlgeschlagen: ${it.meldung()}") },
                )
                beschaeftigt = false
            }
        }
    }


    Scaffold(
        topBar = { MhKopf(titel = "Einstellungen", onZurueck = onZurueck, zurueckText = "Verlauf") },
        snackbarHost = { SnackbarHost(meldungen) },
        containerColor = Mh.farben.bg,
    ) { innenAbstand ->
        val f = Mh.farben
        Column(
            modifier = Modifier
                .padding(innenAbstand)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Mh.rand)
                .padding(bottom = Mh.abstand8),
        ) {
            MhGruppenLabel("Datenquelle", Modifier.padding(top = 0.dp))
            Column(Modifier.selectableGroup()) {
                ModusZeile(
                    gewaehlt = mode == DataSourceMode.MTLS,
                    titel = "Server (mTLS)",
                    untertitel = "Synchronisation per Client-Zertifikat",
                ) { mode = DataSourceMode.MTLS; settings.mode = mode }
                ModusZeile(
                    gewaehlt = mode == DataSourceMode.CLOUDFLARE,
                    titel = "Server (Cloudflare Access)",
                    untertitel = "Zugang per Service Token",
                ) { mode = DataSourceMode.CLOUDFLARE; settings.mode = mode }
                ModusZeile(
                    gewaehlt = mode == DataSourceMode.LOKAL,
                    titel = "Lokal (SQLite)",
                    untertitel = "Einträge bleiben nur auf diesem Gerät",
                ) { mode = DataSourceMode.LOKAL; settings.mode = mode }
            }

            if (mode == DataSourceMode.MTLS) {
                MhGruppenLabel("Server (mTLS)", Modifier.padding(top = Mh.abstand8))
                Column(verticalArrangement = Arrangement.spacedBy(Mh.abstand5)) {
                    UrlFeld(wert = mtlsUrl, onAenderung = {
                        mtlsUrl = it
                        settings.mtlsUrl = it
                    })
                    // Zusätzlich zum Client-Zertifikat: für Server, die beides
                    // prüfen. Leer lassen = nur mTLS.
                    GeheimFeld(
                        wert = mtlsApiKey,
                        hinweis = "Nur nötig, wenn der Server zusätzlich zum Zertifikat einen Key erwartet. " +
                            "Leer lassen für reines mTLS.",
                        onAenderung = {
                            mtlsApiKey = it
                            settings.mtlsApiKey = it
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Mh.abstand5, bottom = Mh.abstand3),
                    verticalAlignment = Alignment.Top,
                ) {
                    MhSymbol(
                        if (certsOk) R.drawable.ic_mh_check else R.drawable.ic_mh_alert,
                        null,
                        Modifier.padding(top = 2.dp),
                        farbe = if (certsOk) f.successFg else f.errorFg,
                    )
                    Spacer(Modifier.width(Mh.abstand3))
                    Column {
                        Text(
                            if (certsOk) "Zertifikate gefunden" else "Keine Zertifikate gefunden",
                            style = MhTypo.body.copy(fontWeight = FontWeight.Medium),
                            color = f.textStrong,
                        )
                        Text(
                            certSource.locationLabel?.let { "Ordner: $it" }
                                ?: "Ordner mit ${CertSource.CERT_FILE_NAME} und ${CertSource.KEY_FILE_NAME} wählen",
                            style = MhTypo.small,
                            color = f.textSecondary,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Mh.abstand2),
                    verticalArrangement = Arrangement.spacedBy(Mh.abstand2),
                ) {
                    MhZweitButton("Zertifikats-Ordner wählen", { ordnerWahl.launch(null) }, symbol = R.drawable.ic_mh_folder)
                    MhTextButton(
                        "Erneut prüfen",
                        {
                            scope.launch {
                                certsOk = pruefeZertifikate()
                                zeige(if (certsOk) "Zertifikate gefunden" else "Keine Zertifikate gefunden")
                            }
                        },
                        symbol = R.drawable.ic_mh_refresh,
                    )
                }
            }

            // Cloudflare Access prüft das Service Token am Rand und reicht die
            // Anfrage erst danach an den Server weiter; der Meltdown-Tracker
            // verlangt dahinter in der Regel zusätzlich seinen eigenen Key.
            if (mode == DataSourceMode.CLOUDFLARE) {
                MhGruppenLabel("Server (Cloudflare Access)", Modifier.padding(top = Mh.abstand8))
                Column(verticalArrangement = Arrangement.spacedBy(Mh.abstand5)) {
                    UrlFeld(wert = cloudflareUrl, onAenderung = {
                        cloudflareUrl = it
                        settings.cloudflareUrl = it
                    })
                    GeheimFeld(
                        wert = cfClientId,
                        titel = "Client-ID",
                        hinweis = "Client-ID des Service Tokens, endet üblicherweise auf „.access“.",
                        onAenderung = {
                            cfClientId = it
                            settings.cfAccessClientId = it
                        },
                    )
                    GeheimFeld(
                        wert = cfClientSecret,
                        titel = "Client-Secret",
                        hinweis = "Für Cloudflare Access beide Teile eintragen. Leer lassen, wenn der Server " +
                            "nur den API-Key prüft. Service Tokens laufen ab, standardmäßig nach einem Jahr.",
                        onAenderung = {
                            cfClientSecret = it
                            settings.cfAccessClientSecret = it
                        },
                    )
                    GeheimFeld(
                        wert = cloudflareApiKey,
                        hinweis = "API-Key des Meltdown-Trackers dieser Familie, falls der Server ihn hinter " +
                            "Cloudflare zusätzlich verlangt.",
                        onAenderung = {
                            cloudflareApiKey = it
                            settings.cloudflareApiKey = it
                        },
                    )
                }
            }

            if (mode != DataSourceMode.LOKAL) {
                Spacer(Modifier.height(Mh.abstand5))
                MhZweitButton(
                    if (beschaeftigt) "Bitte warten …" else "Verbindung testen",
                    ::verbindungTesten,
                    enabled = !beschaeftigt,
                    symbol = R.drawable.ic_mh_cloud,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (mode == DataSourceMode.LOKAL) {
                MhGruppenLabel("Backup", Modifier.padding(top = Mh.abstand8))
                Column(verticalArrangement = Arrangement.spacedBy(Mh.abstand2)) {
                    MhZweitButton(
                        if (beschaeftigt) "Bitte warten …" else "Backup speichern",
                        { backupSpeichern.launch(LocalBackupService.dateiname()) },
                        enabled = !beschaeftigt,
                        symbol = R.drawable.ic_mh_save,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MhZweitButton(
                        "Backup wiederherstellen",
                        { restoreBestaetigen = true },
                        enabled = !beschaeftigt,
                        symbol = R.drawable.ic_mh_undo,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    "Im Dateidialog z. B. Google Drive als Ziel wählen.",
                    style = MhTypo.small,
                    color = f.textSecondary,
                    modifier = Modifier.padding(top = Mh.abstand2),
                )
            }

            MhGruppenLabel("Erklärung", Modifier.padding(top = Mh.abstand8))
            MhListenZeile(
                "Aufbau API",
                symbol = R.drawable.ic_mh_cloud,
                pfeil = true,
                onClick = { infoDialog = "Aufbau API" to API_INFO_TEXT.trim() },
            )
            MhTrennlinie()
            MhListenZeile(
                "Aufbau Datenbank",
                symbol = R.drawable.ic_mh_file,
                pfeil = true,
                onClick = { infoDialog = "Aufbau Datenbank" to DB_INFO_TEXT.trim() },
            )
            Text(
                "Version ${appVersion(context)}",
                style = MhTypo.small,
                color = f.textTertiary,
                modifier = Modifier.padding(top = Mh.abstand6),
            )
        }
    }

    infoDialog?.let { (titel, text) -> InfoDialog(titel = titel, text = text, onSchliessen = { infoDialog = null }) }

    if (restoreBestaetigen) {
        FrageDialog(
            titel = "Backup wiederherstellen?",
            text = "Alle lokal gespeicherten Kinder und Einträge werden durch den Inhalt des Backups " +
                "ersetzt. Das lässt sich nicht rückgängig machen.",
            aktion = "Backup auswählen",
            onAbbrechen = { restoreBestaetigen = false },
            onBestaetigen = {
                restoreBestaetigen = false
                backupOeffnen.launch(arrayOf("application/json"))
            },
        )
    }
}

private fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

/** Auswahlzeile mit Optionsfeld: Titel, Nebentext, ganze Zeile tippbar. */
@Composable
private fun ModusZeile(gewaehlt: Boolean, titel: String, untertitel: String, onWahl: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onWahl)
            .padding(vertical = Mh.abstand2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = gewaehlt,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = Mh.farben.primary,
                unselectedColor = Mh.farben.borderStrong,
            ),
        )
        Spacer(Modifier.width(Mh.abstand3))
        Column {
            Text(titel, style = MhTypo.body.copy(fontWeight = FontWeight.Medium), color = Mh.farben.textStrong)
            Text(untertitel, style = MhTypo.small, color = Mh.farben.textSecondary)
        }
    }
}

/** Verdecktes Eingabefeld (API-Key, Token) mit Auge zum Aufdecken. */
@Composable
private fun GeheimFeld(
    wert: String,
    hinweis: String,
    onAenderung: (String) -> Unit,
    titel: String = "API-Key",
) {
    var sichtbar by remember { mutableStateOf(false) }
    MhFeld(titel, zusatz = if (titel == "API-Key") "optional" else null, hinweis = hinweis) {
        OutlinedTextField(
            value = wert,
            onValueChange = onAenderung,
            textStyle = MhTypo.body,
            shape = MhFeldForm,
            colors = mhFeldFarben(),
            singleLine = true,
            visualTransformation = if (sichtbar) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            trailingIcon = {
                MhSymbolButton(
                    if (sichtbar) R.drawable.ic_mh_eye_off else R.drawable.ic_mh_eye,
                    if (sichtbar) "Verbergen" else "Anzeigen",
                    { sichtbar = !sichtbar },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun UrlFeld(wert: String, onAenderung: (String) -> Unit) {
    MhFeld("API-URL", hinweis = "Ordner des Meltdown-Trackers; „api.php“ ergänzt die App.") {
        OutlinedTextField(
            value = wert,
            onValueChange = onAenderung,
            textStyle = MhTypo.body,
            shape = MhFeldForm,
            colors = mhFeldFarben(),
            placeholder = { Text("https://server.example/meltdown-tracker/", style = MhTypo.body) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
