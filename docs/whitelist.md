# Whitelist für alle Server

Eine eigene Whitelist in der gemeinsamen Datenbank. Sie gilt für alle Server, die diese Datenbank nutzen, und füllt die
Whitelist jedes Servers. An und aus schaltet sie jeder Server für sich. `/whitelist` ist dann unser Befehl; ist die Funktion aus, ist es der von Minecraft.

## Einschalten

1. Jedem Server in `plugins/CyberEnte-Core/config.json` einen eigenen Namen geben (`network.server.name`), auch ohne Netzwerk.
2. `/core features enable whitelist` (Permission `cyberente.features`) auf jedem Server, dann neu starten. Jeder Server bringt dabei die
   Spieler seiner Whitelist einmal mit. Ob sie an ist, bleibt noch, wie es war.
3. `/whitelist on` auf jedem Server, auf dem sie gelten soll.

```json
"whitelist": { "enabled": false }
```

| Schlüssel | Standard | Wirkung |
|---|---|---|
| `enabled` | `false` | Die Funktion. Aus heißt: `/whitelist` von Minecraft, keine Prüfung, keine Tabellen |

Geteilt wird die Liste mit allen Servern, die `whitelist` in derselben Gruppe von `network.server.sync` haben, Standard ist das bei allen
([Daten teilen](network.md#daten-teilen)). Ohne die Gruppe hat der Server seine eigene Liste. Das frühere `shared: false` wird dabei von selbst übernommen.

## Befehle

Alle brauchen `cyberente.whitelist` (OP) und gehen auch in der Konsole.

| Befehl | Wirkung |
|---|---|
| `/whitelist`, `/whitelist list` | Wer darauf steht, seit wann und von wem. Ein Klick auf einen Namen entfernt ihn |
| `/whitelist add <spieler>` | Fügt jemanden hinzu, auch wenn er noch nie da war |
| `/whitelist remove <spieler>` | Entfernt ihn |
| `/whitelist on`, `off` | Schaltet sie auf diesem Server an und aus. Die anderen bleiben, wie sie sind |
| `/whitelist reload` | Liest die Datenbank sofort neu, sonst alle 5 Sekunden |

- **Java:** Der Name wird bei Mojang nachgeschlagen.
- **Bedrock:** Der Name beginnt mit dem Zeichen von Floodgate, meist einem Punkt: `.Name`. Der Server braucht dafür Floodgate, sonst findet
  er nur Spieler, die schon einmal da waren. Wer sein Konto mit Java verknüpft hat, steht mit dem Java-Namen darauf.

## Gut zu wissen

- Es zählt die UUID. Ein neuer Name ändert nichts und wird beim nächsten Beitritt übernommen.
- OPs kommen immer herein.
- Antwortet die Datenbank nicht, kommen nur OPs herein, auch wenn die Liste gerade aus ist. Wer schon spielt, bleibt.
- Stoppt Core, während der Server weiterläuft, zum Beispiel nach einem Fehler beim Start, schaltet es die Whitelist des Servers an;
  darauf stehen die Spieler vom letzten Stand. Läuft Core wieder, gilt der Zustand aus der Datenbank.
- Ist `config.json` kaputt, gelten die Standardwerte, und die Whitelist ist aus.
- **Je Server an und aus** (seit Core 7.4.0): Vorher galt ein Schalter für alle. Der gilt weiter, bis jemand auf einem Server `/whitelist on` oder `off` eingibt, auch für neue Server.
- Wer entfernt wird, muss innerhalb von etwa fünf Sekunden gehen, auf allen Servern, auf denen sie an ist. Wer beim Einschalten spielt und nie darauf stand, darf
  bleiben, bis er geht.
- **Die Datenbank führt:** Core gleicht die Whitelist des Servers (`whitelist.json`, an und aus) damit ab. Was `/minecraft:whitelist` oder
  ein anderes Plugin dort ändert, ist nach etwa fünf Sekunden wieder weg.
- **Übernahme:** Beim ersten Start mit der Funktion fügt jeder Server seine Whitelist einmal hinzu. Danach nie wieder, und wer entfernt
  wurde, kommt dadurch nicht zurück.

## Tabellen

Für andere Programme, zum Beispiel eine Webseite. Änderungen wirken beim nächsten Beitritt, bei Spielern auf dem Server nach etwa fünf
Sekunden. Zeiten sind UTC aus der Uhr der Datenbank, UUIDs klein geschrieben mit Bindestrichen, bei Bedrock die von Floodgate.
Nichts löschen: Entfernte Zeilen bleiben mit `active = FALSE`, sonst könnte eine Übernahme den Spieler zurückholen.

**`whitelist_switches`**: eine Zeile je Server, sobald dort einmal geschaltet wurde. Gibt es keine, gilt `whitelist_lists.enabled`.

| Spalte | Inhalt |
|---|---|
| `server` | Name des Servers (`network.server.name`) |
| `enabled` | an oder aus |
| `changed`, `changedByUuid`, `changedByName` | wann und von wem geschaltet; ohne UUID die Konsole |

**`whitelist_lists`**: der frühere gemeinsame Schalter, eine Zeile je Liste. Core liest ihn nur noch.

| Spalte | Inhalt |
|---|---|
| `name` | `*` = alle Server, sonst der Name des Servers |
| `enabled` | an oder aus |
| `changed`, `changedByUuid`, `changedByName` | wann und von wem geschaltet; ohne UUID die Konsole |

**`whitelist_entries`**: eine Zeile je Liste und Spieler.

| Spalte | Inhalt |
|---|---|
| `listName`, `playerUuid` | zusammen eindeutig |
| `name` | der letzte bekannte Name, nur zum Anzeigen |
| `active` | ob er darauf steht |
| `source` | `COMMAND`, `MINECRAFT` (Übernahme) oder ein eigenes Wort bis 16 Zeichen, zum Beispiel `WEBSITE` |
| `added`, `addedByUuid`, `addedByName` | wann und von wem hinzugefügt; bei einer Übernahme der Name des Servers |
| `removed`, `removedByUuid`, `removedByName` | wann und von wem entfernt, sonst leer |

**`whitelist_imports`**: welcher Server (`server`) seine Whitelist von Minecraft wann (`imported`) zu welcher Liste (`listName`) gebracht hat. Nur
Core schreibt hier.

Auf einem Server an- und ausschalten:

```sql
INSERT INTO whitelist_switches (server, enabled, changed, changedByUuid, changedByName)
VALUES (:server, :enabled, UTC_TIMESTAMP(3), :byUuid, :byName)
ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), changed = VALUES(changed),
  changedByUuid = VALUES(changedByUuid), changedByName = VALUES(changedByName);
```

Ist sie an?

```sql
SELECT COALESCE((SELECT enabled FROM whitelist_switches WHERE server = :server),
  (SELECT enabled FROM whitelist_lists WHERE name = '*'));
```

`NULL` heißt: noch nie geschaltet, dann entscheidet die Whitelist von Minecraft dieses Servers.

Hinzufügen und entfernen:

```sql
INSERT INTO whitelist_entries (listName, playerUuid, name, active, source, added, addedByUuid, addedByName)
VALUES ('*', :uuid, :name, TRUE, 'WEBSITE', UTC_TIMESTAMP(3), :byUuid, :byName)
ON DUPLICATE KEY UPDATE name = VALUES(name), active = TRUE, source = VALUES(source), added = VALUES(added),
  addedByUuid = VALUES(addedByUuid), addedByName = VALUES(addedByName),
  removed = NULL, removedByUuid = NULL, removedByName = NULL;

UPDATE whitelist_entries SET active = FALSE, removed = UTC_TIMESTAMP(3), removedByUuid = :byUuid, removedByName = :byName
WHERE listName = '*' AND playerUuid = :uuid AND active = TRUE;
```
