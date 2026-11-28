# Detox

Personal Android app that tracks quitting things (nicotine pouches, cigarettes, vape, alcohol, sugar, caffeine, cannabis, social media, anything else).

- Live clean-time counter, money saved, units skipped, best streak, and life regained for cigarettes (11 min per cigarette, Shaw et al., BMJ 2000).
- Body recovery timeline per substance, written from public health sources (NHS, CDC, WHO, published studies). General information, not medical advice.
- Brain tab: where you stand against published relapse curves (top X%, risk of slipping in the next week), receptor or habit recovery, the expected withdrawal curve with your logged cravings, dopamine hits dodged, an illustrated using-vs-clean dopamine day and a dopamine size comparison. Every chart cites its source in the app.
- Around 70 achievements per tracker: streak, money, units skipped, cravings beaten, body milestones and specials.
- Craving SOS: 3-minute box-breathing timer, your own reason for quitting, a tip, and intensity and trigger logging.
- Charts: streak history, cravings per day and per hour, top triggers, and savings projection.

A slip restarts the streak. It keeps the money saved, the best streak and the unlocked achievements.

## Build

Same toolchain as `../workout`:

```sh
export JAVA_HOME=~/opt/jdk-17.0.21.1+2 ANDROID_HOME=~/Android/Sdk PATH=~/opt/jdk-17.0.21.1+2/bin:$PATH
./gradlew testDebugUnitTest assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Release builds are signed with `~/.android/debug.keystore`, so updates install over each other.
Data lives in Room (`detox.db`) and is included in Android's automatic Google backup.
