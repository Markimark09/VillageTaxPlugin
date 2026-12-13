# VillageTaxPlugin

Villager-Steuersystem mit GUI für **Paper/Spigot 1.21.1** (Java 21). Verkauf as-is, keine Unterstützung anderer Versionen.

## So funktioniert es

1. Beacon platzieren und **genau 3 Blöcke darüber** eine normale Kiste setzen (Reihenfolge egal). Dadurch wird ein Dorf registriert (ID `village_xxxxxxxx`, Name `Dorf N`).
2. Villager im konfigurierten Radius (Würfel um den Beacon) werden gezählt.
3. Zu jedem Auszahlungszeitpunkt (Standard: Mittag und Mitternacht der Weltzeit) werden `Villager × tax-per-villager` Smaragde in die Kiste gelegt. Ist die Kiste voll, bleibt der Rest ausstehend und wird beim nächsten Öffnen oder über das GUI eingelagert.
4. Ein Schild in der Nähe (±2 Blöcke um Beacon oder Kiste, auch Hängeschilder) zeigt Name, Villager und ausstehende Steuer.

Dörfer werden nur verarbeitet, wenn ihr Chunk geladen ist und ein Spieler näher als `activation-range` ist. Für inaktive Dörfer läuft die Steuer bewusst nicht weiter. Fehlen Beacon oder Kiste bei einem aktiven Dorf, wird das Dorf entfernt.

## Befehle (`/villagetax`, Alias `/vt`)

| Befehl | Beschreibung |
|---|---|
| `/vt` oder `/vt gui` | Öffnet das GUI (Dorfliste, Verwaltung pro Dorf) |
| `/vt list` | Dörfer auflisten |
| `/vt info <id>` | Details zu einem Dorf |
| `/vt rename <id> <Name>` | Umbenennen |
| `/vt collect <id>` | Ausstehende Steuer in die Kiste legen |
| `/vt remove <id>` | Dorf entfernen (Beacon und Kiste bleiben) |
| `/vt tp <id>` | Teleportieren (Admin) |
| `/vt reload` | `config.yml` und `messages.yml` neu laden (Admin) |

Im GUI: Steuer einlagern, umbenennen (Name im Chat eingeben, `abbrechen` bricht ab), Radius ändern, Teleport (Admin), Löschen mit Bestätigung.

## Berechtigungen

| Permission | Standard | Zweck |
|---|---|---|
| `villagetax.use` | alle | Eigene Dörfer verwalten |
| `villagetax.create` | alle | Dörfer erstellen |
| `villagetax.limit.bypass` | OP | Ignoriert `max-villages-per-player` |
| `villagetax.admin` | OP | Alle Dörfer verwalten, `tp`, `reload` (enthält die drei oberen) |

## Konfiguration

Siehe `config.yml` (Steuer, Intervall, Radius, Limits, Autosave, `disabled-worlds`) und `messages.yml` (alle Texte, Farbcodes mit `&`).

Die Auszahlung hängt an der Weltzeit. Mit `doDaylightCycle=false` friert die Zeit ein und es wird nichts ausgezahlt.

## Update von 1.x

`villages.yml` wird automatisch gelesen (altes `bell`-Format inklusive). Beim Laden entsteht `villages.yml.bak`. Bestehende Dörfer haben keinen Besitzer und sind nur für Admins verwaltbar. Die alten Schlüssel `payout-interval-hours`, `check-interval-seconds` und `default-beam-height` werden nicht mehr benutzt.

## Build

```
mvn clean package
```

Ergebnis: `target/VillageTaxPlugin.jar`. Voraussetzung: JDK 21.

## Tests der reinen Logik (ohne Fremdabhängigkeit)

```
javac -d out src/main/java/de/markimark09/villagetax/logic/*.java src/test/java/de/markimark09/villagetax/logic/*.java
java -cp out de.markimark09.villagetax.logic.PureLogicChecks
```
