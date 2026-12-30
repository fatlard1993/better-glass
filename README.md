# Better Glass

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/better-glass"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

A window is one clear sheet, not a grid of frames. And glass you break no longer vanishes: it comes apart into shards that go back together as cracked glass.

![A row of glass in front of a brick wall: a clear glass wall, a light blue one under a band of tinted glass, a window of panes, and blocks and panes of cracked glass, each framed only round its outside edge](screenshots/glass-front.jpg)

## The few things worth knowing

- **The frame only goes round the outside.** Where glass meets the same glass, the edge between them is left off, for blocks and panes, every colour, and curves too.
- **Windows frost over at the edges in cold places**, thicker in the corners where it snows.
- **Glass broken without silk touch drops its shards**: nine from a block and four from a pane. Silk touch still takes the block whole.
- **Shards go back together as cracked glass**, which comes apart at a touch, and cracks further under you if you stand on it, until you fall through.
- **To have clear glass back, smelt it.**

## Learn more

- [Glass that joins up](docs/glass-that-joins-up.md): which edges are left off, curves and domes, which kinds join, the streaks, and frost.
- [Shards](docs/shards.md): what breaking glass drops, the cracked glass recipes, how cracked glass gives way, and smelting it clear.

## For server owners

### Pandorical

Better Glass runs server-side with [Fabric API](https://modrinth.com/mod/fabric-api), and [Pandorical](https://github.com/fatlard1993/pandorical) is required there: the server will not load this mod without it. The shards and their loot are the server's alone, so everyone gets them. Pandorical sends the joined glass models and the cracked glass blocks to clients.

**The Pandorical mod must be installed client-side.** The shards and cracked glass are a real registered item and block, new to the game, so a game without Pandorical cannot join a server running this mod.

### Mods that do the same job

Continuity joins glass into one pane too. It is listed as a conflict in this mod's manifest, so the loader says so at startup.

### Development

The map of the source and the art pipeline are in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
