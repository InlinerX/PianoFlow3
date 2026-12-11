# Fortschritt
Alles bisher NICHT kompiliert/getestet (kein SDK/Netz in der Entwicklungsumgebung). Erst in Android Studio bauen.

## Phase 1 [~] Grundgerüst, Theme, Navigation, Startseite, Einstellungen (DataStore)
## Phase 3 [~] Bibliothek: Modell, Schwierigkeit, Suche, Sortierung, Filter
- [x] Favoriten und eigene Lieder dauerhaft (JSON-Datei `Library.kt`, statt Room – bewusst, weniger Build-Risiko; später austauschbar)
- [x] Eigene Lieder: bearbeiten, duplizieren, löschen, erscheinen in der Bibliothek, öffnen im Notenmodus
- [x] "Zuletzt gespielt"; Seed-Lieder jetzt 9 (Ode 8 Takte, Entchen und Twinkle jetzt komplett; Jingle Bells, Hänschen, Für Elise bleiben Ausschnitte) (neu: Hänschen klein, Twinkle Twinkle, Bruder Jakob, Mary Had a Little Lamb, Au clair de la lune); Bibliothek-Suche hat Online-Links (Browser) für Noten/MIDI/Liedtext
- [ ] mehr Lieder nur per Import
## Phase 4 [~] Notenblatt (Modus A) – siehe SheetView; erledigt (ungetestet): Pausen, Tonart-Vorzeichen, ♯/♭/♮ taktweise, Liedtext unter dem Violinsystem (Seed-Lieder + Editor-Feld + MusicXML Lesen/Schreiben); erledigt (ungetestet): Taktart-Zeichen, Tonart-Auswahl im Editor; offen: Schlüssel-Glyphen
## Phase 5 [~] Song-Editor (`ui/editor/EditorScreen.kt`)
- [x] Titel, Komponist, Tempo, Taktart; Noten per Tastatur (Cursor je Hand), Notenwerte ganz–16tel, Punktierung, Akkord-Modus, Pausen (nur Zeitvorschub), letzte Note löschen, Undo/Redo, Anhören, Speichern, Oktavwechsel
- [x] (ungetestet) Noten im Notenblatt antippen: löschen, Halbton/Oktave, Länge ändern; Takt einfügen/löschen/kopieren/einsetzen, Einzeltakt anhören, Lautstärke, Taktprüfung (Noten über Taktgrenze), Tonart-Auswahl
- [x] (ungetestet) Noten zeitlich verschieben (±¼ Schlag), Balken (Achtel/16tel), Haltebögen bei Noten über Taktgrenzen (geteilt)
- [x] (ungetestet) Wiederholungszeichen (ein Abschnitt, im Editor setzbar; wird gezeichnet, gespeichert und beim Anhören doppelt gespielt; noch nicht im MusicXML-Export/Lernmodus)
- [ ] Bindebögen zwischen verschiedenen Tönen (Legato), Schlüssel-Glyphen (aktuell Buchstaben G/F)
## Phase 6 [~] Tastatur + Ton (siehe vorher)
## Phase 11/4b [~] Datei-Austausch
- [x] MIDI-Export und -Import (`io/MidiIO.kt`, Format 1; Unit-Test `MidiIOTest` – noch nicht ausgeführt)
- [x] MusicXML-Export und -Import (`io/MusicXmlIO.kt`, unkomprimiert) inkl. Akkorde, Backup/Forward, Bindebögen, Tempo, Taktart
- [x] Import-Bildschirm (Dateiauswahl, speichert in eigene Bibliothek), Export-Buttons im Notenblatt
- [x] PDF-Export (`io/PdfExport.kt`, A4, mehrere Seiten, gleiches Notenblatt inkl. Liedtext), komprimierte .mxl-Import, Tonart beim MusicXML-Import (alles ungetestet)
- [ ] PDF-Anzeige/-Import (Noten aus PDF erkennen), Round-Trip-Tests für MusicXML
## Phase 7 [~] Mikrofon (`audio/MicEngine.kt`, `ui/mic/MicTestScreen.kt`)
- [x] RECORD_AUDIO nur zur Laufzeit, AudioRecord (UNPROCESSED, Fallback MIC), nur Ringpuffer im Speicher, Pegelanzeige, Kalibrierung (Grundrauschen), Empfindlichkeit, Rauschschwelle (Gate)
## Phase 8 [~] Tonerkennung (`audio/PitchDetector.kt`)
- [x] FFT + Spitzensuche + Oberton-Unterdrückung, Rohausgabe der Kandidaten im Testbildschirm; Unit-Tests `SpectrumAnalyzerTest` (Sinus-Synthese, noch nicht ausgeführt)
- [x] (ungetestet) Onset über Lautstärkesprung (erlaubt Tonwiederholung ohne Pause)
- [ ] Dauer-Erkennung, Abgleich mit erwarteten Noten, Tuning an echtem Keyboard (braucht Messungen vom Nutzer), Chroma/Template-Matching für Oktaven und Akkorde
## Phase 9 [~] Lernmodus (`learn/LearnSession.kt`, `ui/learn/LearnScreen.kt`)
- [x] Eigener Bildschirm (Modus B), Mikrofon nur nach "Üben starten"; Warte-Modus: Schritt (inkl. Akkorde, beide Hände) gilt erst nach stabiler Erkennung als richtig → blaue Markierung direkt an der Note; unsichere Erkennung markiert nie
- [x] Falsche Töne (erst nach 3 starken Frames), Nachklang- und Oberton-Filter, Wiederholung gleicher Töne braucht neuen Anschlag, Positionsbalken, Auto-Scroll (abschaltbar), Hand-Auswahl, Überspringen, Neu, Tastenhilfe, Tastatur-Ansicht synchron
- [x] Unit-Tests `LearnSessionTest` (nicht ausgeführt)
- [x] (ungetestet) Takt-Navigation + Takt wiederholen, Tempo-Prüfung zu früh/spät/pünktlich (nur mit Metronom), übersprungene Töne gezählt, schwere Takte rot hinterlegt (aus Statistik)
- [x] (ungetestet) Tempo-Modus im Lernmodus (`learn/PlayAlongSession.kt`): läuft im Metronom-Tempo mit 4 Schlägen Vorzähler, wertet Treffer / verpasst / Zusatztöne aus (±½ Schlag), verpasste Noten rot
## Phase 10 [~]
- [x] Fortschritt/Statistik (`data/Stats.kt`, `ui/stats`): Übungszeit, Durchgänge, beste Runde, schwierige Takte; "Weitermachen" + Sortierung "Zuletzt gespielt"
- [x] Metronom mit Tempo im Lernmodus (`audio/Metronome.kt`)
- [x] (ungetestet) Aufnahmen (`ui/recordings`, `audio/WavRecorder.kt`: WAV, nur auf Knopfdruck, lokal, abspielen/löschen); Genres entdecken (`ui/library/GenresScreen.kt`)
## Offen: Phasen 2, 12–13, PDF, Notenblatt-Lücken (Mikrofon, Erkennung, Lernmodus, Statistiken, Export, Tests, APK)

## Nächster Schritt
Erst bauen/testen (inkl. NotationTest), Fehler beheben. Dann Balken/Bindebögen, Editor-Funktionen, Lernmodus-Feinschliff am echten Keyboard.
Phase 10: Übungsfortschritt/Statistik speichern, Metronom, Takt-Wiederholung, Aufnahmen.


## Akkorde + Online-Suche (ungetestet)
- [x] Notenblatt zeigt je Lied: Akkorde über den Noten, Liedtext darunter (`Song.chords`, `domain/Chords.kt`, `ui/sheet/SheetView.kt`; auch Lernmodus und PDF).
- [x] Akkorde: automatischer Vorschlag aus den Noten (Tonart-Dreiklänge + G7), im Editor als Text bearbeitbar („C | G7 | Am F“), MusicXML-Import (`<harmony>`) und -Export, Speicherung in der Bibliothek. Eingebaute und importierte Lieder bekommen Vorschläge automatisch.
- [x] Online-Suche (`data/online/OnlineSearch.kt`, `ui/online/OnlineScreen.kt`): OpenScore Lieder (GitHub, CC0, MusicXML mit Text) und Wikimedia Commons (MediaWiki-API, MIDI, Lizenz aus Metadaten). Speichern → Bibliothek, danach offline. Quelle/Lizenz steht im Lied. Neue Berechtigung: INTERNET.
- Offen/Risiko: Verzeichnisstruktur des OpenScore-Repos und `filemime:`-Suche bei Commons konnten ohne Netzwerk nicht geprüft werden; Fehler bitte melden.

## Design (ungetestet)
- [x] Startseite neu: Kopfbereich mit Farbverlauf, große „Weitermachen“-Karte, farbige Kacheln mit Symbolen (`ui/home/HomeScreen.kt`).
- [x] Farben wählbar (Einstellungen → Farben): 7 Paletten + 14 eigene Akzentfarben, hell/dunkel/System; alle Container/Hintergründe werden aus den Farben abgeleitet (`ui/theme/Theme.kt`).
- [x] Weihnachts-Design: Palette „Weihnachten“ (Rot, Tannengrün, Gold), Weihnachts-Kopfzeile, Schneefall (`ui/theme/Snow.kt`, einzeln ein-/ausschaltbar).

## Bilder zu Liedern (ungetestet)
- [x] Pro Lied beliebig viele eigene Bilder (Liedtext/Noten/Akkorde als Foto oder Screenshot), liegen privat im App-Speicher (`data/SongImages.kt`), werden unter dem Notenblatt gezeigt, einzeln löschbar.
- [x] Drei einfache Wege: (1) Lied → „🔎 Text/Noten als Bild suchen“ = Google-Bildersuche in der App (`ui/web/WebSearchScreen.kt`), Bild lange drücken → Speichern; (2) aus Chrome/Google/Galerie Bild „Teilen“ → PianoFlow → Lied wählen (`ui/share/ShareImageDialog.kt`, Intent-Filter im Manifest); (3) „🖼️ Bild aus Galerie“ (Screenshot).
- Hinweis: Nur privater Gebrauch auf dem Gerät; keine Weitergabe (Urheberrecht der Bildquellen).

## Meine Dateien – eigener Datei-Ordner mit Suche (ungetestet, nicht kompiliert)
- [x] Neue Kachel „Meine Dateien“ (Startseite): eigener Ordner für Bilder und beliebige Dateien (PDF, Audio …), Kopien liegen privat im App-Speicher (`data/MyFiles.kt`, Liste in `myfiles.json`, Dateien in `filesDir/myfiles`). Komplett offline.
- [x] „＋ Datei hinzufügen“: Namen eingeben, dann „Bild aus Galerie“ oder „Datei wählen“ → Speichern (`ui/files/FilesScreen.kt`, `AddFileDialog`).
- [x] Suche über Name, Originaldateiname, Liedname/Komponist des verknüpften Liedes und Art („Bild“, „PDF“); mehrere Wörter = alle müssen passen. Tippen auf eine Datei: Bild groß, umbenennen, „Öffnen in …“ (FileProvider, `res/xml/file_paths.xml`), „Zum Lied“, löschen.
- [x] Lied erstellen (Editor): Abschnitt „Bilder & Dateien zu diesem Lied“ (Bild aus Galerie / Datei wählen), Name = Liedname; Dateien eines Liedes erscheinen auch unter dem Notenblatt (`LinkedFilesBlock`) und im Ordner.
- [x] Lied-Seite: neuer Knopf „📎 Datei hinzufügen“. Alle bisherigen Bild-Wege (Galerie, Google-Bildersuche, „Teilen“) speichern jetzt ebenfalls in „Meine Dateien“, verknüpft mit dem Lied; frühere Bilder (`songimages`) werden beim ersten Start automatisch übernommen. „Teilen“-Dialog hat zusätzlich „Nur in Meine Dateien“.
- [x] Unit-Test `MyFilesTest` (Suche) – nicht ausgeführt.
- Offen: „Teilen“ von PDFs/anderen Dateien aus fremden Apps (aktuell nur Bilder), Ordner/Kategorien, Export/Backup.

## Editor: Tasten beschriftet, weniger Vertippen (ungetestet, nicht kompiliert)
- [x] Klaviertasten im Editor zeigen Notennamen (C D E F G A H, Halbtöne C♯ …, C-Tasten mit Oktavzahl, z. B. C4); `ui/keyboard/NoteNames.kt`, `PianoKeyboard(labels = true)`.
- [x] Nur noch 2 Oktaven sichtbar (statt 3) → Tasten fast doppelt so breit, Tastatur höher (150 dp); Okt −/+ verschiebt, Bereich steht daneben (z. B. C4–H5).
- [x] „Erst prüfen“ (Standard an): Antippen spielt den Ton und wählt ihn nur aus (orange), Anzeige „Gewählt: C4“; erst „＋ Einfügen“ übernimmt ihn, „✕“ verwirft. Andere Taste antippen = Auswahl korrigieren. Ausschalten: Chip „Erst prüfen“.
- [x] „Große Tasten“: statt Klavier sieben große Knöpfe C D E F G A H (60 dp hoch) + ♯/♭ (gilt für den nächsten Knopf) + Oktave (`ui/keyboard/BigNoteButtons.kt`).

## Tonerkennung überarbeitet + Tonleiter-Lernmodus (ungetestet, nicht kompiliert)
- [x] Neue Erkennung (`audio/PitchDetector.kt`): Spektrumspitzen -> Oberton-Summe je Halbton statt „erste Spitze = Ton“. Behebt Oktavfehler (Grundton schwach), das Verwerfen echter Töne als „Oberton“ (Oktave/Quinte über dem Basston -> „Beide Hände“ hing) und Verstimmung (automatische Stimmungs-Korrektur ±45 Cent).
- [x] GEFÜHRTE Erkennung im Lernmodus: `MicEngine.start(expected, benign)` – der Lernmodus sagt, welche Töne jetzt erwartet werden (und welche noch nachklingen); jeder erwartete Ton wird gezielt geprüft, Zusatztöne werden im Rest gesucht. Ohne Erwartung (Mikrofontest) iterative Suche.
- [x] Schnellere Reaktion: Auswertung alle ~23 ms (hop 1024), Bestätigung nach 3 Frames, „falscher Ton“ erst nach 6 starken Frames.
- [x] In einer Simulation mit künstlichen Klaviertönen (Python-Prototyp, 3 Klangfarben, Rauschen, Nachklang, Verstimmung): Einzeltöne C2–C7, Dreiklänge, beide Hände inkl. Oktaven 100 % erkannt (alte Erkennung: Oktav-/Quint-Fälle 13 %). Echtes Mikrofon/Keyboard noch nicht getestet – bitte am Gerät prüfen und Rückmeldung geben.
- [x] Bekannte Grenze: gleichzeitig gespielte Oktaven sind physikalisch kaum von einem Basston mit starkem 2. Oberton zu trennen (dann wird großzügig akzeptiert); spielt man statt der erwarteten Note die Oktave darunter, wird sie manchmal trotzdem akzeptiert (das gespielte Tiefe wird aber als falscher Ton gezählt).
- [x] Neue Kachel „Tonleitern üben“ (`ui/scales/ScalesScreen.kt`, `domain/Scales.kt`): Tonart (12), Art (Dur, Moll natürlich/harmonisch/melodisch, Pentatonik, chromatisch), Hand (rechts / links / beide, links parallel eine Oktave tiefer), 1–2 Oktaven, aufwärts/abwärts/auf & ab, Tempo. Öffnet den normalen Lernmodus (Mikrofon, Tempo-Modus, Metronom, Takt wiederholen).
- [x] Lernmodus zeigt Hand-Chips nur noch, wenn das Stück beide Hände enthält.
- [x] Tests: `SpectrumAnalyzerTest` (geführt, Oktavpaar, Bass+Akkord, falscher Ton), `ScalesTest`.

## Aufnahme vergleichen + Weihnachts-Paket (ungetestet, nicht kompiliert)
- [x] „Meine Aufnahmen“ -> pro Aufnahme „Vergleichen“: Lied (und Hand: beide/rechts/links) wählen -> `ui/recordings/CompareScreen.kt`. Zeigt: % getroffen, ausgelassene Noten/Akkorde, Zusatztöne, zu früh/zu spät, gespieltes Tempo (BPM) vs. Lied, Gleichmäßigkeit (±ms), Tendenz (schneller/langsamer), Notenblatt grün/rot markiert, Takte mit Problemen hervorgehoben, Liste der Zusatztöne mit Zeit; Knopf „Im Lernmodus üben“.
- [x] Technik (`learn/RecordingAnalyzer.kt`, `learn/OnsetDetector.kt`, `audio/WavReader.kt`): Anschläge per Spektralfluss, je Anschlag gezielte Tonerkennung auf die nächsten 3 erwarteten Schritte, Reihenfolge-Zuordnung (Auslassungen werden übersprungen), Wiederholtöne über Pegelanstieg, Tempo/Gleichmäßigkeit per Median. Python-Prototyp mit künstlichen Aufnahmen: alle Noten zugeordnet, Auslassungen/Zusatztöne erkannt, Takt-Genauigkeit ~±5–30 ms.
- [x] Grenzen: Töne < ca. 0.1 s hintereinander (Triller) werden nicht getrennt; max. 4 Minuten; Hall/Pedal und sehr leise Aufnahmen verschlechtern das Ergebnis; zwei gleiche Töne direkt hintereinander: fehlt der erste, wird der zweite als „ausgelassen“ gemeldet (nicht unterscheidbar).
- [x] Weihnachts-Paket: Kachel „Weihnachtslieder“ (🎄) öffnet die Liste (Genre „Weihnachtslieder“ inkl. Jingle Bells): neu „Stille Nacht, heilige Nacht“ (ganzes Lied, 6/8, mit Bass), „We Wish You a Merry Christmas“ (mit Auftakt, 3/4, mit Bass), „Joy to the World (Anfang)“ (absteigende C-Dur-Tonleiter). Alles gemeinfrei, vereinfacht. Mehr Lieder (O Tannenbaum, O du fröhliche, Kling Glöckchen …) folgen, sobald die Melodien geprüft sind – oder Lied kopieren und im Editor anpassen.
- [x] Tests: `RecordingAnalyzerTest`.

## Aufnahme-Knopf überall (ungetestet, nicht kompiliert)
- [x] `ui/recordings/RecordButton.kt`: „● Aufnahme“ / „■ Stopp m:ss“, speichert in „Meine Aufnahmen“ (Dateiname = Liedname + Zeit), danach „Gespeichert ✓“ und – wo ein Lied der Bibliothek offen ist – „Vergleichen“.
- [x] Eingebaut in: Lied-Seite (neben Anhören/Lernmodus), Lernmodus (nimmt das schon laufende Mikrofon mit, `MicEngine.tap` + `audio/WavSink.kt`, sonst `WavRecorder`), Lied-Editor (neben Anhören), „Meine Dateien“ (Detailansicht von Bildern/PDF = gespeicherte Noten).
- [x] Hinweis: Beim „Anhören“ nimmt das Mikrofon den Ton der App mit auf. Verlässt man den Bildschirm, wird die Aufnahme automatisch beendet und gespeichert.

## Aufnahmen benennen + suchen (ungetestet, nicht kompiliert)
- [x] Aufnahme-Knopf (überall) und „Meine Aufnahmen“: beim Starten kommt ein Dialog „Name der Aufnahme“ (Vorschlag: Liedname + Datum), beim Beenden „Aufnahme speichern“ (Name änderbar, „Verwerfen“ löscht; Tippen daneben verwirft nicht). Verlässt man den Bildschirm währenddessen, bleibt die Aufnahme unter dem Startnamen gespeichert.
- [x] „Meine Aufnahmen“: Suchfeld (filtert nach Name, „x von y“), „Umbenennen“ je Aufnahme, Datum/Uhrzeit in der Liste. Gleiche Namen bekommen „ 2“, „ 3“ usw. (`RecordButton.kt`: `NameDialog`, `uniqueRecordingFile`).

## Aufnahme zu Noten (ungetestet, nicht kompiliert)
- [x] „Meine Aufnahmen“ -> „In Noten umwandeln“ (`ui/recordings/TranscribeScreen.kt`, `learn/Transcriber.kt`): Anschläge finden, je Anschlag die Töne bestimmen (ungeführte Erkennung, zwei Fenster müssen übereinstimmen), Dauer bis zum nächsten Anschlag (klingt ein Ton vorher ab, kürzer).
- [x] Einstellbar mit sofortiger Vorschau im Notenblatt: Tempo (5 Kandidaten aus dem Raster der Anschläge + −/+), Raster Achtel/16tel, Taktart (4/4, 3/4, 2/4, 6/8), „Rechte Hand ab …“ (Handtrennung), Name; Tonart wird geschätzt (Dur/Moll). Anhören/Stopp zum Vergleichen mit der Aufnahme.
- [x] „Speichern und im Editor öffnen“: Lied landet in der Bibliothek (Genre „Eigene“), Fehler korrigiert man im Editor.
- [x] Python-Prototyp mit künstlichen Aufnahmen: Tonhöhen 23/23 richtig; mit dem richtigen Tempo 22/23 Töne mit Start und Länge exakt. Das richtige Tempo ist immer unter den Kandidaten, aber nicht immer an erster Stelle (Tempo-Mehrdeutigkeit, deshalb Auswahl per Knopf).
- [x] Grenzen: einstimmige Melodien/einfache Akkorde am besten; dichte Akkorde, Oktaven, Hall und sehr schnelle Läufe ungenau; keine Pausen (Pausen entstehen nur, wenn der Ton klar abklingt), kein Auftakt, max. 4 Minuten.
- [x] Test: `TranscriberTest`.


## Neu in dieser Version
- Untere Leiste (Start, Üben, Statistik, Profil), Profil mit Namen, Statistik mit Wochen-Diagramm und Serie
- Üben-Fenster mit 19 Übungen (Tipp-Übungen und Lernmodus-Übungen), Tempo-Leiter im Lernmodus
- Feiertags-Designs mit Effekten (Ostern, Silvester & Neujahr, Valentinstag, Karneval, Halloween, Advent, Geburtstag, Sommer, Herbst) und „Automatisch zum Feiertag“
- Beim Anhören und Selberspielen leuchten Noten und Tasten; jede Taste trägt ihren Notennamen
