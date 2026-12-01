# Changelog

## 1.1.3 — 2026-12-01

- Fixed crashes and endless loading when a saved game or imported puzzle file was missing or corrupt; these now show an error with Retry/Back.
- Hardened save loading: corrupt or restored files with invalid digits or marks are ignored instead of being written to the board.
- Fixed imported puzzles with non-zero grid origins losing givens or using a too-small board.
- Bounded Penpa+ import size so an oversized or malicious link cannot exhaust memory.
- Fixed generated maps getting stuck when a variant grid had fewer than six template givens.
- Fixed unbounded undo/redo memory in long games.
- Corrupt settings and theme files are now replaced instead of crashing the app.
- The map library no longer re-parses the bundled puzzle once per map.

## 1.1.2 — 2026-10-05

- Fixed generators producing only 2-3 distinct maps: generation shuffles were seeded with the current millisecond, so rapid taps produced identical puzzles (and identical file ids overwrote each other). Generation now uses unseeded randomness and unique ids, so every new map/game is distinct.

## 1.1.1 — 2026-10-04

- Fixed generated Easy/Medium games duplicating the Original: Futoshiki/Kropki Medium reused the template givens verbatim (now sprinkles distinct extra cells per grade), and super maps plus Hard variant digs retry for minimum novelty instead of minting near-duplicates (too-weak results now show the retry error).

## 1.1.0 — 2026-10-05

- Pencil marks are now preserved when entering or erasing a digit (erase reveals the marks again).
- New Display setting: put the keypad mode/tool buttons on the left, digits on the right (digits-left stays the default).
- Smaller app icon glyph.
- Removed the floating zoom buttons on the super board (pinch-to-zoom still works); the board no longer paints over the top bar when panning or zooming.
- Mistake highlighting verified across all boards: conflicts, wrong-against-solution, or off.

## 1.0.3 — 2026-09-17

- Fixed the super-board timer being stuck at 0:00 (game clock now runs and saves on exit).
- Fixed overlapping overview labels ("Sudoku X", "White Kropki"): kept every word, stacked as compass captions, centered, with an overlap guard.
- Settings dropdown menus now follow the board theme.

## 1.0.2 — 2026-09-17

- Release APKs are now signed with a stable release key, so updates install over previous releases (1.0.0/1.0.1 debug-signed builds must be uninstalled once).
- CI actions moved to Node 24 runtimes.

## 1.0.1 — 2026-09-17

- System back button follows on-screen navigation instead of quitting the app (unfocuses a focused super grid first).
- System bars filled with the board background: no more transparent nav bar showing the board.
- Numpad background extends into the navigation area (gap filled).
- In-game top bar (timer/settings) background fills the status area.

## 1.0.0 — 2026-09-17

First release.
