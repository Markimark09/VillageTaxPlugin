# VillageTaxPlugin

VillageTaxPlugin ist ein Minecraft-Plugin für Spigot- und Paper-Server der Version 1.20.1. Das Plugin verwaltet Dörfer und verbindet deren Villager-Anzahl mit einem einfachen Steuersystem.

## Voraussetzungen

- Minecraft 1.20.1
- Ein Spigot- oder Paper-Server, der für Minecraft 1.20.1 eingerichtet ist
- Eine zu Minecraft 1.20.1 passende Java-Version

## Installation

1. Lade die Plugin-Datei `VillageTaxPlugin.jar` herunter beziehungsweise stelle sie bereit.
2. Lege die JAR-Datei in den `plugins`-Ordner deines Spigot- oder Paper-Servers.
3. Starte den Server neu.
4. Beim Serverstart lädt das Plugin die bereits gespeicherten Dörfer aus der Datei `villages.yml`.

## Funktionen

### Dörfer und Steuer-Kisten

- Das Plugin verwaltet Dörfer mit einem Steuersystem.
- Ein Beacon markiert den Mittelpunkt eines Dorfes.
- Eine normale Kiste muss genau drei Blöcke über dem Beacon platziert werden, damit sie als Steuer-Kiste erkannt wird.
- Wenn ein Spieler einen Beacon platziert und sich genau drei Blöcke darüber eine Kiste befindet, wird automatisch ein neues Dorf erstellt.
- Neue Dörfer erhalten eine eindeutige ID, beispielsweise `village_xxxxxxxx`.
- Zusätzlich erhält jedes Dorf einen fortlaufend vergebenen Namen wie `Dorf 1`, `Dorf 2` usw. Die nächste Dorfnummer wird automatisch berechnet (`getNextVillageNumber`).

Jedes Dorf besitzt mindestens folgende gespeicherte Eigenschaften:

- eindeutige Dorf-ID
- Dorfname
- Location des Beacons
- Location der Steuer-Kiste
- Radius des Dorfes

Der verwendete Radius entspricht standardmäßig dem in der Konfiguration festgelegten Radius.

### Villager-Zählung

Das Plugin zählt die Villager im festgelegten Radius um den Beacon eines Dorfes. Diese Anzahl dient als Grundlage für die Anzeige auf dem Dorfschild und für die Steuerberechnung.

### Schilder

Am Dorf kann ein Schild angebracht sein, das die Anzahl der Villager im Umkreis anzeigt. Die Anzeige wird regelmäßig durch den `signUpdateTask` aktualisiert.

### Steuerprüfung und Steuereinzug

Der `taxCheckTask` prüft regelmäßig die Dörfer und zieht die Steuern auf Grundlage der jeweils festgestellten Villager-Anzahl ein.

### Partikel-Effekt

Früher wurde der Radius eines Dorfes mit einem Beacon-Beam-Partikeleffekt visualisiert. Dieser Effekt wurde entfernt beziehungsweise deaktiviert. Der aktuelle Funktionsstand verwendet keine Partikel zur Darstellung des Radius.

### Persistente Speicherung

- Alle Dörfer werden in der Datei `villages.yml` gespeichert.
- Beim Serverstart werden die gespeicherten Dörfer mit `loadVillages` geladen.
- Änderungen können mit `saveVillages` gespeichert werden.
- Beim Herunterfahren des Servers speichert `onDisable` die Dörfer automatisch.

## Funktionsweise / Ablauf

1. Ein Spieler platziert einen Beacon.
2. Das Plugin prüft, ob sich genau drei Blöcke über dem Beacon eine normale Kiste befindet.
3. Wird dort eine Kiste gefunden, erstellt das Plugin automatisch ein neues Dorf.
4. Das Dorf erhält eine eindeutige ID sowie einen fortlaufenden Namen, zum Beispiel `Dorf 1`.
5. Der Beacon wird als Mittelpunkt des Dorfes und die Kiste als Steuer-Kiste gespeichert.
6. Das Plugin zählt die Villager innerhalb des konfigurierten Radius um den Beacon.
7. Das Dorfschild zeigt die ermittelte Villager-Anzahl an und wird regelmäßig aktualisiert.
8. Der `taxCheckTask` führt regelmäßig die Steuerprüfung durch und zieht die Steuern abhängig von der Villager-Anzahl ein.
9. Die Dorfdaten werden in `villages.yml` dauerhaft gespeichert und beim nächsten Serverstart wieder geladen.

## Konfiguration

Die Dorfdaten werden in der Datei `villages.yml` gespeichert. Dazu gehören unter anderem die Dorf-ID, der Name sowie die Beacon- und Steuer-Kisten-Location.

Der Standard-Radius eines Dorfes wird aus der Plugin-Konfiguration übernommen. Die Villager-Zählung und die Verarbeitung des Dorfes beziehen sich auf diesen Radius.

## Bekannte Einschränkungen / Hinweise

- Diese Dokumentation beschreibt den aktuellen Funktionsstand vor Performance-Optimierungen.
- Alle gespeicherten Dörfer werden durch die periodischen Aufgaben aktiv verarbeitet, unabhängig davon, ob sich Spieler in der Nähe befinden.
- Für die automatische Dorferkennung muss die Kiste genau drei Blöcke über dem Beacon platziert sein. Andere Abstände werden nicht als gültige Steuer-Kiste erkannt.
- Es werden keine Partikel zur Visualisierung des Dorf-Radius verwendet.
