# Play Store Listing - Greywire Studio

Rewritten 2026-12-26 around what the app does today. The earlier text (still in
GreywireiPhone's `APP_STORE_LISTING.md`) said the app connects to Switchyard and
changes your pedals; it can't yet, and Google rejects listings that promise
features an app doesn't have. Add that back when roadmap 4.6 is built.

## App name (30 characters max)
Greywire Studio

## Short description (80 characters max)
Band recordings, set lists, lyrics and chat, all in one place for musicians.

## Full description (4000 characters max)
Greywire Studio keeps your band's work in one place: the recordings from practice, the set list for Friday, the half-finished lyrics and the conversation about all of it.

RECORDINGS
• Record practice on your phone, or upload an audio file
• Hear your bandmates' recordings, rate takes from 1 to 10 and leave comments
• Share a recording with a link

BANDS AND SET LISTS
• Create a band and invite your bandmates
• Build set lists together and drag songs into order
• Publish a page for your band with your story and featured songs

LYRIC LAB
• Save ideas before they get away
• Turn an idea into a song, section by section
• Write with collaborators

CHAT AND FRIENDS
• Chat rooms and direct messages, with photos and videos
• Find musicians and see their instruments and bands
• Block or report anyone who's out of line

GREYWIRE PEDALS
Own a Linework pedal from Greywire Studio? Claim it by serial number or QR code, and your membership has no limits.

You don't need a pedal to use the app. Free accounts have limits on recordings and bands. If you already have a Prosaurus account, sign in with the same username and password.

You must be 18 or older to use Greywire Studio.

## Category and contact
- App, **Music & Audio**, free
- Website: https://greywirestudio.com
- Privacy policy: https://community.greywirestudio.com/privacy
- Contact email: ask Dallas

## Images (`store/`)
| Play Console field | File |
|---|---|
| App icon (512 x 512) | `store/icon-512.png` |
| Feature graphic (1024 x 500) | `store/feature-graphic.png` |
| Phone screenshots (1080 x 1920) | `store/screenshot-1-*.png` to `screenshot-6-*.png`, in that order |

The people, band and songs in the screenshots are made up. `store/make-screenshots.py`
frames the raw ones in `store/raw` again if a caption changes.

## App content answers
- **Ads:** no.
- **Target age:** 18 and over only (the EULA and privacy policy require it).
- **App access:** sign in is needed, so Google needs a working test account on production (not made yet).
- **Content rating:** users can talk to each other and share photos, videos and audio; content can be reported and people blocked; no location sharing.
- **Foreground service (microphone):** keeps a recording the user started going while the screen is off. Google asks for a short video of it.

## Data safety answers
Worked out from the app's code and the Breakroom backend on 2026-12-26.

- Collects data: **yes**. Shares data with third parties: **no** (hosting, email, Firebase and OpenAI's moderation check act as service providers).
- Encrypted in transit: **yes**. Users can ask for deletion: **yes** (Profile, Settings; and a web address, see below).

| Data type | Required? | Why |
|---|---|---|
| Name | Required | Account, app functionality |
| Email address | Required | Account, app functionality |
| User IDs (username) | Required | Account, app functionality |
| Other personal info (bio) | Optional | App functionality |
| Other in-app messages | Optional | App functionality; fraud prevention, security (moderation) |
| Photos | Optional | App functionality |
| Videos | Optional | App functionality |
| Voice or sound recordings, music files | Optional | App functionality |
| Other user-generated content (lyrics, set lists, comments) | Optional | App functionality; fraud prevention, security (moderation) |
| App interactions (visits, features opened) | Required | Analytics |
| Device or other IDs (random visitor ID, push token) | Required | Analytics, app functionality |

Not collected: location, contacts, calendar, health, financial info (no purchases in the app), web history, crash logs.

## Before submitting
1. **Account deletion web address.** Google wants a page that works without the app.
2. **Privacy policy** describes the website; it doesn't mention the app, the microphone or push notifications.
3. **The app's own text:** Home says "Switchyard changes every Linework pedal on your board with one tap", which isn't possible yet.
4. **The paywall** says "subscribe at greywirestudio.com". Google's rules on this differ by country; check them, or build in-app purchase (1.11).
5. A production test account for Google's reviewers, and the recording video.
