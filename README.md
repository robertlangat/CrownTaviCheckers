# CrownTave – Checkers

An original Android checkers game, fully playable offline, with **12 rule sets**, a **10-level computer opponent**, **local pass-and-play**, an optional **Helper**, a searchable **rules guide**, **seven themes**, and **two board views** (Vertical 2D and Horizontal 3D).

| | |
|---|---|
| Application ID | `com.crowntave.checkers` |
| Min / target SDK | 24 (Android 7.0) / 35 (Android 15) |
| Language / UI | Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Material 3 |
| Build | Gradle 8.10.2 (wrapper), Android Gradle Plugin 8.7.3, Kotlin DSL, JDK 17 |
| Permissions | INTERNET, ACCESS_NETWORK_STATE, AD_ID (added by the AdMob SDK, used only for ads) |

## Project layout

```
core/   Pure-Kotlin module (no Android): rules engine, computer opponent, Helper,
        save format, match/session controller, theme palettes, 3D camera math, rules guide.
        Unit-tested on the JVM.
app/    Android app: Compose screens, 2D/3D board renderers, sound, settings, auto-save.
```

The board, the computer opponent and the Helper all call the same `MoveGenerator.legalMoves()`, so they can't disagree about what is legal.

## Build

Requirements: JDK 17 and the Android SDK (Android Studio Ladybug or newer, or the command-line tools with platform 35). Set `sdk.dir` in `local.properties` or `ANDROID_HOME`.

```bash
./gradlew :core:test            # rules, AI, save/resume, theme-contrast and 3D-touch tests
./gradlew :app:assembleDebug    # -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:bundleRelease    # -> app/build/outputs/bundle/release/app-release.aab
./gradlew :app:connectedDebugAndroidTest   # on-device smoke tests (themes × views, recreation)
```

Install the debug build on a device: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

The GitHub Actions workflow in `.github/workflows/android.yml` runs the tests and builds the debug APK and the unsigned release App Bundle on every push. It uploads both as build artifacts and writes their byte sizes to the job summary.

Release builds enable R8 code shrinking (`isMinifyEnabled`) and resource shrinking (`isShrinkResources`), and keep only English resources. The app ships no image or audio files: the board, pieces and launcher icon are drawn in code or as vector paths, and the sounds are synthesised on the device.

## Signing for Google Play

No keys or passwords are committed (`*.jks`, `*.keystore` and `keystore.properties` are in `.gitignore`). The release signing config reads four values from Gradle properties or environment variables. If they are absent, `bundleRelease` produces an unsigned bundle.

1. Create an upload key once, outside the repository:
   ```bash
   keytool -genkeypair -v -keystore ~/keys/crowntave-upload.jks -alias upload \
           -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Put the values in `~/.gradle/gradle.properties` (user-level, never in the repo):
   ```properties
   CROWNTAVE_KEYSTORE=/home/you/keys/crowntave-upload.jks
   CROWNTAVE_KEYSTORE_PASSWORD=…
   CROWNTAVE_KEY_ALIAS=upload
   CROWNTAVE_KEY_PASSWORD=…
   ```
   In CI, set the same names as encrypted secrets and export them as environment variables, decoding the keystore from a base64 secret into a temporary file.
3. Run `./gradlew :app:bundleRelease` and upload `app-release.aab` in Play Console. Enrol in **Play App Signing**: Google holds the app signing key and your keystore is only the upload key.
4. Back up the upload keystore and its passwords. If you lose them, you'll need to ask Google for an upload-key reset.

## Rule sets implemented

Each variant is a `RulesSpec` in `core/.../Variant.kt`. Coordinates: a1 is the lower-left square from Light's side.

| Variant | Board / men | First | Men capture back | Kings | Capture choice | Promotion during a capture |
|---|---|---|---|---|---|---|
| American (English draughts) | 8×8, 12 | Dark | No | Short | Free | Crowned, move ends |
| Russian (Shashki) | 8×8, 12 | Light | Yes | Flying | Free | Crowned, continues as king |
| Brazilian | 8×8, 12 | Light | Yes | Flying | Most pieces | Only if the move ends there |
| International (Polish) | 10×10, 20 | Light | Yes | Flying | Most pieces | Only if the move ends there |
| Spanish | 8×8 mirrored, 12 | Light | No | Flying | Most pieces, then most kings | Crowned, move ends |
| Italian | 8×8 mirrored, 12 | Light | No (men can't take kings) | Short | Most pieces → with a king → most kings → king met first | Crowned, move ends |
| Thai (Makhos) | 8×8, 8 | Dark | No | Flying; lands directly behind; pieces removed at once | Free | Crowned, move ends |
| Turkish (Dama) | 8×8 all squares, 16 | Light | No (orthogonal forward/sideways) | Flying orthogonal | Most pieces; no 180° turn; removed at once | Continues as a man, crowned at the end |
| Czech | 8×8, 12 | Light | No | Flying | King must capture if it can | Crowned, move ends |
| Pool (American Pool) | 8×8, 12 | Dark | Yes | Flying | Free | Only if the move ends there |
| Ghanaian (Damii) | 10×10 mirrored, 20 | Light | Yes | Flying | Free | Only if the move ends there |
| Nigerian (Drafts) | 10×10 mirrored, 20 | Light | Yes | Flying | Free | Only if the move ends there |

All variants: captures are compulsory. A capture sequence must be completed, and a flying king that can keep capturing must land where it can. Pieces are removed at the end of the move (the "Turkish strike") except in Thai and Turkish. You lose when you have no legal move. Threefold repetition is a draw. Variant-specific draw counters are in `RulesSpec`: king-only moves without a capture, and lone-king endings. Damii adds "a player left with a single piece loses". Turkish adds "one piece each is a draw".

### Sources

- FMJD – *A Guide to Checkers Families and Rules* (S. Ratrout, 2018): https://www.fmjd.org/downloads/variants/Checkers_families_and_rules_28-9-2018.pdf (used for every variant, and the main source for Damii and Nigerian Drafts)
- American: https://en.wikipedia.org/wiki/English_draughts (WCDF/ACF rules)
- Russian: https://en.wikipedia.org/wiki/Russian_draughts · https://mindsports.nl/index.php/the-pit/594-russian-draughts
- Brazilian: https://en.wikipedia.org/wiki/Brazilian_draughts · FMJD draughts-64 rules: https://www.fmjd.org/downloads/64cb/Official_Rules_of_the_game_in_64_classic_draughts.pdf
- International: FMJD (https://www.fmjd.org) · https://playstrategy.org/variant/international · https://en.wikipedia.org/wiki/International_draughts
- Spanish: https://ludoteka.com/games/spanish-draughts/rules
- Italian: https://en.wikipedia.org/wiki/Italian_draughts
- Thai: https://mindsports.nl/index.php/arena/draughts/500-thai-checkers · Jocly rules page
- Turkish: https://www.ludoteka.com/games/turkish-draughts/rules · https://en.wikipedia.org/wiki/Turkish_draughts · Turkish federation (TÜDAF) rules
- Czech: https://en.wikipedia.org/wiki/Czech_draughts
- Pool: APCA rulebook (via https://rulespal.com/pool-checkers/rulebook) · https://www.ludoteka.com/pool_checkers.html
- Damii and Nigerian: FMJD guide above · https://en.wikipedia.org/wiki/Draughts (national variants table) · https://mats-winther.github.io/bg/checkersvariants.htm

### Unresolved or simplified rules (flagged rather than guessed)

These choices also appear in the app under **Rules guide → Implementation notes**.

- **Ghanaian Damii – huffing.** The sources disagree. Wikipedia: a king that overlooks a capture is forfeited. FMJD guide: huffing is enforced, with no detail on men. The app's huffing option is **off by default**, and with it off all captures are compulsory. With it on, a **king** may skip a capture and is removed at once, while men's captures stay compulsory. The rule for a man that skips a capture was not confirmed, so it isn't implemented.
- **Nigerian Drafts – first move and huffing.** The FMJD guide allows either colour to start; the app uses Light. Optional huffing removes the piece that skipped a capture (automatically, not at the opponent's choice).
- **Damii and Drafts – draws.** No federation draw count was found. The app uses threefold repetition and 25 king-only moves per side without a capture.
- **Thai – first move.** FMJD says Black; Jocly and MindSports say White. The app uses Dark. No authoritative draw count was found (same generic rule as above).
- **Pool – crowning mid-capture.** One secondary source says the man is crowned and stops. The app follows the APCA rulebook: the man continues as a man and is crowned only if the move ends on the king row.
- **Czech and Italian – draw counts** were not confirmed (generic rules used). **Spanish**: the 3-kings-vs-1 13-move rule omits the main-diagonal condition. **International**: the shorter 2-vs-1-king limit is folded into the 16-move limit. **American**: the 40-move rule is applied automatically instead of on a claim.

## Computer opponent

Negamax alpha-beta with iterative deepening, a transposition table (Zobrist hashing), capture-sequence extension at the horizon and a material/positional evaluation. Every level uses the same legal moves. The levels differ in search depth (1 → 20 plies), time budget (150 ms → 2.5 s), evaluation terms, random-move chance (50% at level 1 → 0 from level 7) and score noise.

The search runs on `Dispatchers.Default`. Each search carries a generation number, and starting a new match, undoing or replacing the position cancels it. A late result is discarded, so it can't change the board. If the app is killed while the computer is thinking, resuming starts its search again from the restored position.

Measured on 40 tactical positions (American, Russian, International, Turkish) at 25% of the normal time budgets, from `AiTest.strongerLevelsSolveMoreTactics`:

| Level | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| Solved | 10% | 13% | 78% | 85% | 88% | 95% | 95% | 95% | 95% | 95% |

Level 8 against level 2 (American, Russian and Brazilian, both colours): 6 / 6 points.

## Save and resume

The match is saved to `filesDir/current_match.txt` (atomic write) after **every accepted move or single jump** and when the match ends. The save holds the variant, mode, human side, level, huffing, every move, and the taps of any unfinished multi-jump. Replaying it reproduces the board, turn, history, last move and all draw counters exactly. **Continue** restores it after the app is closed, after Android kills the process or after a reboot. If the process dies while the game screen is open, the match comes straight back. Rotation, theme changes and board-view switches keep the same in-memory match. Starting a new game asks for confirmation when it would replace an unfinished match.

## Feature checklist

- [x] 12 variants, each a separate choice on the New Game screen
- [x] One rules engine shared by the board, the computer and the Helper; orthogonal moves for Turkish
- [x] Vs computer with 10 levels, choice of side; local two-player with optional flip after each turn
- [x] Tap to select and tap to move, step by step through multi-jumps; clear turn, selection, destinations, required captures and result
- [x] Helper: highlight movable pieces, explain why a capture is required, suggest a move (separate from playing it), guidance through multi-jumps
- [x] Searchable rules guide with small board examples (verified against the engine by tests)
- [x] Settings to turn off hints and legal-move highlights
- [x] Auto-save after every move or jump, Continue, process-death and mid-multi-jump resume
- [x] Themes White, Dark, Light, Grey, Gold, Art and Black; contrast-checked; shape cues as well as colour (dot vs ring-and-cross destinations, "!" badge, corner ticks on the last move, ✕ on pieces being captured)
- [x] Vertical 2D and Horizontal 3D views sharing one match state; perspective touch mapping tested
- [x] Original sounds for move, capture, crowning and match end, with a mute switch
- [x] Playable offline; R8 and resource shrinking for release
- [x] AdMob banner and between-match interstitial, with GDPR/UK consent

## Tests

`./gradlew :core:test` runs 78 JVM tests:

- `VariantRulesTest`: legal and illegal moves, compulsory captures, tie-breakers (majority, Spanish quality, Italian priorities, Czech king-first), promotion timing, multi-jumps, wins (all captured, blocked, Damii single piece) and draws (repetition, king-move limit, lone-king limit, Turkish one-each) for all 12 variants. It includes positions where variants must produce different legal moves, and perft checks (English 7361 at depth 5, International 4265 at depth 4).
- `MatchAndSaveTest`: save and resume midway through a multi-jump in every variant, round trips, corrupt saves, two-player alternation, the tap flow.
- `GameSessionTest`: all 10 levels selectable with legal computer moves, stale searches cancelled on match replacement and undo, resume of the computer's turn after process death, mid-jump resume in a fresh session, Helper hint and explanation.
- `AiTest`: legal play in every variant (including huffing modes), the strength table above, cancellation latency.
- `GuideThemeViewTest`: every rules-guide example against the engine, guide search, theme contrast (≥ 3:1 for pieces and markers on dark squares), 3D projection round-trip and tap-to-square mapping.

`app/src/androidTest` contains on-device smoke tests: every theme in both views, and a match surviving activity recreation.

## Ads (AdMob)

| | ID |
|---|---|
| App ID | `ca-app-pub-8306955081407788~9630338073` (manifest, via `manifestPlaceholders`) |
| Banner | `ca-app-pub-8306955081407788/6984652576` (release builds) |
| Interstitial | `ca-app-pub-8306955081407788/8344342415` (release builds) |

**Debug builds use Google's official test ad units**, so you can view and tap ads while testing without risking invalid-traffic penalties on your AdMob account. Release builds (`assembleRelease` / `bundleRelease`) use the real units. The IDs are `buildConfigField`s in `app/build.gradle.kts`.

- **Placement:** an anchored adaptive banner at the bottom of the Home and Game screens, below the controls and away from the board. An interstitial shows only when the player leaves a **finished** match (Rematch, New game or Menu), never during play, and at most once every 3 minutes.
- **Consent:** Google's User Messaging Platform shows the consent form where the law requires it (EEA, UK, Switzerland). Ads are requested only after `canRequestAds()` is true. Settings shows **Ad privacy options** when the player needs a way to change their choice. Create and publish a GDPR message under **AdMob → Privacy & messaging** for the form to appear.
- **Offline:** the game never waits for ads. Without a connection the ad slots stay empty.
- **Before publishing:** add `app-ads.txt` to your developer website. In Play Console, answer the Ads and Data safety questions: the app contains ads, and the AdMob SDK collects the advertising ID and device information. Code: `Ads.kt` and `ui/AdBanner.kt`.

## Assets and licences

All artwork is original to this project. The launcher icon is a vector drawable, and the board, pieces, crowns and markers are drawn with Compose Canvas. The four sound effects are synthesised at runtime in `SoundEngine.kt` from sine tones and filtered noise. No third-party images, fonts or audio are included. Runtime libraries: AndroidX, Jetpack Compose and kotlinx.coroutines (Apache 2.0), plus the Google Mobile Ads SDK and the User Messaging Platform (Google terms).
