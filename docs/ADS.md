# Advertising

## What is implemented

* **Network:** Google AdMob (`play-services-ads`) plus Google's consent SDK (UMP).
  AdMob is a Google Play **Families self-certified** ad network, a requirement if your target
  audience includes children.
* **Format:** one **anchored adaptive banner** in a fixed slot at the bottom of every screen.
  * The slot's height is **reserved before the ad loads**, so buttons and tiles never jump under the
    player's finger. Layout shifts are a classic cause of accidental clicks.
  * There is a 28dp gap plus a label row between the puzzle tiles and the banner, and no game buttons sit next to the ad.
  * The ad is labelled "Advertisement".
  * A single ad view lives for the whole app session. Navigating between screens does not reload it.
* **No interstitials, no rewarded ads, no app-open ads.** Nothing interrupts a level.
  Hints are earned through play (three-star clears), not by watching ads.
* **Child safety on every request** (`ads/Ads.kt`):
  * `TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE` (COPPA)
  * `TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE` (GDPR)
  * `MAX_AD_CONTENT_RATING_G`
  * As a result, only **non-personalized** ads are served.
* **No Advertising ID:** the `AD_ID` permission is removed in `AndroidManifest.xml`.
* **Consent:** UMP is queried at startup. With the under-age tag set, no consent form is shown.
  Ads start only when `canRequestAds()` is true.
* The game never waits for ads. If ads fail (offline, no fill), the empty slot simply stays blank.

## Setting your real AdMob IDs

1. Create an AdMob account → **Apps → Add app** (Android). Link it to your Play listing after publishing.
2. **App settings → Families / child-directed:** configure the app as directed to children (or mixed audience)
   to match your Play Console *Target audience* answers.
3. **Blocking controls:** consider blocking sensitive categories; the G rating is already enforced in code.
4. Create an **ad unit → Banner**.
5. Put the IDs in `~/.gradle/gradle.properties`. This keeps them out of the repository:

   ```properties
   oddoneout.admobAppId=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY
   oddoneout.admobBannerId=ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ
   ```

   Without them, builds use Google's official **test** IDs, which are safe for development.
6. Publish an **app-ads.txt** file on the developer website listed in your Play Console
   (AdMob → Apps → app-ads.txt shows the exact line).

**Never tap live ads on your own device.** Use debug builds (test IDs) or register your phone as a
test device in AdMob.

To build without any ads, for example for a school edition:

```bash
./gradlew bundleRelease -Poddoneout.adsEnabled=false
```

(The SDK is still linked but never initialised. For a truly ad-free build, remove the two ads dependencies and
`ads/Ads.kt`, and replace `Ads.provider` with `NoAdsProvider`.)

## Switching or adding an ad network

All ad code is in `app/src/main/java/.../ads/Ads.kt` behind a small interface:

```kotlin
interface AdProvider {
    fun initialize(activity: Activity)
    val ready: StateFlow<Boolean>
    @Composable fun Banner(modifier: Modifier)
}
```

To use another network, implement `AdProvider` (for example `MyNetworkProvider`), and return it from
`Ads.provider`. The rest of the game is untouched. If your audience includes children, the network
**must** appear on Google's list of Families self-certified ads SDKs, and you must configure it for
child-directed, non-personalised, family-safe ads.

## If you ever add more ad formats

Follow these rules to stay within the Families policy and keep the game pleasant:

* Show full-screen ads only at **natural breaks**, for example after finishing a chapter, and never during a level,
  never on app launch, and never more often than every few minutes.
* Make close buttons clearly visible; no countdowns that trap players.
* Rewarded ads must be optional, clearly labelled, and the reward must be granted fairly.
* Re-check the Families "Ads and monetization" policy before shipping.
