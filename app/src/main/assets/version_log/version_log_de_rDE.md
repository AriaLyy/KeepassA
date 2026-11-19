### 3.3.0 (2026-10-26)
* Neu: Themenpakete in der App wechselbar - Elk, Sea und Fox - Markenfarbe, Symbolfarben und Entriegelungsknopf ändern sich gemeinsam
* Neu: Jedes Thema hat eigene Nacht-Illustration und eigene Farbpalette statt nur abgedunkelter Tagesansicht
* Neu: Auf der Startseite erscheint eine einmalige Themenführung, aus der sich direkt wechseln lässt
* Neu: Der Anmeldedatenanbieter (Credential Manager ab Android 14) bekommt einen Systemeinstellungs-Einstieg und einen Hauptschalter
* Neu: Dialog „Tipp des Tages“ als weiße Bodenkaart mit Schritt-Timeline neu gestaltet
* Opt: Datenbank öffnen, Verlauf, Datenbank anlegen und Symbolauswahl nutzen einheitlich Glaskarten
* Fix: Nach fehlgeschlagener Entriegelung blieb der Ladedialog stehen; der Schleier drückte die Seite fast Schwarz
* Fix: Einige Symbole und die Tastatur behielten nach dem Themenwechsel die alte Markenfarbe
* Fix: Die Startseite konnte leer bleiben, wenn ihre Einblendanimation unterbrochen wurde
* Fix: Verlaufsseite zeigte den Leerzustand zu früh und listete Einträge nach dem Neuladen doppelt
* Fix: Das Glasband der Statusleiste war auf API 36 nicht durchgehend
* Fix: Der Anmeldedatenanbieter konnte trotz ausgeschaltetem Schalter noch Daten liefern; der Schalter war bei gesperrter Datenbank nicht erreichbar
* Fix: Die xlog-Initialisierung lag hinter der Datenschutzzustimmung, wodurch Release-Versionen ohne Logs blieben; eine fehlgeschlagene native Last führte beim Übergang in den Hintergrund zum Absturz
* Neu: Der Themenwechsel steuert jetzt auch Launcher- und In-App-Symbole - Sea und Fox bekommen je ein eigenes Launcher-Symbol
* Neu: Die Suche findet Einstellungen und springt direkt hin; der AutoFill-Dialog erhält „Diese App ignorieren"
* Neu: Anhang-Textdialog mit Bearbeitung und Zeichencodierungs-Auswahl
* Opt: FAB-Aufklappen der Startseite mit Bogen-Animation; minSdk auf Android 7.0 angehoben
* Fix: Mehrere Absturzbünde behoben: Synchronisation ohne Schlüsseldatei, Fingerabdruck-ANR, fehlende Einträge, Sperren bei aktivem Themen-Symbol, Long-Press in Listen und Zurück in der Datenbankerstellung
* Fix: Leere oder unlesbare Schlüsseldateien melden jetzt einen klaren Fehler; die OneDrive-Autorisierung wartet maximal 60 s
* Fix: Absturz beim Öffnen der Tastatur im Browser auf einigen Geräten (z. B. HONOR) durch Konflikt mit dem Eingabemethoden-Design behoben
* Fix: Absturz beim Öffnen der Details eines TOTP-Eintrags mit ungültigen Zeichen im Schlüssel behoben; gelegentlicher Absturz der Gruppendetailseite behoben
* Neu: Launcher-Symbole sind jetzt unabhängig wählbar - Standard, Sea und Fox lassen sich wechseln, ohne das Design zu ändern

### 3.2.0 (2026/10/18)
* Neu: Dynamischer Milchglas-Hintergrund auf der Detailseite, eingefärbt vom Eintragungssymbol; Text wechselt automatisch zwischen Schwarz und Weiß
* Neu: Startliste, Gruppendetail sowie Anlegen/Bearbeiten eines Eintrags verwenden einheitliche Glaskarten; Statusleiste und Kopfbereich bilden ein durchgehendes Glasband
* Neu: Neuer Passwortgenerator — Passwort in Monospace, markier- und kopierbar, mit Stärkebalken (schwach/normal/stark)
* Neu: Eintragskarten der Startliste zeigen ein Badge „Abgelaufen" und einen TOTP-Countdown-Ring; Untertitel erhalten ein kleines Bedeutungssymbol
* Opt: Slider für die Passwortlänge auf 4-128 korrigiert, bidirektional mit dem Eingabefeld synchronisiert und außerhalb des Bereichs begrenzt
* Opt: Suchdialog mit undurchsichtig weißem Panel und Eingabe-Pille; überflüssige Unterstreichungen entfernt
* Opt: Auf 360-dp-Bildschirmen sitzen „Generieren"-Schaltfläche und OTP-Ring nun inline im Feld, kein horizontaler Überlauf mehr
* Fix: System-Zurück-Taste reagierte auf der Detailseite nicht
* Fix: Cloud-Abgleich stürzte beim Vergleichen von Einträgen mit leerer geschützter Zeichenkette ab und brach den Upload ab (#125)
* Fix: Ein per Scan oder manuell hinzugefügtes TOTP zeigte den Code erst nach dem Speichern (#125)
* Fix: Uneinheitliche Abstände zwischen Listenkarten, einzelne Karten klebten aneinander
* Fix: Hintergrund-Animation startete beim ersten App-Aufruf nicht


### 3.1.0 (2026/07/22)
* Neu: Benutzerdefinierte Zeichenfolgen aus den erweiterten Eigenschaften eines Eintrags löschen; beim Löschen automatisch speichern und mit der Cloud synchronisieren
* Opt: targetSdk auf API 36 aktualisiert
* Fix: Nachtmodus-Anpassung für Fokusfarben von Feldname/Wert im Dialog zum Erstellen benutzerdefinierter Felder korrigiert
* Fix: CompoundButton-Nullability-Signatur in GeneratePassActivity korrigiert


### 3.0.0 (2026/07/12)
* Neu: Cloud-Konfliktauflösungs-UI — Cloud- oder Local-Version pro Feld wählbar
* Neu: Credential-Manager-Anbieterunterstützung (Android 14+)
* Neu: TOTP-Felder in Browsern und Apps automatisch ausfüllen
* Neu: Eingabemethode-Tastatur mit Eintragssuche
* Neu: Eintrag „Unterstützte Browser" in den Einstellungen, nach Engine gruppiert
* Neu: Versionsprotokoll auf Deutsch, Russisch und Traditionellem Chinesisch
* Opt: Nachtmodus-Anpassung für Detailkarte und Suchdialog
* Opt: WebDAV leert den Verbindungspool nach HTTP/2 StreamReset
* Fix: Behebt #117 — Sortierung der Gruppeneinträge nach Anfangsbuchstabe defekt
* Fix: Behebt Startfehler beim Auto-Ausfüllen in Edge/Chrome
* Fix: Behebt fehlende Auto-Fill-Oberfläche in MI Browser bei Fokus auf URL-/Suchleiste
* Fix: Remote-Rollback bei WebDAV-Netzwerkfehler überspringen, um Datenverlust zu vermeiden
* Fix: Bevorzugt Token mit hoher Konfidenz bei mehreren TOTP-Kandidaten; ignoriert nur-Code-Treffer
* Fix: Behebt das Abschneiden des Toolbar-Untertitels


### 2.8.1
* Einige bekannte Probleme behoben


### 2.8.0
* Android 15-Anpassung
* WebDAV unterstützt selbst gehostete Dienste
* Einige bekannte Probleme behoben

### 2.7.2
* Einige bekannte Probleme behoben

### 2.7.1
* Einige bekannte Probleme behoben

### 2.7.0
* Einige bekannte Probleme behoben

### 2.6.0
* Neu: Funktion für benutzerdefinierte Symbole hinzugefügt
