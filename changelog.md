- added projector reflectivity logic meant to mimic real life somewhat
- This means projecting on black gives the worst image quality instead of the best. White is the new best as one might
  expect
- This works by sampling abledo of the underlaying geometry
- Projector brightness was increased to compensave. you might want to tweak this.
- Fixed a reentrancy /recursion issues, only triggered by projectors on sable stuff 
