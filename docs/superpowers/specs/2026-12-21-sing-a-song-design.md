# Sing a song: design

## Intent
An unofficial Android app for customizing and fine-tuning the sound of JBL
products. The owner has a JBL Xtreme 3, so that is the first supported and
tested product. The reason for wanting it has not been stated; our reading is
finer control over sound than they have today.

## Goals
- **Pick your JBL:** choose a model from a list; the app remembers it. The
  Xtreme 3 is first.
- **Tune it:** a 10-band equalizer plus Bass, Vocals and Treble sliders,
  applied to music from players that allow it. When a player or phone does not
  cooperate, the app says so.
- **Profiles:** several per product (e.g. "Xtreme 3, outdoors"), switched
  automatically when that product connects.
- **Safe limits:** boosts up to 4 dB are really louder; only the part above that
  lowers the overall level, and a limiter holds back peaks. (Changed after the
  owner heard version 0.1, where boosting vocals only made the rest quieter.)

## Non-goals (first version)
iPhone, accounts, an "A or B?" listening test (proposed, then dropped by the
owner), and changing settings stored on the speaker itself
(lights, PartyBoost, firmware).

## Anti-goals
- Claiming an adjustment is active when it is not.
- Looking like an official JBL app. No JBL logos; the app is labelled unofficial
  and "JBL" appears only to describe compatible products.

## Constraints
- We found no official way for outside apps to change settings on JBL products.
- Android offers per-player audio effects only when the player announces its
  audio session, and support varies by phone.

## Approaches
1. **Tune sound on the phone (picked).** Works with any model; cannot change
   settings on the speaker.
2. **Send commands to the speaker.** Goes deeper, but needs each model's private
   Bluetooth commands worked out and can break with firmware updates.

The owner accepted approach 1 as proposed, and decided the name (now "Sing a song", first sing-a-song),
the platform (Android only for now) and the first product (Xtreme 3).

## Left to the builder
Language, libraries, visual design, band frequencies and storage.
