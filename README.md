<div align="center">

<img src="docs/images/icon-256.png" width="80">

# LittleBigPlanet PS Vita for the AYN Thor

**Native on the AYN Thor, with both screens. No emulator.**

**English** · [Português](README.pt-BR.md)

<img src="docs/images/hero.jpg" alt="The game on the Thor: Sackboy on the train on top, the felt rear touch pad on the bottom screen" width="70%">

</div>

## Contents

- [Download](#download)
- [What's better than an emulator](#whats-better-than-an-emulator)
- [AYN Thor models](#ayn-thor-models)
- [How to install](#how-to-install)
- [Controls](#controls)
- [Credits and license](#credits-and-license)

## Download

| You have | Download |
|:--|:--|
| **Only the Thor** | [LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk). It converts your game by itself |
| **The Thor and a Windows PC** | [LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk) and [the Windows converter](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-Windows.zip) |
| **The Thor and a Mac** | [LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk) and [the Mac converter](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-macOS.zip) |

You need your own copy of the game, **European version** (PCSF00021), with its **1.22 update**. **No game files are included**: the `.apk` has nothing of the game, and asks for your copy when it opens.

## What's better than an emulator

- 🎮 **Native code**: the Vita game translated to ARM ([Nativ](https://github.com/TheLostPantheon/nativ)). 30 fps, the game's own rate.
- 🖥️ **Twice the Vita's resolution** on the top screen, filling all of it.
- 📱 **The rear touch pad is the bottom screen**, a piece of felt in the game's handmade style. Or hold **L2** and touch the top screen.
- ⏳ **No long freezes**: effects are prepared while the game loads, and kept, so each place does it once. If something must wait, an animated cardboard scene shows instead of a frozen picture.
- ⏩ **Skip the talking**: films and cutscenes end by themselves.
- 🌍 **13 languages, text and voices**, changed in the settings, which follow them too: English, French, German, Italian, Spanish, Portuguese, Dutch, Russian, Polish, Swedish, Danish, Norwegian and Finnish.
- ⚙️ **Settings** on the bottom screen: resolution, sharpness, FPS, volume, buzz.
- 🧵 **Straight to playing**: no sign-in, no online.

<img src="docs/images/loading.jpg" alt="The loading picture: a handmade cardboard scene" width="60%">

## AYN Thor models

| Model | Chip | RAM | Status |
|:--|:--|:--|:--|
| **Thor Max** / **Pro** / **Thor** | Snapdragon 8 Gen 2 | 16 / 12 / 8 GB | 🟢 Tested on a Thor Pro: 30 fps at 2× |
| **Thor Lite** | Snapdragon 865 | 8 GB | 🟡 Not tested on one yet. If it runs slowly, lower **Resolution** in the settings |

Tested on the first levels so far. The first visit to a level can have short pauses.

## How to install

**First, put your four files in one folder.** Converting needs the internet, once; playing doesn't.

| File | What it is |
|:--|:--|
| The game, `.pkg` | Your own copy, European version |
| The update, `.pkg` | Version 1.22 |
| `work.bin` or `.rif` | Your copy's licence, from your own Vita |
| `PSVUPDAT.PUP` | The Vita's system software, from PlayStation's site (3.74) |

### Only on the Thor (Android)

1. Copy that folder into the Thor's **Download** folder.
2. Install **[LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk)** and open it. If Android asks, allow installing apps from that source.
3. Tap **Choose folder** and pick yours (the folder itself: Android doesn't allow all of Download). It converts the game, once: about 25 minutes on a Thor Pro. Keep it open, charging, with 10 GB free. If it closes halfway, open it again and it goes on.
4. Tap **Play**. The folder in Download can be deleted.

### With a Windows PC

1. Download **[the Windows converter](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-Windows.zip)** and unzip all of it. Nothing to install.
2. Open its **converter** folder, double-click **LittleBigPlanet Converter.bat** and choose the folder with your files. It takes 10 to 30 minutes, 7 GB free.
3. **LittleBigPlanet for the Thor** appears in your folder. Copy the `PCSF00021` inside it into the Thor's **Download** folder (USB cable).
4. On the Thor, install **[LittleBigPlanet.apk](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet.apk)**, open it and pick the `PCSF00021` folder.

### With a Mac

The same, with **[the Mac converter](https://github.com/aynthor-recomps/littlebigplanet-vita/releases/latest/download/LittleBigPlanet-Converter-macOS.zip)** and **LittleBigPlanet Converter.command**. It needs Python: `brew install python@3.12` ([Homebrew](https://brew.sh)).

<details>
<summary>Windows or the Mac blocks the converter</summary>

It has no paid certificate. Windows: **More info** → **Run anyway**. Mac: System Settings → Privacy & Security → **Open Anyway**.

</details>

<details>
<summary>Android won't install the .apk over an older version</summary>

Versions 1.0 and 1.1 were made on your own computer, with another signature: uninstall the old one first. Its saves go with it. From 1.2 on, updates install over.

</details>

> [!WARNING]
> The converted game holds code from your copy: keep it to yourself.

## Controls

| Thor | In the game |
|:--|:--|
| Buttons, sticks, D-pad | As on the Vita (the lower face button is ✕) |
| L1 / R1 | L / R |
| Top screen | The Vita's touch screen |
| Bottom screen, or **L2** + top screen | The rear touch pad |
| The red cog, bottom screen, or **Select + Start** | Settings (the game pauses) |

## Credits and license

Made with [Nativ](https://github.com/TheLostPantheon/nativ) by TheLostPantheon; its Android side comes from [doa5-v-arm](https://github.com/hjcoggan/doa5-v-arm) by hjcoggan. This port adds the Thor's side ([nativ/](nativ), [patches/](patches)) and the [converter](converter). Also everyone in [THIRD_PARTY.md](THIRD_PARTY.md).

License: [GPL-2.0 or later](LICENSE). Build it yourself: [docs/BUILD.md](docs/BUILD.md).

LittleBigPlanet belongs to Sony Interactive Entertainment. Part of [AYN Thor Dual-Screen Games](https://github.com/aynthor-recomps/aynthor-dualscreen-recomps). Not affiliated with Sony or AYN.
