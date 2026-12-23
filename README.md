# Brew Book 2.1 (Fabric, Minecraft 26.4.1)

Recipe books for the brewing stand, smithing table, anvil, stonecutter, loom and cartography table.
Status: the brewing logic is tested. The in-game code has NOT been compiled or run.

## 1. Build the jar on GitHub
1. Create a new repository on github.com.
2. Unzip this project and upload its contents, so that `build.gradle` is at the top of the repository.
3. Check that `.github/workflows/build.yml` is there. It is a hidden folder and uploads can skip it.
   If it is missing, choose **Add file > Create new file**, type that path as the name, and paste the file in.
4. Open the **Actions** tab and wait for the **build** run to get a green check.
5. Open the run and download `brewbook` under **Artifacts**. Unzip it to get `brewbook-2.1.0.jar`.

To build on your own computer instead, install JDK 25 and Gradle 9.8.0, then run `gradle build`.

## 2. Install on your game (required)
1. Run the Fabric installer from fabricmc.net/use: **Client** tab, Minecraft 26.4.1, Loader 0.20.1 or newer.
2. Download Fabric API for 26.4.1.
3. Open your `mods` folder:
   - Windows: press Win+R, enter `%appdata%\.minecraft`
   - macOS: `~/Library/Application Support/minecraft`
   - Linux: `~/.minecraft`
   Create `mods` if it is missing, and put both jars in it.
4. In the launcher, pick the Fabric 26.4.1 profile and play.

## 3. Install on a server (optional, for custom recipes)
1. Use a **Fabric** server for 26.4.1 (Paper and Spigot cannot load this mod).
2. Put the same Brew Book jar and Fabric API in the server's `mods` folder.
3. Restart the server.

Players without the mod are not affected. On servers without it, you see vanilla recipes.
Singleplayer needs only step 2 and picks up data pack recipes automatically.
Potions added by another mod need that mod on both the server and your game.

## Turning things on and off
- **Recipes** button: shows or hides the book (remembered).
- **Server / Vanilla** button: switches recipe sets (appears when a server shares recipes).
- Server owners: set `shareCustomRecipes=false` in `config/brewbook-server.properties`,
  then run `/reload`.

## Using the book
- Star or right-click a potion to pin it. Search `@ghast` for what an ingredient makes.
- The page arrows in a potion view switch between brewing routes.
- Yellow row: next step. Yellow ring: that ingredient in your inventory.

## Other stations
Click a recipe to see faded items in the slots. Click it again to clear them. `@item` searches by ingredient.
- Smithing: netherite upgrades and armor trims (server or data pack versions when shared).
- Stonecutter: every recipe the server has, with no server mod needed. Put a block in the input to see only its cuts, then click one to select it.
- Anvil: repair materials. Loom: banner pattern items. Cartography: zoom, copy, lock.
- The grindstone has no book.

## Limits
- Custom recipe types, and brewing recipes that match potions only by effects, are not listed.
- Recipes are told apart by item and potion, not by other item data.
