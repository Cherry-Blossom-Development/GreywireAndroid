# GreywireAndroid - To Do

Loose ends to address later. **Features are planned in `ROADMAP.md`**, not here. When something here gets done, remove it, and match the change in GreywireiPhone.

## Accounts and auth

- **EULA status on error.** If `/api/eula/status` fails, the Legal screen shows the EULA as "Accepted" (copied from iOS, so a user isn't shown a status they can't act on). That's misleading; consider an "Unknown" state in both apps.

## Release and infrastructure

- **Release signing key.** The build is ready (`RELEASE.md`); Dallas still has to create `greywire-upload.jks` and `keystore.properties` (steps 1 to 3 there), then check a signed `bundleRelease`.
- **Play Store listing**: text is drafted in `PLAY_STORE_LISTING.md` (from iOS's `APP_STORE_LISTING.md`). Still needed: the 512px icon, feature graphic, screenshots and the Data Safety form.
- **Version bumps**: `versionCode` / `versionName` in `app/build.gradle.kts` (currently 1 / 0.1.0).

## Moderation

- **Two block systems (backend and web).** The friends block (`friends.status = 'blocked'`, `/api/friends/block`) cuts the connection and shows in the Blocked lists; the moderation block (`user_blocks`, `/api/moderation/block`) reports the person to admins and does nothing else. The apps use the friends block (decided 2026-11-29), but the web's profile page and chat menus use the moderation block, so a block made there doesn't show in the app's Blocked list. Both stop DMs since 2026-11-29 (`backend/utilities/blocks.js`). Consider making the web use the friends block too, or one block that does both.
- **Blocked people's messages in shared rooms.** Blocking stops DMs, but a blocked person's messages still show in rooms you share (General and so on), in the apps and on the web. Apple's guideline 1.2 expects blocking to hide their content; hide them in the room view (both apps), at least with a "Blocked message" stand-in.
- **Typing events aren't checked (backend).** The socket's `typing_start` / `typing_stop` are relayed to a room without checking membership, so anyone could show "typing…" in a room they're not in (nothing is read or saved). Small; check membership as `send_message` does (`backend/utilities/roomAccess.js`).
- **Flag a chat message on iPhone.** Android has it since 2026-12-14 (long-press, Report); iPhone still only flags profiles.

## Polish

- **Photos and videos in the DM list.** `/api/chat/dms`'s `last_message` is only the text, so a conversation whose last message is a photo or video shows no preview line. The web says "sent an image"; a backend change (send `last_image_path` / `last_video_path`, or a ready-made preview) would let the apps do the same.
- **Video thumbnails in chat.** A chat video shows as a plain play tile. A frame from the video (Coil's video decoder, or a thumbnail the backend makes on upload) would look better.


- **Splash icon size.** On Android 12+ the splash icon nearly fills its circle. The adaptive foreground (`ic_launcher_foreground.xml`, scale 1.2) could be a bit smaller.
- **Sign out button.** The outlined "ghost" button in the header has a faint fill; the website's ghost button is fully transparent. Check `GreywireGhostButton` colors.

- **Heading in the bio editor.** After pressing Enter at the end of a heading, the new line stays a heading, and the H button can't turn it off until something is typed (a `compose-rich-editor` quirk; the web's Tiptap starts a normal paragraph). Type, then tap H. A fix could watch for Enter after a heading and reset the new paragraph.
- **Unsaved changes.** Back on the profile edit screens (Edit profile, music bio, instrument, band) discards changes without asking. Consider a "Discard changes?" confirmation.

## Testing

- **Band invites send real email in the test environment (backend).** `routes/bands.js` calls SES even with `NODE_ENV=test`, unlike the auth and pedal transfer emails, which are written to `backend/test-emails/`. So the E2E tests make band invites in the database, and inviting by username or email isn't covered. Write them to a file in tests too, then test it.
- **Popups need `Modifier.popupTestTags()`.** Dialogs and dropdown menus are separate windows that don't inherit `testTagsAsResourceId` from `MainActivity`. Use the modifier on any new one (fixed 2026-11-25 for the existing ones).

## Dev environment notes

- The `Pixel_7_API_34` emulator's 6 GB data partition fills up with Play Store updates to Google apps. On 2026-12-11 the updates were removed and those apps disabled (2.5 GB free); its `config.ini` asks for 16 GB, which applies after a wipe. `Pixel_9_API_35` also works.
