# Online play: how it works

**English** · [Português](ONLINE.pt-BR.md) · [Back to the README](../README.md#play-online)

The step-by-step guide is in the [README](../README.md#play-online). This page is for the curious, and for whoever needs to open a port by hand.

## Contents

- [How two games find each other](#how-two-games-find-each-other)
- [Every Online setting](#every-online-setting)
- [Ports](#ports)
- [Opening the port yourself](#opening-the-port-yourself)
- [When it can't connect](#when-it-cant-connect)
- [What is shared, and with whom](#what-is-shared-and-with-whom)

## How two games find each other

- **On the same network:** each game calls out on the local network every second (UDP 36580, multicast group `239.255.86.80`), and the others answer. It calls on every network the device is on (a VPN doesn't hide the home one); while nobody is connected it also says hello to each address of the home network (UDP 36581), for Wi-Fi or firewalls that block the call. Nothing leaves the house.
- **Over the internet:** each game announces itself on the **BitTorrent DHT**, a big public directory that many programs use to find each other, under a key made from the game's ID. Then it asks the DHT who else announced there. When two games learn about each other, both send packets to each other at the same moment. That opens a door in both routers ("hole punching").
- **A friend's address:** the game also sends packets straight to every address typed in **Friend's address**, every 2 seconds, until one answers.
- **The router's port:** with **Open my router's port by itself** on (the default), the game asks the home router to forward its port (UPnP), while internet play is on. With the port forwarded, other games reach yours directly, even from networks where hole punching fails.

Once two games are linked, everything between them goes over that link: the room search, Dive In, and the game itself. There's no server of ours or of Sony's: the Community menus are answered by your own device.

## Every Online setting

| Setting | Thor | PC | What it does | When |
|:--|:--:|:--:|:--|:--|
| **Play over the internet** | ✅ | ✅ | Off: only players on your network. On: also on the internet (DHT) | At once |
| **Room code** | ✅ | ✅ | Only players with the same code (letters and digits, up to 16, case doesn't matter) see each other. Empty: you see everyone else with no code | At once |
| **Your name** | ✅ | ✅ | What the others see. Empty: a made-up one, like `ntv_5JH962` | Next start |
| **ntv_ before my name** | — | ✅ | On (default): `ntv_` + up to 10 letters, as on the Thor. Off: just your name, up to 14. Only a label: not needed to play together | Next start |
| **Names above the Sackboys** | ✅ | ✅ | The others' names over their Sackboys. Off on the Thor: tap **L** to see them | At once |
| **Your address** | ✅ | ✅ | Your public address and port, as the internet sees them. Thor: under **Address and router** | Live |
| **Friend's address** | ✅ | ✅ | `address:port`, several separated by commas. The game keeps calling them | At once |
| **Open my router's port by itself** | ✅ | ✅ | UPnP, while internet play is on. Next to it: *asking the router…*, *open*, or *the router didn't allow it* | At once |

## Ports

| Port | What for |
|:--|:--|
| **UDP 36581** | Everything between two linked games. If another copy on the same machine has it, the next one up (36582…) |
| **UDP 36580** | Finding each other on the local network (multicast `239.255.86.80`) |

The router may show your game on another outside port (for example `17465`): that is normal, and **Your address** already shows the outside one.

## Opening the port yourself

Only needed when it can't connect and the router said no to **Open my router's port by itself**.

1. Find your device's local address. On Windows: `ipconfig`, the IPv4 line (e.g. `192.168.1.20`). On the Thor: Android settings → Wi-Fi → your network.
2. Open your router's page (often `192.168.1.1` or `192.168.0.1`), and look for **Port forwarding**, **Virtual server** or **NAT**.
3. Forward **UDP 36581** to that local address, port **36581**.
4. Better still, give the device a fixed local address in the router (**DHCP reservation**), so the rule keeps working.

On the PC, the game's `settings.ini` (in the **LittleBigPlanet** folder, with the game closed) also takes:

| Line | What it does |
|:--|:--|
| `online_port = 40000` | Use another port (then forward that one) |
| `online_upnp = 0` | Never ask the router to open a port |
| `online_peers = 203.0.113.7:36581` | The same as **Friend's address** |

## When it can't connect

Hole punching works with most home routers. It fails when **both** players are behind a router that picks a new outside port for every destination. That's common on **mobile data (4G/5G)** and on some providers' shared addresses (**CGNAT**). Then one of the two needs a forwarded port (by itself or by hand), or a regular home connection.

A firewall that drops UDP blocks it too. On Windows, allow **LittleBigPlanet** in *Allow an app through Windows Firewall*.

## What is shared, and with whom

- **Everything between two games is encrypted** (X25519 keys, XChaCha20-Poly1305). Nobody in between can read it, and no game can pass for another.
- **On the DHT:** your public address and port, under the game's key, while internet play is on. Anyone who looks up that key can see it, as with any game that connects players directly. Your name and room code never go there.
- **To the players you link with:** your name and your room code.
- **To Sony:** nothing.
- **The router:** with **Open my router's port by itself** on, port 36581 of your device is reachable from the internet while the game plays online. The game only answers sealed packets there. The forward is removed when the game closes, or after an hour if it crashes.
