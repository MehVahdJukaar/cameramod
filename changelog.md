- even more mod facing API
- Please stop mixing into vista internals, i can change those at any time
- added Burned Cassette, a cassette version of wave gate. Default off.
- Added config to make view finder also record sounds & emit them at the tv. Default off
- Note This and last update will likely not work with mods that modify vista internals
- Good news is that thanks to the many internal changes this might be the last time this happens, as the whole point of
  the changes is providing mods a stable API to interact with vista internals instead of mixing in the shit out of it.
- If you are a mod author please use this API layer instead of mixins. If you feel some API is missing please make a PR
  because i can and will change internals for future improvements.