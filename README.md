# Floating IPS

An Android port of Alcaro's [Floating IPS](https://github.com/Alcaro/Flips) (Flips) — a patcher for
IPS, BPS, and UPS files, aiming for a simple interface yet plenty of power under the hood.

## Features

- Creates the smallest BPS patches of any known tool in existence, and is faster than any other
  comparable creator.
- Creates the smallest IPS patches of any known tool in existence, too (but only a little smaller,
  Lunar IPS is quite good).
- Fully-featured GUI under Android using Material 3 components.
- Auto-detects the patch format (BPS, IPS, or UPS) directly from the file, no need to pick it
  manually when applying a patch.
- Can apply multiple patches to the same ROM, creating a huge pile of ROMs.

## Requirements

- Android 10 (API 29) or higher.

## Usage

The app has two modes, switched from the tabs at the top: **Apply patch** and **Create patch**.

### Applying a patch

1. Open the **Apply patch** tab.
2. Tap **Select ROM** and choose the original, unpatched file.
3. Tap **Select Patch** and choose the patch file. Its format (BPS, IPS, or UPS) is detected
   automatically from the file itself — if the file isn't a valid patch, you'll get a warning.
4. Tap **Save As** and pick where to save the patched result. A name is suggested for you, based
   on the patch's name and the ROM's file extension.
5. Tap **Apply** to generate the patched file at the location you chose.

### Creating a patch

1. Open the **Create patch** tab.
2. Tap **Select Original ROM** and choose the clean/source file.
3. Tap **Select Modified ROM** and choose the file with the changes you want to capture.
4. In the **Save As** card, pick the patch **format** (BPS or IPS — Flips doesn't support creating
   UPS patches) and then the destination. The suggested name is built from the modified ROM's name
   plus the chosen format's extension. If you change the format after already picking a location,
   the app tries to rename the file in place automatically.
5. Tap **Create patch** to generate the patch at the location you chose.

## Credits

- Alcaro (original source code)
- MegaPredator360
- VeroCasMu23

## License

Distributed under the GNU General Public License v3.0 — see [LICENSE-GPLv3.txt](LICENSE-GPLv3.txt)
for the full text.
