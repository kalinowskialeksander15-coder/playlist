PLAYLIST - plugin muzyczny (Paper 1.20+)

Muzyka gra graczowi w miejscu, w którym akurat stoi, więc nie ucicha, nawet jeśli
odejdzie bardzo daleko od "głośnika". Resource pack z dźwiękami gramy.<utwor>.<numer>
zostaje bez zmian, ten sam co przy skrypcie playlist.sk.

BUDOWANIE (potrzebny JDK 17+ i Maven):
    mvn clean package
Gotowy plik: target/Playlist-1.0.jar -> wrzuć do folderu plugins/ i zrestartuj serwer.

WAŻNE: usuń albo wyłącz playlist.sk (np. zmień nazwę na playlist.sk.off),
bo oba używają komendy /playlist.

Konfiguracja: plugins/Playlist/config.yml
  range: 0   -> bez limitu odległości
  range: 40  -> stary tryb, tylko do 40 bloków od głośnika
Permisja: playlist.vip   Przeładowanie configu: /playlist reload (permisja playlist.admin)

BUDOWANIE ONLINE (GitHub, bez instalowania czegokolwiek):
 1. Załóż darmowe konto na github.com i utwórz nowe repozytorium (New repository).
 2. Wgraj zawartość tego folderu (Add file -> Upload files), razem z folderem .github.
 3. Wejdź w zakładkę Actions, poczekaj ok. minuty na zielony znaczek.
 4. Otwórz ostatni przebieg i na dole pobierz plik "Playlist-jar" (to zip z Playlist-1.0.jar w środku).
