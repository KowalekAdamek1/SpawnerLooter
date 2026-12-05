# Spawner Looter (Fabric, MC 1.21.4)

Mod klienta do własnego serwera (hardcore): szuka naturalnych spawnerów (dungeonów)
w promieniu ograniczonym do załadowanych chunków, podchodzi do nich kopiąc po drodze
(normalnym tempem kopania — bez instant-breaka), niszczy spawner, a z ekwipunku
automatycznie wyrzuca wszystko, czego nie ma na whiteliście (domyślnie zostają:
name tag, gunpowder, rotten flesh, bone, string, saddle, iron ingot, spider eye,
enchanted book, golden apple).

## Klawisze (do zmiany w Opcje → Sterowanie → Spawner Looter)

- **O** — otwiera GUI z whitelistą itemów, suwakiem promienia i przełącznikiem bota
- **P** — szybkie włącz/wyłącz bota (bez wchodzenia w GUI)

## Ograniczenia, o których trzeba wiedzieć

- Bot widzi tylko to, co jest w **załadowanych chunkach** (Twój render distance) —
  to nie jest x-ray przez cały świat, tylko dane realnie wysłane przez serwer.
- Nawigacja to prosty algorytm "idź prosto, kop co w drodze", nie pełny pathfinding.
  W skomplikowanym terenie (woda, lawa, urwiska) może utknąć — wyłącz go wtedy klawiszem **P**.
- Jeśli bot utknie na jednym bloku (np. bedrock) na dłużej niż 30 sekund, sam
  porzuca cel i szuka kolejnego spawnera.

## Build lokalnie

```
./gradlew build
```

(albo przez GitHub Actions — workflow w `.github/workflows/build.yml` buduje
automatycznie przy pushu na `main` i wrzuca gotowy `.jar` jako artifact).

## Ważne

- `gradle.properties` ma wpisane wersje Yarn/Fabric API, które mogą się zmienić
  z czasem. Jeśli build w Actions się wywali na etapie pobierania mappingów,
  sprawdź aktualne numery na https://fabricmc.net/develop i podmień
  `yarn_mappings` / `fabric_version` / `loader_version`.
- To automatyzacja gry (bot) — uruchamiaj tylko na własnym serwerze, na którym
  masz do tego prawo; większość publicznych serwerów (nawet hardcore/anarchy)
  zakazuje tego typu automatyzacji w regulaminie.
