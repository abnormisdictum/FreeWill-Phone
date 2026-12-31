# Gjallarhorn Phone

Your phone and contacts app, made to work with [Alfodr Launcher](https://github.com/abnormisdictum/Alfodr-Launcher) and just as well without it. Messages open in your messages app.

Nothing leaves your phone through it. It uses the internet for one thing only, and only if you turn that on: to look on GitHub for a new version of itself. It shows and changes the contacts that Android keeps, so whatever syncs them, such as DAVx5, goes on as before.

## What it does

- **Favourites** as large photos, with buttons to call and to text. Hold one and carry it to change the order.
- **Filter** People by account, by group, or by both at once, also within a search.
- **Hold someone** for a menu: call, text, edit, share, join, move to another account, hide, delete.
- **People** as a list or a grid, by first or last name, with letters to slide along.
- **One card for each person**, also when several accounts and apps know them. Small print can say where each detail came from. Join and split cards as you like: every account keeps its own entry.
- **WhatsApp, Signal and other apps** on the card. The buttons open those apps.
- **Photos** from the gallery, the camera, a picture shared from another app, or what another app or account already has for them: move, zoom, turn, mirror, and five shapes.
- **Calls**, once you make it your phone app: a keypad that finds people by number or by the letters on the keys, recent calls, a call screen that fills with the person's photo and takes its colour from it, with ready answers by text, mute, speaker, hold, a second call and joining both. With two SIMs, a button beside the number starts on the one set in Android's settings; a tap takes the other for one call, and holding it leads to Android's page to change the default. Voicemail stays with your phone company; the app only calls it.
- **Undo** for 30 days, whoever made the change.
- **Updates** when you want them: it looks as often as you choose, from every 15 minutes to every 5 days, and you install a new version with a tap or leave it for a day. Android only takes an update signed with the same key.
- **A debug log** in Settings, with every step in it if you turn on *Verbose*. It stays on the phone until you share it, and phone numbers are left out.
- Six themes and eight accent colours, on phones and tablets, upright and sideways.

## What the launcher may do

Nothing, until you switch it on under the orange ring. Each ability has a switch of its own, and so has each account. One person can be kept from it on their card. With the calls switches it can see missed calls, your call history as far back as you choose, and your SIM cards, and it can call, answer, hang up, decline with a text and block a number; these work once this is your phone app. It never dials codes with \* or #. One switch at the top turns all of it off and keeps your choices.

Before the assistant changes something, calls or sends, this app asks you. It writes the question itself, from what it found and not from what the assistant said, and the launcher shows or speaks it. Your yes comes back with a code that works once, for five minutes, for exactly that. Before the assistant reads your contacts or calls, the app asks once per chat, every time or never, as you choose. What is switched off is answered with "Access denied". *What it did* lists every question, your answer and what came of it. When you change a switch, the app tells the launcher.

The two talk from app to app on the phone, in [MCP](https://modelcontextprotocol.io)'s message format. There is no server and no open port. The app answers only Alfodr Launcher, which it knows by its signing certificate, and only while the phone is unlocked.

With *Someone calls* or *I missed a call* switched on, the app tells the launcher so at once, with the name but never the number. While someone calls a locked phone, the launcher can read who it is and pause the ringing, answer or decline that call, and nothing else. A paused phone rings on by itself after 12 seconds, and can't be paused any more 45 seconds after the first pause.

## Making it your phone app

Tap *Choose Gjallarhorn Phone* under Recent or Keypad. From Android 15 on, Android first says that this is restricted, as it does for every app that didn't come from a store. Then open Android's app info for Gjallarhorn Phone, tap the three dots at the top, choose *Allow restricted settings*, and try again. Android itself keeps handling emergency calls.

## The code

`app` is the orchestrator: it starts the modules, passes events to them and handles their errors. Each folder in `modules` is one feature that knows only `contracts`, the words they share.

| Module | Does |
|---|---|
| `contacts` | Reads and changes Android's contact storage |
| `finding` | Finds, sorts and compares people |
| `editing` | Turns a card into a form, and the form into changes |
| `photos` | Loads pictures and cuts photos out of them |
| `drawing` | Draws every page |
| `calls` | Makes calls, and passes on what is done in them |
| `ringing` | Pauses the ringing while the launcher asks, for 45 seconds at most, and rings on |
| `log` | Reads the list of calls and takes lines out |
| `blocking` | Blocks numbers in Android's own list, and unblocks them |
| `alerts` | Shows Android's notification of a call |
| `links` | Opens other apps |
| `undo` | Keeps how to take changes back |
| `settings` | Keeps your choices |
| `door` | Lets the launcher's messages in |
| `security` | Checks who asks, and what they may see |
| `mcp` | Reads and writes the messages |
| `tools` | Says what the launcher can ask for, and words the questions and answers |
| `consent` | Keeps the codes for your yes, and which chat may read |
| `announcing` | Remembers that the launcher listens, and hands it the news |
| `diary` | Lists what the launcher did |
| `logbook` | Notes what the app does and what goes wrong, for you to share |
| `github` | The only way to the internet, and only to GitHub |
| `updates` | Reads which version is the newest, and hands its APK to Android |

```
./gradlew test :app:lintRelease :app:assembleRelease
```

builds and tests everything. `checkRules` runs with it, and fails the build when code outside `github` uses the network or when a module uses another one. The tests of `drawing` leave a picture of every page in `modules/drawing/build/pages`.

These tests use a real contact storage and **delete every contact**, so run them on an emulator only:

```
./gradlew :app:connectedReleaseAndroidTest -PwithTests
```

## License

[GPL-3.0](LICENSE). What it is built from is in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
