# Ideen für das PvP-System

## Hohe Priorität

### PvP-Anfragen statt sofortiger Aktivierung

Mit `/pvp request <spieler>` kann ein Spieler gezielt eine PvP-Anfrage senden. Der andere Spieler nimmt sie mit `/pvp accept` an oder lehnt sie mit `/pvp deny` ab. Dadurch muss niemand den globalen PvP-Schalter aktivieren, bevor ein Duell wirklich geplant ist.

### Schutz vor sofortigem Umschalten im Kampf

Nach erlittenem oder verursachtem PvP-Schaden sollte ein Spieler für einige Sekunden im Kampf markiert werden. Während dieser Zeit kann PvP nicht deaktiviert werden. Das verhindert, dass jemand nach einem Angriff sofort `/pvp off` verwendet.

### PvP-Status des Gegners anzeigen

Mit `/pvp status <spieler>` kann man sehen, ob ein anderer Spieler PvP aktiviert hat. Die Anzeige sollte nur den Status zeigen und keine privaten Informationen verraten.

### Klare Regel für beide Spieler

Die Meldung bei blockiertem Schaden sollte auch den Status erklären:

> PvP ist nur möglich, wenn beide Spieler zugestimmt haben. Du hast PvP aktiviert, aber dein Gegner noch nicht.

So weiß der Angreifer sofort, warum der Treffer nicht funktioniert hat.

## Mittlere Priorität

### Temporäres PvP

Mit `/pvp on 10m` könnte PvP nur für eine bestimmte Zeit aktiviert werden. Danach wird es automatisch deaktiviert. Das ist praktisch für kurze Duelle oder Events.

### PvP-Arenen und sichere Bereiche

Eine Whitelist für Welten oder Regionen könnte festlegen, wo persönliches PvP überhaupt möglich ist. In der Lobby, am Spawn oder in geschützten Regionen bleibt PvP immer deaktiviert.

### Duell-System

Ein eigener Befehl wie `/duel <spieler>` könnte eine faire 1-gegen-1-Anfrage erstellen. Das System könnte zusätzlich Startpositionen, Countdown, Zeitlimit und Belohnungen unterstützen.

### Admin-Protokoll

Admin-Änderungen an Spielerstatus könnten in einer separaten Logdatei gespeichert werden:

- Zeitpunkt
- Admin
- betroffener Spieler
- alter Status
- neuer Status

### Offline-Spieler verwalten

Die Admin-Funktion könnte gespeicherte Spieler anhand ihres Namens oder ihrer UUID verwalten, auch wenn sie gerade offline sind. Beim nächsten Join wird der gesetzte Status angezeigt.

## Niedrige Priorität

### Bestätigungsabfrage für PvP

Optional könnte `/pvp on` eine kurze Bestätigung verlangen:

> Du stimmst zu, von anderen Spielern angegriffen werden zu können. Mit `/pvp on confirm` bestätigst du.

Das verhindert versehentliches Aktivieren.

### Cooldown gegen häufiges Umschalten

Ein kleiner Cooldown, zum Beispiel 30 Sekunden, verhindert ständiges An- und Ausschalten. Der Cooldown sollte nicht gelten, wenn ein Admin den Status ändert.

### Eigene Nachrichten pro Servermodus

Die persönlichen PvP-Nachrichten könnten an den globalen Schutzmodus angepasst werden. Wenn der Server-PvP-Schutz aktiv ist, sollte der Spieler sehen, dass sein persönlicher Status zwar gespeichert wird, aber aktuell keine Wirkung hat.

### Statusanzeige über Actionbar

Optional kann beim Join oder nach `/pvp status` zusätzlich kurz eine Actionbar angezeigt werden:

> Dein PvP: aktiviert | Server-Schutz: aktiv

### Statistiken

Später könnten freiwillige PvP-Statistiken ergänzt werden:

- gewonnene Duelle
- verlorene Duelle
- aktuelle Siegesserie
- Zeit im PvP

Statistiken sollten nur für echte, angenommene Duelle zählen und nicht durch zufällige Treffer entstehen.

## Wichtige technische Hinweise

- PvP sollte weiterhin nur erlaubt werden, wenn der globale Schutzmodus `unrestricted` ist.
- Der persönliche Status sollte über UUIDs und nicht nur über Spielernamen gespeichert werden.
- Beim Blockieren von Schaden sollte immer nur die passende Person informiert werden.
- Admin-Befehle sollten eine eigene Berechtigung wie `pvp.admin` verwenden.
- Alle neuen Befehle sollten Tab-Vervollständigung und verständliche Fehlermeldungen erhalten.
- Bei Änderungen am Status sollte der Spieler immer eine direkte Rückmeldung bekommen.
