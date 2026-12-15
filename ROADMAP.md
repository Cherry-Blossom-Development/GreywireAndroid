# Greywire Roadmap

The feature plan for the Greywire Studio apps, agreed 2026-11-17. The work spans four projects, so this file tracks all of them in one place:

| Project | What it is | Where the work happens |
|---------|-----------|------------------------|
| **Backend** | `Breakroom/backend` (Express, MariaDB) | Either computer |
| **Web** | `Breakroom/frontend`, Greywire route table (community.greywirestudio.com) | Either computer |
| **Android** | `GreywireAndroid` (this repo) | Windows computer |
| **iPhone** | `GreywireiPhone` | Mac |

The Greywire apps include **only the music features** of Prosaurus, plus features that exist only in Greywire. Build a step on Android, then match it on iPhone. If the web community lacks the feature, add it there too.

Small loose ends (polish, dev notes) stay in `TODO.md`. Update this file as each step is done, so it stays the source of truth on both computers.

**Status key:** `done` · `wip` · `todo` · `n/a` (nothing needed in that project) · `?` (not yet checked)

## Where we left off (updated 2026-12-15)

**2026-12-15: Sessions extras (2.4) done on Android**, in three commits, each tried on the emulator against the test backend (decided with Dallas that day: comments on every session, Edit details with all four fields, Share on every session as on the web): 1. comments on the session screen, with replies one level deep and Delete on your own (`a7e60ea`); 2. Edit details on your own sessions: name, recording date, and band or instrument (`3ee785a`); 3. Share in the session screen's top bar, sending `https://community.greywirestudio.com/sessions/<id>` (`68f6db5`). No backend or web changes, so nothing to deploy. Test sessions (and their S3 files), comments and the test band deleted afterwards. With this, Phase 2 is done on Android except 2.3 (recording in the app). **For iPhone (2.4):** `GET`/`POST /api/sessions/:id/comments` (camelCase fields, `replies` nested; `parent_id` for a reply; 2000 characters), `DELETE /api/sessions/comments/:id` (author only); `PATCH /api/sessions/:id` changes only the fields sent (`name`, `recorded_at`, `band_id`, `instrument_id`; `""` or `0` clears); Share with the community link. **Next session: pick what's next**; the two questions for Dallas below are still open. **Stopped 2026-12-15:** everything committed and pushed (Breakroom and GreywireiPhone unchanged); test backend container stopped, emulator closed, Docker Desktop quit.


**2026-12-14: Chat extras (2.11) done on Android**, in four commits, each tried on the emulator against the test backend: 1. photos and videos show in messages, with a full-screen viewer and player (`51449cd`); 2. sending photos and videos (`d86b748`; a 4000x3000 photo arrived as 2048x1536); 3. edit, delete and report messages by long press (`406963f`); 4. rooms: invites, Add a room, Create a room, and the room menu with Invite, Edit, Delete and Leave (`ccbe0a1`). Tried: decline and accept an invite, leave an owner's room, join a discoverable room, create a room, invite (from friend requests and from Find), rename (and a taken name refused), delete, and leave then re-add a default room. No backend or web changes, so nothing to deploy. Test data removed afterwards (messages, their S3 files, the flag, the test rooms, and the `create_room` permission added to `breakroom_test` for the test). **Open for Dallas:** (1) who should be able to create rooms on Greywire? Creating needs the `create_room` permission, which `breakroom_test` doesn't even have; if nobody on production has it, Create a room never shows, on the web or in the app. (2) Still open: Prosaurus's own EULA and Privacy Policy don't say the account is shared with Greywire; fix them too? **Next session: pick what's next** (4 Sessions extras, 4.3/4.5 pedal features, release prep, or iPhone catch-up on the Mac, which now includes 2.11). **Stopped 2026-12-14:** everything committed and pushed (GreywireAndroid up to the roadmap commit; Breakroom and GreywireiPhone unchanged); test backend container stopped, emulator closed, Docker Desktop quit.

**For iPhone (2.11, 2026-12-14):** chat shows placeholders for photos and videos; match Android: images inline from `/api/uploads/<path>` (it redirects to S3) with a full-screen viewer, videos in a player; sending with a photo button (`POST /api/chat/rooms/:id/image`, part `image`, up to 10 MB, shrink photos first; `/video`, part `video`, up to 100 MB; the backend checks the file name's extension, so send a proper one); long-press menus for Edit/Delete (`PUT`/`DELETE /api/chat/rooms/:id/messages/:messageId`) and Report (`POST /api/moderation/flag`, `content_type: chat_message`; the message is hidden at once with no socket event, so drop it locally); and the room management above (`/invites`, `/rooms/discoverable`, `/rooms/:id/join`, `/rooms/:id/leave`, `POST /rooms` with `GET /api/auth/can/create_room`, `PUT`/`DELETE /rooms/:id`, `/rooms/:id/invite`).

**2026-12-13: 4.2 done and deployed** (Android and web; iPhone on the Mac, see the note below). Tried on the emulator against the test backend (testuser in the app, testadmin with curl): an unknown username in the Transfer dialog, an offer then Cancel, a request approved after confirming (the pedal moved, the empty state showed), a refused claim then Request a transfer (the owner isn't named), an offer received and accepted, a request declined, and Home's badge appearing and clearing. All passed; pedal A1 is back with testuser, and the test emails were deleted. Step 4: the EULA's section 3 now says to transfer the pedal from My Pedals, and that a buyer can ask the owner, with a review after 14 days (Breakroom `e73f24c`, GreywireAndroid `8002618`); the effective date stays December 11, 2026, as this only describes how a serial moves. **Deployed 2026-12-13** (Dallas said yes): migration 098 on production `breakroom`, the backend image built from Breakroom `e73f24c`, and the frontend (bundle `index-DEHMMwqP.js` on both sites). Rollback points: image `dallascaley/breakroom-backend:rollback-20261213` and `~/prosaurus-index.html.bak-20261213` on the server. Checked: `/api/auth/me` and `/api/greywire/transfers` answer 401 without a token, both sites serve the new bundle, the live EULA has the new wording. **Stopped 2026-12-13:** all repos committed and pushed; emulator closed, test backend stopped, Docker Desktop quit. **Next session: pick what's next** (3 Chat extras, 4 Sessions extras, or iPhone catch-up on the Mac, which now includes 4.2 and the EULA wording). Still open for Dallas: Prosaurus's own EULA and Privacy Policy don't say the account is shared with Greywire; fix them too? Earlier notes (2026-12-12): backend `7f28412` (migration 098, `utilities/pedalTransfers.js`, the transfer routes, the admin queue, emails to whoever must answer), web `f6d5b91` (My Pedals on the claim page, the sidebar count, the admin panel), Android `41734e1`.

**Now (2026-12-12): 4.2 Pedal transfer**, Android and web only (iPhone on the Mac later). Decided 2026-12-12 with Dallas:
- **Both sides can start one.** The owner offers a pedal from My Pedals to a username, and the recipient accepts or declines. A buyer whose claim gets a 409 (already claimed) can request the pedal, and the owner approves or declines.
- **Automatic** once both agree: the pedal moves (a `transferred` event in `greywire_pedal_events`, by the person who agreed), and other open transfers for it are cancelled.
- **Admin queue:** a buyer's request with no answer after 14 days shows on the web's Greywire admin page, where an admin completes or declines it.
- The requester doesn't learn who owns a serial (only "waiting for the owner"); an offer shows the recipient who it's from.
- Steps: 1. backend (migration 098 `greywire_pedal_transfers`, routes in `greywire.js` and `admin-greywire.js`, an email to whoever must answer); 2. web (claim page: your pedals with Transfer, open transfers, Request on a 409; admin queue); 3. Android (My Pedals, the claim screen, Home); 4. EULA and claim wording ("contact us" becomes the in-app transfer); 5. deploy.

**Stopped 2026-12-11:** 3.4 (legal wording) done in all three places and deployed; everything committed and pushed (GreywireAndroid `2be225d`, `cd106b8`; GreywireiPhone `7462ee3`; Breakroom `818e7fb`). Emulator closed, Docker Desktop quit, the test backend wasn't started. **Next session: pick what's next**: 3 Chat extras, 4 Sessions extras, or 6 iPhone catch-up on the Mac (band page fixes and Lyric Lab notes below; pull first, the legal text commit was made from Windows). Open for Dallas: Prosaurus's own EULA and Privacy Policy don't say the account is shared with Greywire; fix them too?

**2026-12-11:** 3.4 done (legal wording, see Phase 3 notes). Decided: `EMAILNANNY_CLIENT_ID`/`EMAILNANNY_CLIENT_SECRET` aren't needed for Greywire; ignore the docker compose warning. The Pixel_7_API_34 emulator is usable again: its 6 GB data partition was full of Play Store updates to Google apps; the updates were removed and the apps disabled (2.5 GB free), and `config.ini` now asks for 16 GB, which takes effect only after a wipe. The web part (Breakroom `818e7fb`, frontend only) is deployed to production; the old `index.html` is `~/prosaurus-index.html.bak-20261211` on the server.

**2026-12-08: iPhone caught up, and added four features Android lacks.** GreywireiPhone (pulled 2026-12-08, up to `e1c0855`) now has everything Android had (2.2 upload and delete, 2.5 Bands, 2.6 Set lists, 2.7 live chat, 2.8 Find and Blocked, 2.9/2.10 Profile and Settings, Block and Report), plus four features Android didn't have yet. The plan to match them, agreed 2026-12-08:

| Order | Feature | Android status |
|-------|---------|----------------|
| A | Chat tab unread badge | **done** 2026-12-08 (`bb3b09f`) |
| B | 4.1 My Pedals | **done** 2026-12-08 (`8d206a5`) |
| C | 3.1 Lyric Lab | **done** 2026-12-09 (`0a9be3c`, `000bfa5`, `c57fc7d`, step 4 song screen) |
| D | 3.2 Band pages | **done** 2026-12-10: web route (Breakroom `16dbcb4`, `4e4cf8c`, deployed 2026-12-10) and the Android setup screen |

**C, Lyric Lab (3.1)**, in about four commits (all four steps done 2026-12-09):
1. **Done 2026-12-09.** Notes for later steps: the backend sends the user's role on a song as `role` (Prosaurus's model reads `user_role`, which is never sent); `PUT /songs/:id` and `PUT /:id` replace every field, so the forms send everything (`SongDraft`, `LyricDraft`); there is no `GET /api/lyrics` list, only `/standalone`. Built but not yet tried against the backend. API layer: `LyricsApiService` (`/api/lyrics`: `GET/POST /songs`, `GET/PUT/DELETE /songs/:id`, `POST /songs/:id/collaborators`, `DELETE /songs/:id/collaborators/:userId`, `GET /standalone`, `GET/POST /`, `PUT/DELETE /:id`, `PUT /songs/:songId/reorder`) and `LyricsRepository` using `authedCall`. Adapt `../Android`'s `data/LyricsRepository.kt` and its models; check the field names against `Breakroom/backend/routes/lyrics.js`. (The iPhone CLAUDE.md says `/api/lyriclab`; the code and the backend use `/api/lyrics`.)
2. **Done 2026-12-09** (tried on the emulator against the test backend: create, edit, delete for songs and ideas, a collaboration as viewer). Deletes are on the edit forms rather than in long-press menus as on iOS; until step 4 a song opens its edit form and a viewer's song doesn't open. Lyric Lab screen inside the Sessions tab, from a "Lyric Lab" card (as on iOS): sections Songs (status badge Idea/Writing/Complete/Recorded/Released, genre, your role, lyric count) and Ideas (standalone lyrics: preview, mood, status, date); song form (title, description, genre, status, visibility private/collaborators/public, date) for create and edit, delete after confirming; quick idea and idea edit.
3. **Done 2026-12-09** (tried on the emulator: the idea moved into the new song with its text and details). The button is on the idea's edit form and waits for unsaved changes; a failed move retries without making a second song. Once step 4 is in, a promoted song should open its song screen, as on iOS. Promote to Song: an idea becomes a new song with the idea as its first lyric.
4. **Done 2026-12-09** (tried on the emulator as owner and as viewer). The song screen opens for every role; the lists open it (no longer the edit form), Edit song is in its top bar, and Promote to Song opens the new song. New lyrics start with the order after the song's last (iOS starts blank); a blank order on an edit keeps the old one, as the backend can't clear it. Collaborators are added by username (no friend picker yet). Song detail: lyrics grouped by section (Intro, Verse, Pre-Chorus, Chorus, Bridge, Hook, Outro, Idea, Other) in order, add/edit/delete lyric (section, order, mood, notes, status), and **collaborators: list, add by handle (viewer or editor) and remove** (decided 2026-12-08: Android adds and removes them, as the web does; iOS only lists them, noted in GreywireiPhone's `TODO.md`).
Use iOS's test tags (`lyric-lab-card`, `lyric-lab-screen`, `lyric-lab-add-button`, `song-<id>`, `idea-<id>`, `song-detail-screen`, `lyric-<id>`; iOS's sheets become screens or dialogs) and add tags for the collaborator controls. Shared with Prosaurus (decided 2026-11-17), so no backend work. Check whether the EULA needs a mention of lyrics (3.4).

**D, Band pages (3.2): the web route is done and deployed to production (2026-12-10)**, backend and frontend together. Rollback image on the server: `dallascaley/breakroom-backend:rollback-20261210`; the old `index.html` is `~/prosaurus-index.html.bak-20261210`. Checked on production: both sites load, the new bundle is served, `/band/<url>` on community.greywirestudio.com shows the Greywire band page ("not found" for now: production has no Greywire band pages yet), the only existing page (`stations-of-the-sun`, a Prosaurus band) still loads on prosaurus.com and answers 404 on Greywire, `/api/auth/me` answers 401 and Socket.IO answers. Breakroom `4e4cf8c` adds `/band/:bandUrl` to `greywireRoutes` (public layout, open to anyone); on Greywire the page says "Powered by Greywire Studio" and "Go to Greywire". `16dbcb4` limits `GET /api/band-page/:bandUrl` to the site's own bands (a Greywire band 404s on prosaurus.com and the other way round), except on a band's active custom domain, which shows it whatever the site. `band_url` is unique across both sites (a `UNIQUE` column, and `PUT /page` answers 409). Tested against the test backend with curl (both sites, both ways, and a custom domain) and in headless Chrome on `local.greywirestudio.com`. Found: `PUT /api/bands/:id/page` silently does nothing until `GET /page` has created the row (the web and the apps load first, so it doesn't bite). **The Android setup screen is done too (2026-12-10)**: "Band page" on the band screen (owner only) opens `BandPageScreen`, with everything below, tried on the emulator against the test backend as testuser (owner, with testadmin as a member): URL lowercased as typed, story, a color preset, saved; published (the public endpoint answered on the Greywire host) and unpublished (404, and View public page gone); testadmin's instruments set to Guitar and Vocals; three recordings featured, one dragged to the top (order saved), one taken off; a background photo uploaded (preview loaded from S3) and removed; a taken URL ("That URL is already taken") and a 4-digit hex refused; Back with unsaved settings asks first. Decided along the way: the URL, story and color save with Save, everything else as it changes (as on iOS); publishing needs a saved URL; the songs are a featured list (drag) plus the rest (Add), rather than iOS's checkboxes and arrows; each member shows their chosen instruments and Edit opens all 27. **All four of A to D are done on Android.** Next: pick from the options further down.

The plan (decided 2026-12-08): **first add a `/band/:bandUrl` route to the Greywire web community's route table** (`Breakroom/frontend/src/router/index.js`, `greywireRoutes`; Prosaurus has it at `/band/:bandUrl`), so a Greywire band's public page opens on community.greywirestudio.com, not prosaurus.com. Check there whether the public lookup (`backend/routes/band-pages.js`, `GET /api/band-page/:bandUrl`) should be limited to the site's bands, and whether `band_url` is unique across both sites. Then on Android: an owner-only "Band page" button on the band screen opening a setup screen (publish switch, URL name, story, background color presets or hex, background photo with `PhotoResize`, each member's instruments as chips, featured songs from the band's recordings with drag to reorder, "View public page" opening the Greywire URL). Endpoints: `GET/PUT /api/bands/:id/page`, `POST/DELETE .../page/background` (field `photo`), `PUT .../page/members/:userId/instruments` (`instrumentIds`), `PUT .../page/songs` (`sessionIds`); the backend also has `.../page/favicon`, which iOS skips. Adapt `../Android`'s `ui/screens/bandpage/`. iOS's "View Public Page" opens `<baseURL>/band/<url>` (prosaurus.com); once the Greywire route exists, iOS should open the Greywire one (note it for the Mac).

**For iPhone (4.2, 2026-12-13):** pedal transfers: match Android's My Pedals (Transfer dialog, Waiting for you / for others, approving asks first), Request a transfer on a claim's 409 with `code: ALREADY_CLAIMED`, and Home's count from membership's `transfersWaiting`. The EULA's section 3 wording changed too ("transfer it to the new owner from My Pedals"); copy it from `LegalDocuments.kt`.

**For iPhone (noticed 2026-12-12):** pull first: the legal wording commit `7462ee3` (lyrics shared with Prosaurus, effective date December 11, 2026) was made from the PC. The iPhone EULA is still the members-only version (1.12): section 3 is "Greywire Membership", without the free tier and subscription terms; copy section 3 ("Free Accounts, Subscriptions and Greywire Membership") and the termination clause from GreywireAndroid's `LegalDocuments.kt`, and check the Privacy Policy against it too. From now on iPhone work is done only on the Mac.

**For iPhone (noticed 2026-12-10):** band pages: "View Public Page" opens `<baseURL>/band/<url>` (prosaurus.com); now that Breakroom `4e4cf8c` and `16dbcb4` are deployed (2026-12-10) it should open `https://community.greywirestudio.com/band/<url>` (prosaurus.com will then answer 404 for a Greywire band). The background preview puts `Config.baseURL` in front of `background_photo_url`, which is already a full S3 URL, so it probably never shows. A publish with no URL is allowed (the page can't be reached); Android waits for a saved URL.

**For iPhone (noticed 2026-12-09):** Promote to Song creates the song, then moves the idea; if the move fails, saving again creates a second song (Android retries only the move). Deleting a song asks "Delete … and all its lyrics?", but the backend keeps the lyrics (`lyrics.song_id` is `ON DELETE SET NULL`): each goes back to its writer's ideas, and iOS should say so (Android does). The web's song form calls Private "Only you", but collaborators can open a private song too (`canAccessSong`); Android doesn't describe Private and Collaborators differently.

**For iPhone (noticed 2026-12-08):** Lyric Lab collaborators can't be added or removed (the API calls exist in `APIClient`, but no view uses them); noted in GreywireiPhone's `TODO.md`. The iPhone music bio editor saves plain text (Android keeps the web's formatting).

Stopped 2026-12-10: D (3.2 Band pages) done: the Breakroom web route (`16dbcb4`, `4e4cf8c`, deployed to production the same day) and the Android setup screen (`3d54bfa`, `60bd521`), all pushed. With that, A to D (the four features iPhone had first) are all on Android. Test backend container stopped, emulator closed, Docker Desktop quit; test data deleted. Nothing left to deploy. **Next session: pick what's next** from the options further down (3 Chat extras, 4 Sessions extras, or 6 iPhone catch-up on the Mac, which now includes the band page fixes noted above and the Lyric Lab notes). Open for Dallas: whether the EULA and Privacy Policy should mention that lyrics are shared with Prosaurus (3.4, below); and whether the production `.env` should set `EMAILNANNY_CLIENT_ID` and `EMAILNANNY_CLIENT_SECRET` (docker compose warned they're unset on the 2026-12-10 deploy). The Pixel 7 emulator was out of storage (fixed 2026-12-11, see above); Pixel_9_API_35 also works (on 2026-12-10 it stopped at a crash-report dialog from an earlier crash until Dallas answered it). The earlier stop note: 2026-12-09, C (3.1 Lyric Lab) done in four commits and pushed.

### Earlier (2026-12-02)

**Done 2026-11-29 on Android:** Block and Flag. Another member's profile has Block (asks first; the friends block, `POST /api/friends/block/:id`, which removes any friendship or request, keeps them out of Find and stops DMs) or Unblock, and Flag (the web's report dialog with an optional reason, `POST /api/moderation/flag` with content type `user`). The Friends tab has a fourth section, Blocked, with Unblock. Decided 2026-11-29: the apps use the friends block, not the web profile's moderation block (which only reports to admins); see `TODO.md`. (2026-11-28: 2.7 live chat finished.)

**Breakroom backend:**
- **Deployed to production 2026-11-28:** `5b941aa` (notification settings), `c139691` (`GET /api/friends/find`), `169c060` (security fix: `/api/user/all` needs a sign-in, and only admins get emails and subscriptions; others get id, handle, names, photo, is_guest) and `1c5e172` (web Find Users uses `/api/friends/find`). Checked on production: `/api/user/all` and `/api/friends/find` answer 401 without a sign-in. Rollback image on the server: `dallascaley/breakroom-backend:rollback-20261120`; the old `index.html` is `~/prosaurus-index.html.bak-20261128`.
- **Also deployed 2026-11-28 (later):** the web frontend for `1c5e172` (Find Users on the server search), and `c708748` (chat_badge_update for REST messages). Rollback image for the latter: `rollback-20261128` (the image from earlier that day). Checked: both sites load, the new Friends page chunk is served, Socket.IO answers, the protected routes answer 401.

- **Deployed to production 2026-11-30:** `a0f2915` (`POST /api/chat/dm` refuses blocked pairs, 403, and on Greywire accounts that aren't Greywire users, 404; sends in a DM are refused after a block; `backend/utilities/blocks.js`) and `7d14e34` (reading and sending in a room need membership: `GET /api/chat/rooms/:id/messages`, the REST text, image and video sends and the socket's `send_message` answer 403 in a private room or DM you're not in; public and default rooms stay open; `backend/utilities/roomAccess.js`). Tested on the test backend (DM reads and every kind of send by an outsider refused, members and public rooms still work). Rollback image on the server: `dallascaley/breakroom-backend:rollback-20261130`. Checked on production: the sites load, Socket.IO answers, chat routes answer 401 without a sign-in.

**Where we stopped (2026-11-30):** both backend fixes are deployed, and **2.5 Bands is done on Android** (no backend or web changes needed). Bands is a third section on the Sessions tab (decided 2026-11-30, matching the web); owners invite from their friends list or by username or email (decided 2026-11-30). Next: pick from the options below (2.6 set lists would build on the band screen).
**Done 2026-12-01:** the answers to yesterday's questions: the Bands badge counts only pending invites, in copper; the create-a-band form keeps its text under the paywall; in Breakroom the lock file change was discarded and the screenshots are ignored (`3679d03`). And **2.6 Set lists is done on Android** (no backend or web changes needed): a Set lists section on the band screen, and a screen per set list with add, remove, drag to reorder, rename and delete (decided 2026-12-01: a list on the band with a screen per set list, and drag handles via the Reorderable library). Next: pick from the options below.
**Done 2026-12-02:** the upload form polish (option 2 from yesterday's questions): band practices suggest names from recent practices and the band's set lists, fill in the most used one and preselect the most used band, as on the web; and the upload form keeps its file and fields under the paywall. No backend or web changes needed.
Open for Dallas:
1. **What next:** suggested options, from the list below: 3 Chat extras (images and videos, send photos, rooms), 4 Sessions extras (comments and share links, or recording), or 6 iPhone catch-up on the Mac (now 2.2, 2.5, 2.6, 2.7, 2.8, 2.9/2.10, Block and Flag).
   Suggested (2026-12-02): Chat extras next, unless the Mac is free for the iPhone catch-up.

Stopped 2026-12-02: everything pushed (GreywireAndroid `3f3da3b` and these notes; Breakroom unchanged); test backend container stopped, emulator closed, Docker Desktop quit. Nothing new to deploy.


**Notes:**
- The backend's unread counts include your own messages when you sent them from somewhere else (another device, or curl in tests), since only opening the room marks it read. The web works the same way.
- `admin_access` isn't in `breakroom_test`'s `permissions` table (it was added by hand on production), so no test account is an admin there.
- `POST /api/chat/dm` checks blocks and Greywire users since `a0f2915` (not friendship: anyone can still DM any Greywire user, as on the web). Since `7d14e34`, reading and sending need membership in private rooms and DMs; typing events still aren't checked (`TODO.md`).

**For iPhone (check while matching 2.7 live chat):** the socket handshake needs `X-Site: greywire` (and the token in `auth`), or the backend treats it as Prosaurus. REST sends are also broadcast as `new_message`, so de-duplicate by id. `roomId` in socket events can arrive as a number or a string. Room unread counts come from `/api/chat/rooms/unread-summary` (`/rooms` has none).

**Next step options (updated 2026-11-30; options 1 and 2 are done on Android):**
1. ~~**Block and Flag, plus tightening DMs**~~ (done on Android 2026-11-29; iPhone to match) (small to medium; needed before release, as Play and the App Store expect blocking and reporting in apps with user content). On other members' profiles (`UserProfileScreen`): Block (`POST /api/friends/block/:id`) and Flag (the web's flag dialog on `PublicProfilePage.vue`), and a Blocked list on Friends to unblock (`GET /api/friends/blocked`, `DELETE /api/friends/block/:id`). Backend: `POST /api/chat/dm` lets anyone message any account; limit it to Greywire users on Greywire and refuse blocked pairs.
2. ~~**2.5 Bands**~~ (done on Android 2026-11-30; iPhone to match) (large): create a band, invite by link and email, members, band sessions. Band creation hits the free-tier paywall (402, like session uploads).
3. **Chat extras** (medium): show images and videos instead of placeholders, send photos, join or create rooms.
4. **Sessions extras, 2.3/2.4** (medium to large): comments and share links on sessions, or recording in the app.
5. **Test environment** (small): add `admin_access` to `breakroom_test` so admin features can be tested; decide whether your own messages should count as unread.
6. **iPhone catch-up** (on the Mac): 2.2 upload/delete, 2.7 live chat, 2.8 Find, 2.9/2.10 Profile and Settings (notes for each are above).
7. **Release preparation** (`TODO.md`): Greywire's own upload key, push notifications, BreakTest E2E tests.

**For iPhone (check while matching Block and Flag):** use the friends block (`/api/friends/block/:id`, `/api/friends/blocked`), not `/api/moderation/block`. Flag is `POST /api/moderation/flag` with `{ content_type: "user", content_id, reason? }`. `POST /api/chat/dm` now answers 403 for blocked pairs.

**For iPhone (check while matching 2.2 upload):** the web and Android suggest band practice names from `GET /api/sessions/practice-suggestions?bandId=` (`{ defaultBandId, commonNames }`) plus the band's set list songs, fill in `commonNames[0]` unless the user typed a name, and preselect `defaultBandId` when the user has several bands. Greywire members aren't limited by the free tier (`checkFreeTierLimit`).

**For iPhone (check while matching 2.6 Set lists):** any active member can edit (not just the owner). New set lists start empty; the web suggests today's date (`yyyy-MM-dd`) as the name. Songs are plain strings and can repeat, so give each row its own id while reordering. `PUT .../songs` replaces the whole list and answers with the songs as saved (trimmed, blanks dropped). SwiftUI's `List` with `.onMove` gives drag to reorder for free.

**For iPhone (check while matching 2.5 Bands):** `GET /api/bands/:id` lists declined invites too (`status: "declined"`); hide them. `GET /api/bands` returns active bands and pending invites together (`status`). Only active members can load a band (403 otherwise). Owners shouldn't be offered Leave: the backend would let them, leaving the band without an owner. A free account gets 402 on a second band. Keep the tab's state under a profile or the paywall (Android needed `viewModel { }` for that).

**iPhone still to match:** nothing from that list: as of 2026-12-08 iPhone has all of it (see the top of this section).

**For iPhone (check while matching 2.2):** the session's recording date (`recorded_at`) comes as UTC midnight (`2026-11-24T00:00:00.000Z`); shown in local time it's a day early west of UTC. Android now formats it in UTC (`formatCalendarDate` in `Dates.kt`). iPhone probably has the same bug.

**For iPhone (check while matching the Profile):** `PUT /api/profile` writes all four fields (names, bio, work bio), and a field missing from the JSON makes the update fail. Send `workBio` back as loaded, as an explicit `null` when it's null.

**For iPhone (check while matching Settings):** `GET /api/user/notification-settings` sends `true`/`false` when there's no row yet but `1`/`0` once one is saved, and `/api/user/alternate-email` always sends `0`/`1`, so decode these booleans from numbers too (Android's `LenientBooleanAdapter`).

**Test environment (fixed 2026-11-24):**
- `breakroom_test` was missing migrations 049 (`sessions.duration_ms`) and 096 (`master_s3_key`, `master_file_size`); both are applied now, so `/api/sessions` works.
- The test backend lacked `@tus/server` because the `breakroom_backend_test_node_modules` volume kept old packages even after `--build`. Removing the volume and rebuilding fixed it. If a new backend package is missing again: `docker volume rm breakroom_backend_test_node_modules`, then rebuild.
- To start it: start Docker Desktop, then from `../Breakroom` run `docker compose --env-file .env.test -f docker-compose.test.yml up -d --build backend-test`; start the `Pixel_9_API_35` emulator.
- The test backend stores uploads in the real S3 bucket (`prosaurus-breakroom-uploads`), so delete test sessions afterwards (deleting removes the S3 files).
- `testadmin` has a pending friend request to `testuser` (sent 2026-11-26), handy for opening a profile from Friends.
- Everything was shut down at the end of 2026-11-30 (emulator, test backend, Docker Desktop). The band tests left no bands; the test recording was deleted (S3 too); testadmin's pending friend request to testuser was restored. A 1-band test as testadmin needs no setup (free tier, no bands).
- Everything was shut down at the end of 2026-11-29 (emulator, test backend, Docker Desktop). testadmin's pending friend request to testuser was restored after the block tests. The block tests left a few flags from testadmin on testuser in `breakroom_test`'s `content_flags` (harmless).
- Both `testuser` and `testadmin` are in the Greywire default rooms (General 37, Gear and Tone 38, Gigs and Bands 39) since 2026-11-28. A Socket.IO test client (signs in as testuser; `listen`, `type`, `badges`) was used for live chat tests; it lived in the session scratchpad, so recreate it with `npm install socket.io-client` if needed.
- Accounts: `testuser` holds test pedal `00000000000000A1` (member, no limits); `testadmin` is a Greywire user without a pedal (free tier: 3 band + 3 solo sessions), handy for testing the paywall. Test account `gwtest073722` exists. `npx ts-node database/setup.ts` in BreakTest resets everything.

**Working style agreed:** small commits, one change each; push after each finished step; update this file as steps finish.

## Decisions

- **2026-11-17: Greywire is for the whole band, not only pedal owners.** Buying a pedal and claiming its serial gives a free membership (no limits). Musicians who don't need a pedal (drummers, singers...) can still use Greywire the way people use Prosaurus: limited free use, then a **Greywire Studio subscription** with exactly the same limits and price as the Prosaurus subscription. This replaces the earlier "members only" rule, so the backend's `greywireAccess` middleware, the web route guard and the EULA ("The community is open to members only") all need changing (steps 1.6 to 1.11).
- **2026-11-17: One subscription for both sites.** Subscribing to Prosaurus or to Greywire Studio is the same subscription and covers both.
- **2026-11-17: Lyrics are shared between Prosaurus and Greywire**, like profiles and friends. `routes/lyrics.js` already works that way.
- **2026-11-18: Greywire users.** Friends, search, profiles and band invites on Greywire show accounts that have used Greywire (signed up, signed in or made a request there) or are members, not every account. Recorded in `users.greywire_joined_at` (migration 097).
- **2026-11-18: Email links open the website for now.** The verification and password reset emails link to the website, not the app. Deep links can come later.
- **2026-11-17: Switchyard connectivity (4.6) waits** until the hardware is further along.

## Phase 0: Requests count as Greywire

The backend serves both sites and works out the site from the `X-Site` header (native apps) or the host (browsers); see `backend/utilities/site.js`. Without `X-Site: greywire`, everything the app creates (rooms, sessions, bands) goes to Prosaurus, and friends lists aren't limited to members. With it, `middleware/greywireAccess.js` requires membership on everything except `/api/auth/`, `/api/greywire/`, `/api/eula/`, and public share links.

| Step | Backend | Web | Android | iPhone |
|------|---------|-----|---------|--------|
| 0.1 Send `X-Site: greywire` on every request | done | n/a (host) | done | ? |
| 0.2 Handle 403 `GREYWIRE_MEMBERSHIP_REQUIRED` (send to claim); goes away with 1.6 | done | done | n/a | n/a |
| 0.3 `greywire-android` / `greywire-ios` platform values for analytics | todo | n/a | todo | todo |

## Phase 1: Account basics (needed before launch)

| Step | Backend | Web | Android | iPhone |
|------|---------|-----|---------|--------|
| 1.1 Sign up (client-side password hashing, like Prosaurus) | done | done | done | done |
| 1.2 Email verification: the email's link opens the website (no deep links for now) | done | done | n/a | n/a |
| 1.3 Forgot password (`/api/auth/forgot-password`; the reset link opens the website) | done | done | done | done |
| 1.4 Claim a pedal: serial entry (`POST /api/greywire/claim`, 10 failed/hour limit) | done | done | done | done |
| 1.5 Claim a pedal: QR scan | n/a | n/a | done | done |
| 1.6 Open Greywire to non-members: remove members-only gating (`greywireAccess.js`, web `requiresMember`) | done | done | n/a | n/a |
| 1.7 Guest accounts (`isGuest`, can never be members) | done | ? | done | done |
| 1.8 One subscription for both sites (Prosaurus and Greywire Studio) | done | ? | n/a | n/a |
| 1.9 Free-tier limits on Greywire: members unlimited, others like Prosaurus (sessions 3+3, bands 1) | done | ? | n/a | n/a |
| 1.10 Paywall: handle 402 `requiresSubscription`, show plan status (`/api/billing/plan`) | done | ? | done | wip |
| 1.11 In-app purchase (Google Play Billing / StoreKit) and backend verification for the Greywire app IDs | todo | n/a | todo | todo |
| 1.12 EULA / Privacy Policy: no longer members-only; add the subscription terms | n/a | done | done | todo |

Notes:
- **1.5**: the QR code holds the serial as plain text; nothing is needed on the backend. Android uses Google's code scanner (Play services), iOS AVFoundation.
- **1.10**: (Android opens it on an upload over the limit, 2.2, and on a second band, 2.5.) The paywall screen is built in both apps, but at first nothing opened it: none of the features the apps have so far can hit a free-tier limit (uploads and bands can). Wire it up with those features (2.2 upload, 2.5 bands).
- **1.6**: until this is done on the backend, a non-member using the app gets 403 `GREYWIRE_MEMBERSHIP_REQUIRED` on everything outside `/api/auth`, `/api/greywire` and `/api/eula`.
- **1.9**: already in place: `checkFreeTierLimit` (`utilities/sessionRecords.js`) and the band limit in `routes/bands.js` let members past the limit on the Greywire site, and everyone else needs `isSubscribed`.
- **1.11**: `/api/subscriptions/google/verify` checks purchases against one package name (`GOOGLE_PLAY_PACKAGE_NAME`, Prosaurus's). The Greywire app (`com.cherryblossomdev.greywire`) needs its own; Apple verification likewise needs the Greywire bundle ID.

**1.8 (decided 2026-11-17):** one subscription covers both sites. `user_subscriptions` has no site column, so this is already how the backend works: subscribing in either app, or on either website, lifts the limits on both. The web Greywire billing page still needs checking.

## Phase 2: Music features the web community already has

Web routes: `/chat`, `/sessions`, `/friends`, `/user/:handle`, `/profile`. The Prosaurus Android app (`../Android`) has screens to adapt for each.

| Step | Backend | Web | Android | iPhone |
|------|---------|-----|---------|--------|
| 2.1 App navigation shell (somewhere to put the features below) | n/a | n/a | done | done |
| 2.2 Sessions: list, play/stream, upload, delete | done | done | done | done |
| 2.3 Sessions: record in-app | n/a | ? | todo | todo |
| 2.4 Sessions: comments, ratings, instrument tags, share links | done | done | done | wip |
| 2.5 Bands: create, invite (link and email), members, band sessions | done | done | done | done |
| 2.6 Band setlists (`/bands/:id/setlists`) | done | done | done | done |
| 2.7 Chat: rooms and direct messages (Socket.IO) | done | done | done | done |
| 2.8 Friends: list, requests, search (members only) | done | done | done | done |
| 2.9 Profile: own profile, settings, other members' profiles | done | done | done | done |
| 2.10 Musician profile (bio, "musician only"; Greywire only) | done | done | done | done |
| 2.11 Chat extras: show and send photos and videos; edit, delete and report messages; room invites, add, create, edit, delete, leave | done | done | done | todo |

Notes:
- **2.2 / 2.4**: both apps list the user's sessions and their bandmates' (`/api/sessions`, `/api/sessions/band-members`), play them (`/stream` with the token) and rate them 1 to 10. Android also uploads (`POST /api/sessions`, multipart: `audio`, `name`, `session_type`, `recorded_at`, `band_id`, `instrument_id`) and deletes your own sessions (`DELETE /api/sessions/:id`). Android also has (2026-12-15) comments with replies on every session, Edit details on your own (name, date, band or instrument: `PATCH /api/sessions/:id`) and Share (the community link). Still to do: upload and delete on iPhone (2.2), and 2.4's comments, editing and sharing on iPhone. Upload is where the paywall (1.10) first matters: the free tier allows 3 + 3 sessions, and Android shows the paywall on the 402.
- **2.7**: both apps list rooms and direct messages, open them, load earlier messages and send text. Android also has live updates (2026-11-27): an open room joins its socket room (`join_room`), and `new_message`, `message_edited` and `message_deleted` update it; after a reconnect it rejoins and reloads the newest messages. Sending stays on REST (the backend broadcasts REST messages too, so they're de-duplicated by id). The socket handshake sends `X-Site: greywire`. Android also has (2026-11-28) typing indicators (`typing_start`/`typing_stop`; `user_typing`/`user_stopped_typing`), unread counts on rooms (`/rooms/unread-summary`) refreshed live on `chat_badge_update` while the Chat tab is open, and a message button on friends (`POST /api/chat/dm`). Backend fix for this (Breakroom `c708748`): REST messages now send `chat_badge_update` too. Still to do: all of this on iPhone; images and videos (shown as a placeholder); joining or creating rooms. Android counts 2.7 as done; media and room management can be their own steps.
- **2.7 iOS bugs (found while matching it on Android, 2026-11-23):** `GET /rooms/:id/messages` already returns oldest first, but `ChatRoomViewModel` reverses it, so messages show newest at the top and "Load earlier" uses the wrong `before`; `POST /rooms/:id/messages` answers `{ message: {...} }` but iOS decodes the message itself, so sending reports an error even though the message was saved; and `before` isn't URL-encoded. Android follows the backend.
- **2.9 / 2.10** (Android, started 2026-11-24): the Profile tab shows your own profile and edits all of it: name and About bio (`PUT /api/profile`), the music bio and musician-only switch (`PUT /api/profile/musician`), instruments and bands (`/musician/instruments`, `/musician/bands`), and the photo (`POST`/`DELETE /api/profile/photo`). Bios use a formatting toolbar matching the web's. Other members' profiles (`GET /api/profile/user/:handle`) open read only from any person on the Friends tab, with About hidden for musician-only profiles. Settings (from the Profile tab) has the web's three sections: notifications (`/api/user/notification-settings`), the alternate email (`/api/user/alternate-email`) and the account deletion request (`POST /api/profile/deletion-request`). Done on Android 2026-11-26. Block and Flag on other members' profiles, and a Blocked section on Friends: done on Android 2026-11-29. Test data: testadmin has a music bio, two instruments and two bands in `breakroom_test`.
- **2.8**: both apps have the list and requests (accept, decline, cancel, remove). Android also has Find (2026-11-27): `GET /api/friends/find?q=` (added for the apps; the web still filters `/api/user/all` in the browser) and `POST /api/friends/request/:id`. Still to do: Find on iPhone. Not `/api/friends/search`, which only searches existing friends.

- **2.11** (Android, 2026-12-14, decided with Dallas that day: photos and videos both, room creation as on the web, and message actions included): no backend or web changes; everything uses existing `/api/chat` routes. Photos are shrunk to 2048px JPEGs (GIFs sent as they are); videos up to 100 MB are streamed from the file. Long-press a message for Edit/Delete (your own) or Report (others'; the backend hides a reported message at once). Rooms: invites, Add a room (discoverable, and default rooms you left), Create a room with the `create_room` permission, and the room's menu (owner: Invite, Edit, Delete; others: Leave). Inviting offers friends and friend requests, plus Find from 2 letters (Find leaves out anyone with a request either way).

## Phase 3: Prosaurus music features brought into Greywire

Decided 2026-11-17: Lyric Lab and band pages belong in Greywire. Neither is on the Greywire web route table yet.

| Step | Backend | Web | Android | iPhone |
|------|---------|-----|---------|--------|
| 3.1 Lyric Lab: songs, lyrics, collaborators (shared with Prosaurus) | done | todo | done | wip |
| 3.2 Band pages: public page per band, songs, members, instruments | done | done | done | wip |
| 3.3 Practice suggestions (`/sessions/practice-suggestions`) | done | done | done | ? |
| 3.4 EULA / Privacy Policy wording, if lyrics or band pages need mentioning | n/a | done | done | done |

Lyrics are shared between sites (decided 2026-11-17). Band pages hang off bands, which are already separate per site, but this needs checking.

- **3.1**: iPhone has it (2026-12-08) except adding and removing collaborators, hence `wip`. Android has all of it, adding and removing them too (done 2026-12-09).
- **3.4** (done 2026-12-11; Dallas: "the EULA should be accurate"): the EULA's section 4 and the Privacy Policy's "With Prosaurus" now name Lyric Lab songs and lyrics as shared with Prosaurus, the Privacy Policy's "User Content" lists songs and lyrics, and the Greywire effective date is December 11, 2026 on the web and in both apps (iOS had still said October 22). Acceptance isn't versioned, so nobody is asked to accept again (section 14: continued use is acceptance). Not changed: Prosaurus's own EULA and Privacy Policy don't mention that the account is shared with Greywire. Before: the EULA's shared-account section and the Privacy Policy's "With Prosaurus" both say profile, friends and direct messages are shared with Prosaurus, and leave out lyrics, which are shared too (Lyric Lab songs and lyrics). The Privacy Policy's "User Content" list doesn't name songs or lyrics either ("other content you create" covers them). Changing either means the web versions and both apps (`LegalDocuments.kt`) together.
- **3.2**: iPhone has it (2026-12-08), but "View public page" opens prosaurus.com. Decided 2026-12-08: add `/band/:bandUrl` to the Greywire web community first, then build it on Android and point both apps there.
- **3.3**: the upload form's name suggestions (Android 2026-12-02, as on the web). iPhone not checked.

## Phase 4: Greywire-only features

| Step | Backend | Web | Android | iPhone |
|------|---------|-----|---------|--------|
| 4.1 My Pedals: claimed pedals with serial, model, claim date | done | ? | done | done |
| 4.2 Pedal transfer request (sold or gifted pedal; described in the EULA) | done | done | done | todo |
| 4.3 Pedal catalog from the backend (replaces hard-coded Home cards) | todo | todo | todo | todo |
| 4.4 Pedal illustrations (port the website's SVGs) | n/a | n/a | done | done |
| 4.5 Pedal docs and support: manuals, power/wiring, warranty, contact | ? | ? | todo | todo |
| 4.6 Switchyard: setlists and sounds stored on the pedal | todo | todo | todo | todo |

**4.6 is on hold.** How the phone talks to Switchyard (BLE, MIDI, USB...) depends on the hardware in `GreywireStudio`, and it's too early to decide. Come back to it later.

## Phase 5: Platform and release

| Step | Backend | Web | Android | iPhone |
|------|---------|-----|---------|--------|
| 5.1 Push notifications (chat, friend requests, band invites) | done (Prosaurus FCM) | n/a | todo | todo |
| 5.2 Release signing key (own key, not Prosaurus's) | n/a | n/a | todo | todo |
| 5.3 Store listings: icon, graphics, screenshots, data safety | n/a | n/a | todo | todo |
| 5.4 Seeded Greywire member in `breakroom_test` | n/a | n/a | todo | n/a |
| 5.5 BreakTest E2E tests for the Greywire apps | n/a | n/a | todo | todo |

Notes:
- **5.1**: Firebase isn't set up (no `google-services.json`). Prosaurus registers its FCM token on login and removes it on logout; do the same.
- **5.4**: `BreakTest/database/seed-data.sql` now has two unclaimed test pedals (`00000000000000A1`, `00000000000000A2`, Flashover) for testing the claim flow. Still needed: a user who is already a member when the tests start (a grant or a claimed pedal). Until then, Home's "Member" state has only been checked in code, not on screen.
- **5.4**: `seed-data.sql` has only the Prosaurus email templates, so in tests a Greywire request falls back to them (the reset email says Breakroom and links to local.prosaurus.com). Add the Greywire `signup_verification` and `password_reset` templates (Breakroom migration 091) to the seed.
- **5.5**: the test tags are listed in `CLAUDE.md`. Use `mobile: clearApp` with appId `com.cherryblossomdev.greywire` between tests.
- **4.3 / 4.4**: the Flashover and Switchyard cards on Home are hard-coded text copied from the website. The website's pedal SVGs are in `../GreywireStudio-Website/img/`.

## Log

- 2026-12-15: 2.4 Sessions extras on Android: comments (`a7e60ea`), Edit details (`3ee785a`), Share (`68f6db5`). Tried on the emulator against the test backend; test data deleted afterwards.
- 2026-12-14: 2.11 Chat extras on Android: show photos and videos (`51449cd`), send them (`d86b748`), edit/delete/report messages (`406963f`), rooms (`ccbe0a1`). Tried on the emulator against the test backend; test data deleted afterwards.
- 2026-12-13: Deployed 4.2 to production: migration 098, backend and frontend from Breakroom `e73f24c`; rollback image `rollback-20261213`.
- 2026-12-13: 4.2 tried on the emulator (all transfer flows) and step 4, the EULA wording (Breakroom `e73f24c`, GreywireAndroid `8002618`).
- 2026-12-12: 4.2 steps 1 to 3: backend (Breakroom `7f28412`), web (`f6d5b91`), Android (`41734e1`).
- 2026-12-11: Deployed Breakroom `818e7fb` (Greywire legal wording, frontend only) to production. Checked: both sites load the new bundle, the Greywire EULA and Privacy Policy chunks carry the new text and date, `/api/auth/me` answers 401.
- 2026-12-11: 3.4 legal wording: lyrics shared with Prosaurus, in the web (Breakroom), Android and iPhone copies.
- 2026-12-10: Deployed Breakroom `16dbcb4` and `4e4cf8c` (band pages per site, Greywire `/band/:bandUrl`) to production; rollback image `rollback-20261210`.
- 2026-12-10: 3.2 Android: band page setup (`BandPageScreen.kt`, band page endpoints in `BandsApiService`). Tested on the emulator against the test backend (see Where we left off); test bands, recordings and the taken URL deleted afterwards.
- 2026-12-10: 3.2 web route: `/band/:bandUrl` on the Greywire community (Breakroom `4e4cf8c`), and band pages limited to their own site, custom domains excepted (`16dbcb4`). Tested with curl against the test backend (Greywire and Prosaurus bands on both hosts, a custom domain) and with headless Chrome on `local.greywirestudio.com`. Not deployed yet. Test bands and the test custom domain deleted.
Newest first. One line per finished step, with the commit.

- 2026-12-09: Android 3.1 Lyric Lab in four steps: API layer (`0a9be3c`), lists and forms (`000bfa5`), Promote to Song (`c57fc7d`), song screen with lyrics and collaborators. Tested on the emulator against the test backend as testuser: songs and ideas created, edited and deleted; an idea promoted (moved with its text and details, new song opened); lyrics added, moved between sections and regrouped; testadmin added as editor and removed, an unknown username refused; a testadmin song opened as viewer (read only); a deleted song's lyric back in Ideas. Test data removed afterwards.
- 2026-12-08: Android catch-up with iPhone, steps A and B: Chat tab unread badge (`bb3b09f`) and 4.1 My Pedals (`8d206a5`). Tested on the emulator against the test backend: as testadmin the badge showed 4 (3 in General, 1 DM, as `unread-summary` says), went to 5 live when testuser posted, to 1 after opening General, and stayed at 1 when a message arrived with General open; after signing out and in as testuser it showed testuser's 6. As testuser (pedal A1) Home has the My Pedals card (1); the screen shows the serial and claim date, "Built Oct 2026" with a build date set for the test (then set back to null), and Claim another pedal opens the claim screen with Back returning to My Pedals. As testadmin (not a member) there's no card. Test messages deleted afterwards.

- 2026-12-02: 2.2 Android polish: upload form name suggestions (`ef0e25c` API layer, `4044bdc` form) and the form kept under the paywall (`acd314d`). Tested on the emulator against the test backend: as testuser (two bands, three uploads to one) the most used band is preselected and its most used name filled in; the dropdown lists recent names then set list songs without duplicates; typing filters it; a picked name stays when the band changes, and an automatic one follows the band; Solo take uses the file's name. As testadmin (free tier) a fourth band practice opens the paywall, and dismissing it returns to the form with the file, name and band; Back deletes the cached file.
- 2026-12-01: 2.6 Android: band set lists (`d8c8fdd` API layer, `1ea2da7` screens). Tested on the emulator against the test backend: create (name starts as today's date), add four songs, drag the first below the third (saved order checked on the server), remove, rename, back to the band (name and song count updated); as testuser (a member, not the owner) add a song and delete the set list. Also the Bands badge for pending invites (`59d5c2c`) and the create form kept under the paywall (`c01827a`), both tested.
- 2026-11-30: 2.5 Android: Bands section on the Sessions tab (`9555458` API layer, `8089313` screens, `b6d36cb` tab state kept under a profile or the paywall). Tested on the emulator against the test backend: create (empty name, then a band; a second band as testadmin opens the paywall), invite by a missing handle (error), by handle, by email and from the friends list, cancel an invite, decline and accept as testuser, the band's recordings (open one and back), leave, edit and delete; Back from a member's profile returns to the band.

- 2026-11-30: Backend: chat reads and sends need room membership (`7d14e34`, new `utilities/roomAccess.js`); deployed to production with `a0f2915` (DM blocks).

- 2026-11-28: 2.7 Android finished: typing indicators (`7d49043`), live unread counts on rooms (`7f8d196`) and Message from Friends (`94e0ef6`); backend `c708748` (badge updates for REST messages, deployed the same day). Security fix deployed: `/api/user/all` (Breakroom `169c060`), and the web's Find Users moved to `/api/friends/find` (`1c5e172`, frontend deployed the same day). Tested against the test backend with a Socket.IO test client signed in as testuser: typing both ways (the app's start, and its stop after 3 s); Gear and Tone's badge going 1 to 3 as testuser posted, and clearing after opening the room; Message on testuser opening an empty DM, a message sent there, and the DM listed under Messages. Test data: testuser's pending invites to the three Greywire rooms were accepted (so testuser is in them now); the friendship made for the test was removed and testadmin's request to testuser sent again; test messages deleted (an empty DM between them remains).
- 2026-11-27: 2.7 Android: live updates over Socket.IO (`7d46dc2`). Tested on the emulator against the test backend, in General as testadmin: messages posted with curl appeared without reopening the room; one sent from the app appeared once; an edit and a delete from curl showed live; with the emulator's network off, a message posted meanwhile appeared after it came back (the backend log shows the reconnect and rejoin). Test messages deleted afterwards. Note: testuser isn't in the Greywire default rooms in `breakroom_test`.
- 2026-11-27: 2.8 Android finished: Find in the Friends tab (`2607d6e`), with the new backend route `GET /api/friends/find` (Breakroom `c139691`). Tested with curl (self, pending requests and non-Greywire users left out; under 2 characters refused; `%` and `_` matched literally) and on the emulator as testadmin: searched "gw", added gwtest073722, saw them under Sent, then cancelled the request.
- 2026-11-26: 2.9 Android finished: other members' profiles from Friends (`1b1c406`); Settings with notifications (`e8599c4`), the alternate email (`6fed6b8`) and the account deletion request (`0749ec2`). Backend fix (Breakroom `5b941aa`): `PUT /api/user/:id` caught `PUT /notification-settings` and `/audio-defaults` and refused them for non-admins, so those settings couldn't be saved on the web either. Tested on the emulator against the test backend: a profile opened from a sent request and Back; each notification switch saved and reloaded; an alternate email set, confirmed (in the database, as the test DB has no confirmation email template), its notices switch, and removed; a deletion request sent (then deleted from `breakroom_test`).
- 2026-11-25: 2.9/2.10 Android: Profile editing, one commit per step: names, musician-only switch, instruments, bands, photo, then the bios with a formatting toolbar. Fixes: names failed to save with a null work bio; the tab's scroll position after an edit; dialog and menu test tags for Appium. Tested on the emulator against the test backend (add, edit, remove and validation for each; photo upload from a 4000x3000 JPEG came out 1024x768; bios saved unchanged come back byte for byte).
- 2026-11-24: 2.2 Android: upload and delete, and the paywall on a 402 (1.10). Tested on the emulator: upload as a solo take with an instrument, playback of the upload, delete, and the paywall for testadmin's 4th solo session. Also fixed the recording date showing a day early. Test environment fixed (migrations 049 and 096 on `breakroom_test`, fresh `node_modules` volume).
- 2026-11-23: 4.4 Android: pedal illustrations on Home's cards, and the 632dp tablet width cap on the tabs, matching GreywireiPhone `1de7915`.
- 2026-11-23: 2.2 and 2.4 (list, play, rate) Android, matching GreywireiPhone `6c44986`.
- 2026-11-23: 2.7 (rooms and DMs over REST) Android, matching GreywireiPhone `392e675`.
- 2026-11-23: 2.8 (list and requests) Android, matching GreywireiPhone `d3c5e86`. iPhone did the same on 2026-11-22.
- 2026-11-23: 1.5, 1.7 and 1.10 (screen only) Android, matching GreywireiPhone `29dd271`: QR scan on the claim screen, guest accounts, paywall.
- 2026-11-21: 1.1, 1.3, 1.4 and 2.1 iPhone: sign up, forgot password, claim a pedal and the five tabs (GreywireiPhone `575fc88`).
- 2026-11-20: 2.1 Android: navigation shell, five bottom tabs (`ca10737`, `097c109`). Tested on the emulator: tabs switch, Back from a tab goes Home, Claim is full screen without the bar, Sign out on Profile goes to Login.
- 2026-11-20: 1.6 and 1.12 deployed to production (Breakroom); 1.12 Android legal text `3516bce`.

- 2026-11-17: 0.1 Android: `X-Site: greywire` added in `RetrofitClient`. Checked: login and claim work against the local test backend with it.
- 2026-11-18: 1.3 Android: Forgot password (`ForgotPasswordScreen.kt`), linked from Login. Tested on the emulator: invalid email, a registered email (reset email written by the test backend), an unknown email (same message, as the backend intends), and back to sign in.
- 2026-11-17: 1.1 Android: Sign up (`SignupScreen.kt`), linked from Login; afterwards the EULA step, then Home. Tested on the emulator: mismatched passwords, a taken username (409), and a new account (recorded as `signup_site = greywire`, `signup_platform = android`, put in the three Greywire rooms). The account starts unverified; the verification email links to the website (see 1.2).
- 2026-11-17: 1.4 Android: Claim a pedal screen (`ClaimPedalScreen.kt`), reached from Home's membership card. Tested on the emulator against the local test backend: bad format, unknown serial, a valid claim (typed with dashes, lowercase), Home updating to Member, and re-claiming your own pedal.
- 2026-11-17: Decisions recorded: Greywire open to non-pedal musicians (free tier + subscription), lyrics shared.
- 2026-11-17: Roadmap written.
