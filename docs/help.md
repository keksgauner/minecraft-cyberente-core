# ❓ Hilfe für Spieler

Dieselben Texte wie `/cyberente help <thema>` im Spiel (`src/main/resources/storage/help.json`). Bei den Updates steht hier mehr. Themen und Zeilen fehlen
dort, solange Geld, Bank, Geld als Item, Netzwerk, Party, Whitelist oder das Aussehen der Namen aus sind.


## 🔌 Funktionen schalten – `/cyberente help core` (oder `schalter`)

**So geht es**

- `/core features` öffnet die Schalter von Core.
- Genauso `/cyberente features` und `/space features`. Oben im Fenster wechselst du zwischen den Plugins.
- Ein Klick schaltet um. Der Hinweis am Knopf sagt, was die Funktion tut und ob sie einen Neustart braucht.

**Ohne Fenster**

- An: `/core features enable <funktion>`
- Aus: `/core features disable <funktion>`
- Versionen: `/core version`

## ⚙️ Einstellungen – `/cyberente help settings` (oder `einstellungen`)

**So geht es**

- `/settings` zeigt alles, was du für dich einstellen kannst.
- Es gilt auf allen Servern.

**Art der Menüs**

- Direkt wählen: `/settings menu <dialog|chest|chat>`
- **Formular**, **Inventar** oder **Chat** (nur Java).
- Mit unserer Java-Mod: eigenes Fenster, zurück dahin mit `/settings menu mod`.
- **Einzelne Bereiche**: zum Beispiel nur Party und Freunde als Inventar.
- Menüs mit Eingabefeldern sind immer Formular oder Fenster der Mod.

**Dein Name**

- Fertige Farben und Verläufe, oder ein eigener Stil mit Tags wie `<gradient:#00e5ff:#69f0ae><bold>`.
- Zu sehen im Chat, in der Spielerliste und in Meldungen. Mit unserer Java-Mod auch über dem Kopf.
- Für alle anderen wählst du dort eine einfache Farbe: **Farbe über deinem Kopf**.
- **Party am Namen zeigen** schaltet das Zeichen deiner Party an und aus.

Die Art der Menüs gilt auf diesem Server, mit `settings` in einer Gruppe von `network.server.sync` auf allen der Gruppe.

## 💰 Geld – `/cyberente help coins` (oder `geld`)

**Die wichtigsten Befehle**

- `/coins`: dein Geld
- `/pay <spieler> <betrag>`: Geld geben, auch wenn er offline ist
- `/coins history`: woher es kam und wohin es ging. Ein Klick zeigt mehr.
- `/coins top`: die Reichsten

**Geld bekommen**

- Zum Start, jeden Tag beim Betreten und für aktive Spielzeit.
- Kurz geschrieben: 1,5k sind 1.500, 2M sind 2.000.000.

**Bank**

- `/bank` oder ein Klick auf die Bank-Figur.
- Jeder Server hat eigenes Geld: auf dem einen einzahlen, auf dem anderen abheben.

**Geld als Item**

- `/coins withdraw` macht aus Geld ein Item, zum Weitergeben oder Aufheben.
- Rechtsklick zahlt es wieder ein, aber nur einmal. Kopien sind nichts wert.

Jeder Spielmodus hat eine eigene Tasche, die Bank ist für alle dieselbe. Münzen gelten nur in dem Modus, aus dem sie sind.

## 🌐 Server wechseln – `/cyberente help server` (oder `netzwerk`)

**So geht es**

- `/server` zeigt alle Server. Ein Klick bringt dich hin.
- `/server tp <name>`: direkt wechseln
- `/server list`: wer spielt wo

**Gut zu wissen**

- Den Chat lesen alle Server.
- Inventar, Homes und Welten hat jeder Server für sich.

## 🎉 Party – `/cyberente help party`

**Die wichtigsten Befehle**

- `/party` öffnet das Menü, kurz `/p`.
- `/party invite <spieler>`: einladen, auch von einem anderen Server. Bis zu 8 Spieler.
- `/party accept` oder `/party deny`: antworten, 60 Sekunden lang
- `/pc <text>`: nur an die Party schreiben
- `/party leave`: gehen

**Zusammen spielen**

- `/party list`: wer ist dabei und wo
- Wechselt der Leiter den Server, kommen alle mit. `/party follow` schaltet das für dich um.
- Ihr könnt euch nicht verletzen, außer es ist eingeschaltet.
- Wer 30 Minuten offline ist, ist nicht mehr dabei.

**Für Leiter**

- `/party promote <spieler>`: zum Co-Leiter machen
- `/party transfer <spieler>`: Leitung abgeben
- `/party kick <spieler>`: hinauswerfen
- `/party settings`: einstellen
- Co-Leiter dürfen einladen, hinauswerfen und einstellen.

## 🧍 NPCs (nur OPs) – `/cyberente help npc` (oder `npcs`)

**Aufstellen**

- `/npc create server <name>`: wechselt den Server
- `/npc create bank`: öffnet die Bank
- `/npc create command <befehl>`: führt einen Befehl aus, mit den Rechten dessen, der klickt
- `/npc create command admin <befehl>`: Die Konsole führt ihn aus. `{player}` ist der Name des Spielers.

**Ändern**

- Sieh den NPC dabei an.
- `/npc set <art> [ziel]`: neue Aufgabe
- `/npc name <text>`: Name
- `/npc skin <aussehen>`: Aussehen
- Ohne Text oder mit `default` ist er wieder wie üblich.

**Finden und entfernen**

- `/npc list`: alle, ein Klick bringt dich hin
- `/npc remove`: entfernt den, den du ansiehst. Sonst den nächsten, den du in 30 Sekunden rechts anklickst.

## 📋 Whitelist (nur OPs) – `/cyberente help whitelist`

**Die wichtigsten Befehle**

- `/whitelist`: wer darf auf den Server. Ein Klick auf einen Namen entfernt ihn.
- `/whitelist add <spieler>` und `/whitelist remove <spieler>`: auch für Spieler, die noch nie hier waren
- `/whitelist on` und `/whitelist off`: auf diesem Server an und aus

**Gut zu wissen**

- Sie gilt für alle verbundenen Server, außer einer hat seine eigene.
- Namen von Bedrock beginnen mit einem Punkt.
- Wer entfernt wird, muss sofort gehen. OPs kommen immer herein.
- `/whitelist reload` liest sie sofort neu, sonst alle 5 Sekunden.

## 🔄 Updates und Neustart (nur OPs) – `/cyberente help update` (oder `updates`)

**Die wichtigsten Befehle**

- `/update`: was es zu tun gibt
- `/update check`: jetzt prüfen
- `/update install <ziel|all>`: installieren
- `/cyberente restart`: Neustart mit Countdown, danach ist das Neue aktiv
- `/update enable`: den Updater einschalten

**Mehr ansehen**

- `/update list`: alle Einträge. Ein Klick zeigt Quelle, Zustand, Backups und Schalter.
- `/update info <eintrag>`: dasselbe für einen Eintrag
- `/update help`: alle Befehle, die du benutzen darfst
- OPs bekommen beim Beitritt einen Hinweis, wenn es etwas gibt.

**Was wird geprüft**

- Beim Start und alle 8 Stunden, einstellbar in `updater.json`.
- CyberEnte, Core, Space, Resource-Pack und die Plugins aus `updater.json`.
- Installiert wird nur mit passender Prüfsumme.

**Schalter je Eintrag**

- `/update autoupdate <eintrag|all> on|off`: von selbst installieren (Standard: an)
- `/update majorupdates <eintrag|all> on|off`: auch neue Hauptversionen (üblich: an)
- `/update prereleases <eintrag|all> <arten>`: Vorabversionen wie `beta,rc`, sonst `none`
- `/update installmissing <plugin|all> on|off`: fehlende Plugins holen
- `/update notify <eintrag|all> off`: gar nicht mehr beachten

**Neustart**

- `/cyberente restart [sekunden|now|cancel]`: üblich sind 30 Sekunden
- `/update autorestart empty on|off`: von selbst, wenn eine Minute niemand da war
- `/update autorestart countdown on|off`: von selbst mit 3 Minuten Countdown
- Beides ist zuerst aus.

**Server-Software**

- `/update server`: neuester Build von Paper oder Folia
- `/update server install`: installiert ihn
- `/update server install <version>`: neue Minecraft-Version, erst nach einem Hinweis und `confirm`
- Vorher ein Backup machen!

**Backups und Resource-Pack**

- Alte Dateien liegen 7 Tage in `plugins/CyberEnte-Core/backup`, die jüngste bleibt immer.
- Java bekommt ein neues Resource-Pack beim nächsten Beitritt, Bedrock nach einem Neustart.

### Im Einzelnen

- Bei einer Neuinstallation ist der Updater an, auf bestehenden Servern bleibt die Einstellung. Einschalten mit `/update enable` (gilt sofort und wird in
  `updater.json` gespeichert) oder `enabled` in `updater.json` auf `true` setzen und neu starten.
- Beim Start und danach alle 8 Stunden (`checkOnStart` und `checkIntervalMinutes` in `updater.json`, 0 = nicht regelmäßig)
  prüft das Plugin, ob es neue Versionen gibt: CyberEnte mit Core und Space (GitHub), weitere Plugins aus `updater.json` (Modrinth/GitHub/direkter Link) und das Resource Pack. OPs bekommen
  beim Join einen Hinweis – nur die Einträge mit Update, je eine Zeile.
- `/update` öffnet ein Menü mit dem, was es seit der letzten Prüfung zu tun gibt, `/update list` mit allen Einträgen. Ein Klick auf
  einen Eintrag zeigt Quelle, Zustand, Backups und Schalter, dort installierst du auch das Update. Wie das Menü aussieht, wählst du
  in `/settings`, die Konsole bekommt Text. `/update help` listet alle Update-Befehle, die du benutzen darfst.
- `/update check` prüft jetzt, installiert danach wie die automatische Prüfung alles mit
  `autoUpdate: true` und schreibt in den Chat, was noch offen ist; automatisch Installiertes steht in einer
  Zeile (Details im Hover).
- `/update info <eintrag>` zeigt für einen Eintrag alle Schalter, die Quelle, installierte und verfügbare
  Version der letzten Prüfung und die Backups. Mit Schalter-Recht schaltest du die Schalter dort um.
- Installiert wird mit `/update install <ziel|all>` und nur mit Prüfsumme. Automatisch
  Einträge mit `autoUpdate: true` (Standard an; `/update autoupdate <eintrag|all> on|off`).
  Vorabversionen nur mit den gewählten Arten in `preReleases` (Standard keine;
  `/update prereleases <eintrag|all> beta,rc` bzw. `none`; Arten `alpha`, `beta`, `rc`, `snapshot`, `any`). Auch eine neue Hauptversion wird installiert, außer
  mit `majorUpdates: false` (`/update majorupdates <eintrag|all> on|off`), dann nur gemeldet.
  `/update notify <eintrag|all> off` = Eintrag gar nicht mehr beachten.
- Plugins landen in `plugins/update/` und werden beim nächsten Neustart aktiv; die alte Jar liegt dann in
  `plugins/CyberEnte-Core/backup/`. Backups älter als `backupRetentionDays` (Standard 7, 0 = nie) löscht der Updater,
  das jüngste je Datei bleibt.
- Fehlt ein Plugin mit `installMissing: true` (Standard bei CyberEnte, Space, Geyser, Floodgate, ViaVersion und ViaBackwards;
  `/update installmissing <plugin|all> on|off`), installiert der Updater es nach denselben Regeln direkt in
  `plugins/`; die Liste zeigt es als „nicht installiert“.
- Resource Pack: Java-Spieler bekommen das neue Pack beim nächsten Join, die Bedrock-Dateien liegen bei
  Geyser und brauchen einen Neustart. Lehnt jemand es ab oder lädt es auch
  beim zweiten Versuch nicht, steht im Chat ein Link dazu.
- Server-Software (Paper/Folia, Recht `cyberente.update.server`), nur per Befehl: `/update server` zeigt den
  neuesten Build der laufenden Minecraft-Version und neuere Versionen. `/update server install` installiert
  den neuesten Build der laufenden Version, `/update server install <version>` wechselt nach einem Hinweis
  (Welten, Plugins, Backup) und `confirm` auf eine neue Minecraft-Version. Die Server-Jar wird unter ihrem Namen
  ersetzt (die alte liegt in `plugins/CyberEnte-Core/backup/`) und wirkt erst nach dem Neustart. Nur stabile Builds, außer
  `server.preReleases` erlaubt beta/alpha (`/update prereleases server beta`).
- Bis zum Neustart erinnert dich ein Hinweis beim Join. `/cyberente restart [sekunden|now|cancel]` beendet
  den Server mit Countdown (Standard 30 Sekunden), mit `now` sofort; das Panel startet ihn danach neu.
- Automatischer Neustart nach automatischen Installationen (Standard aus): `/update autorestart empty on|off`
  = Neustart, wenn eine Minute niemand online war; `/update autorestart countdown on|off` = Neustart mit
  angekündigtem Countdown (3 Minuten), wenn Spieler online sind. Beide an: leer nach der Minute, sonst Countdown. Nie während einer Installation oder Welt-Aktion; `/cyberente restart cancel` bricht ab.
