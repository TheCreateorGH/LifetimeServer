# Plan: Paper 26.3 Subplugin – Spieler-Informationen

Eine vollständige Übersicht aller Daten, die per Befehl über einen Spieler ausgelesen werden können.

## 1. Identität & Verbindung

* [ ] **Name & DisplayName:** Echter Minecraft-Name sowie ggf. Nickname/Prefixe aus dem Chat.
* [ ] **UUID:** Eindeutige Kennung des Accounts.
* [ ] **Online-Status:** Online oder Offline (bei Offline-Spielern sind nur noch gespeicherte Daten verfügbar).
* [ ] **IP-Adresse & Port:** Aktuelle Verbindung *(Achtung: nur für Admins/Mods mit entsprechender Permission anzeigen!)*.
* [ ] **Ping:** aktuelle Latenz in Millisekunden.
* [ ] **Client-Infos:** Verwendete Sprache/Locale (z. B. `de_de`), Client-Brand (z. B. Vanilla, Fabric, Lunar, Badlion) und Protokollversion.

## 2. Position & Umgebung

* [ ] **Welt & Dimension:** Name der aktuellen Welt (Overworld, Nether, End, Custom-Welt).
* [ ] **Koordinaten:** Exakte Position (`X`, `Y`, `Z`) und Blickrichtung (`Yaw`, `Pitch`).
* [ ] **Biom:** Aktuelles Biom an der Position des Spielers.
* [ ] **Respawn-Punkt:** Koordinaten des gesetzten Betts oder Seelenankers.
* [ ] **Umgebung:** Block direkt unter dem Spieler, aktuelles Lichtlevel, Wetter an seiner Position.

## 3. Status & Vitalwerte

* [ ] **Gesundheit:** Aktuelle Herzen / maximale Herzen.
* [ ] **Hunger & Sättigung:** Food-Level, Saturation und Exhaustion.
* [ ] **XP:** Aktuelles Level und Fortschrittsbalken (`0.0` bis `1.0`).
* [ ] **Zustände:** Spielmodus (`Survival`, `Creative`, `Spectator`, etc.), Luft unter Wasser, Feuer-Ticks (brennt der Spieler?), Falldistanz.
* [ ] **Bewegung (Basis):** Fliegt, schwimmt, schleicht, sprintet oder reitet der Spieler gerade?
* [ ] **Aktive Effekte:** Liste aller aktiven Trankeffekte inkl. Stärke und Restdauer.

## 4. Inventar & Ausrüstung

* [ ] **Hände:** Item in der Haupthand und Nebenhand (inkl. Verzauberungen/Metadaten).
* [ ] **Rüstung:** Helm, Brustplatte, Hose, Schuhe.
* [ ] **Enderchest:** Inhalt der Endertruhe (bzw. Anzahl belegter Slots).
* [ ] **Aktives GUI:** Welches Inventar/Menü der Spieler gerade offen hat (z. B. Kiste, Werkbank, Amboss).

## 5. Historie & Statistiken

* [ ] **Zeitstempel:** Erster Join (`firstPlayed`), letzter Login/Logout (`lastSeen`).
* [ ] **Spielzeit:** Gesamte Spielzeit auf dem Server (über `Statistic.PLAY_ONE_MINUTE`).
* [ ] **Kampf & Überleben:** Anzahl der Tode, Spieler-Kills, Mob-Kills.
* [ ] **Aktivität:** Abgebaute/platzierte Blöcke, zurückgelegte Distanz (zu Fuß, Boot, Elytra).

## 6. Berechtigungen & Moderation

* [ ] **OP-Status:** Ob der Spieler Operator ist.
* [ ] **Whitelist & Bann:** Ob er auf der Whitelist steht oder aktuell/früher gebannt wurde.
* [ ] **Sichtbarkeit:** Ob der Spieler durch ein Vanish-Plugin oder den Spectator-Modus versteckt ist.

## 7. Bewegung: WASD-Input vs. externer Schub

> **Hinweis:** In der Bukkit/Paper-API sollte dies über Events und Vektoren getrennt werden, da `PlayerMoveEvent` bei *jeder* Positionsänderung feuert.

* [ ] **Aktiver Input vs. externer Schub:** Unterscheiden, ob der Spieler selbst steuert (WASD/Springen) oder passiv bewegt wird (Wasserströmung, Bubble-Column, Piston, Knockback, Fahrzeug/Mount).
* [ ] **WASD / Steuerungs-Zustand:** Über `PlayerInputEvent` / `Input` auslesen, welche Richtungstasten (`forward`, `backward`, `left`, `right`, `jump`, `sneak`, `sprint`) aktuell gedrückt sind.
* [ ] **Bewegungsvektor & Geschwindigkeit (`Vector`):** Aktuelle Velocity (`player.getVelocity()`) sowie horizontale und vertikale Geschwindigkeit in Blöcken/Sekunde.
* [ ] **Letzte eigene Bewegung:** Zeitstempel der letzten *aktiven* Positionsänderung (hilfreich für AFK- oder Anti-Cheat-Checks).
* [ ] **Wasser- & Strömungseinfluss:** Prüfen, ob der Spieler in Wasser/Lava steht, in einer Strömung treibt oder durch einen Stoß/Knockback beschleunigt wird.

## 8. Aktuelle Session

> **Hinweis:** Die Daten für die aktuelle Session müssen beim `PlayerJoinEvent` im Speicher (z. B. `Map<UUID, Long>`) abgelegt werden.

* [ ] **Session-Startzeit:** Genaue Uhrzeit / Timestamp des aktuellen Logins.
* [ ] **Aktuelle Session-Dauer:** Laufende Zeit seit dem Login (z. B. `1h 24m 10s`), live berechnet beim Ausführen des Befehls.
* [ ] **AFK / Inaktivitätszeit in dieser Session:** Zeit seit der letzten aktiven Eingabe oder Bewegung während der laufenden Session.
* [ ] **Session-Zähler / Historie heute:** Wie oft der Spieler heute oder in dieser Server-Laufzeit schon gejoint ist.

## 9. Netzwerk & Anti-Cheat / Client-Verhalten

* [ ] **TPS-Gefühl / Packet-Rate:** Wie viele Packets der Spieler pro Sekunde sendet (hilfreich gegen Spam/Lags/Crashing-Versuche).
* [ ] **Reach / Klick-Verhalten (CPS):** Durchschnittliche Klicks pro Sekunde (Links- und Rechtsklick) über einen kurzen Zeitraum.
* [ ] **Client-Brands & Mods:** Bekannte Plugin-Channels (`getListeningPluginChannels()`), die auf bestimmte Mods (z. B. Voice Chat, LabyMod, Replay Mod) hinweisen.
* [ ] **Chunk-Ladestatus:** Anzahl geladener Chunks rund um den Spieler sowie persönliche View-/Simulation-Distance.

## 10. Interaktion & Welt-Aktionen

* [ ] **Letzte Interaktionen:** Letzter abgebauter Block, letzter platzierter Block, letzter benutzter Gegenstand (inkl. Zeitstempel).
* [ ] **Letzter Schaden:** Von wem oder was der Spieler zuletzt Schaden bekommen hat (Spieler, Mob, Fallschaden, Lava) und wie viel.
* [ ] **Letzte Chat-Nachricht / letzter Befehl:** *(Nur mit Admin-Permission)* die letzten Eingaben des Spielers.
* [ ] **Aktueller Fokus (`getTargetEntity` / `getTargetBlock`):** Auf welchen Block oder welches Entity der Spieler gerade genau schaut (inkl. Entfernung).

## 11. Economy, Plugins & Progression (Soft-Dependencies)

* [ ] **Vault / Economy:** Aktueller Kontostand.
* [ ] **LuckPerms / Permissions:** Primäre Gruppe, alle zugewiesenen Gruppen, temporäre Ränge und aktive Prefixe/Suffixe.
* [ ] **PlaceholderAPI:** Beliebige Custom-Placeholders direkt mit anzeigen.
* [ ] **Claims / Grundstücke:** Ob der Spieler gerade in einem fremden oder eigenen Claim steht (z. B. WorldGuard, GriefPrevention).

## 12. Technische Ausgabe & Komfort-Features

* [ ] **Live-Monitor-Modus (`/pinfo <spieler> --watch`):** Wichtigste Werte (Position, Speed, WASD-Input, Ping, HP) live in der Actionbar oder BossBar aktualisieren.
* [ ] **Export / Snapshot:** Alle aktuellen Informationen auf Knopfdruck als JSON- oder Text-Paste (oder über einen Discord-Webhook) exportieren.
* [ ] **Offline-Fallback:** Klar getrennte Ansicht für Offline-Spieler mit gespeicherten Daten (letzte Position, IP-Historie, Spielzeit, Bans).