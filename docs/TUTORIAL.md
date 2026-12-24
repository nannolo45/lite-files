# PFM tutorial

*[Leggi in italiano](TUTORIAL.it.md)*

PFM (Plain Files Manager) is a fast, plain file manager for Android 8.0 and newer. It has no ads and no trackers, and it only goes online to reach network storage you add yourself. This page walks through everything it can do.

- [Install and first start](#install-and-first-start)
- [Home](#home)
- [Rearranging Home](#rearranging-home)
- [Browsing folders](#browsing-folders)
- [Sorting and views](#sorting-and-views)
- [Search](#search)
- [Selecting files](#selecting-files)
- [Renaming many files](#renaming-many-files)
- [Undo](#undo)
- [Favorites and folder colors](#favorites-and-folder-colors)
- [Archives](#archives)
- [Clean up](#clean-up)
- [Network storage](#network-storage)
- [Trash](#trash)
- [Gestures](#gestures)
- [Settings](#settings)
- [Making PFM the default](#making-pfm-the-default)

## Install and first start

1. Download the latest `PFM-x.y.z.apk` from [Releases](https://github.com/nannolo45/lite-files/releases) and open it on your phone.
2. On first start a short setup walks you through language, **All files access** (needed to browse, copy, move and delete files anywhere on your phone; once you switch it on, setup moves on by itself), theme and accent, list or grid, and making PFM the default. The last page sums up your choices, lets you turn automatic update checks on or off, and offers **Show me around**.
3. **Show me around** is a guided walk on the real main screen: it dims the app and lights up Home, your storage, the Browse tab, Search, the side menu and Settings one at a time, with a touch dot acting out the gestures (long-press, swipe, pull down). **End tour** leaves at any point; the last card offers **More tips**, short animations of gestures, selecting, file swipes, Trash, archives and network storage.
4. From **Settings › About** you can run **First-start setup**, **Show me around** or **Tips** again.
4. Updates install over the top and keep your settings. You don't need to download them yourself: when a new release is on GitHub, PFM offers it when you open the app (at most once an hour) with a short list of what's new in every version you missed. Tap **Update** and PFM downloads and installs it. The first time, Android may ask you to allow PFM to install apps and to confirm the update; on Android 12 and later, later updates usually install without asking. To have PFM open again by itself afterwards, turn on **Reopen after an update** in the update window or in **Settings › About**: Android asks you to allow "Display over other apps" for PFM, which PFM uses only for this. If that switch is greyed out, open PFM's App info page, tap **⋮** and choose **Allow restricted settings**. Without it you get a notification to tap. **Later** hides that version until a newer one comes out. You can also check by hand, or turn the automatic check off, in **Settings › About**.

## Home

<img src="img/home.jpg" width="300" align="right" alt="Home screen">

Home is the start screen. Each part is a section with its own title, separated by a thick line:

- **Favorites**: your pinned folders. Tap one to open it.
- **Storage**: used and free space for internal storage and the SD card. Tap to browse it.
- **Categories**: Images, Videos, Audio, Docs, Downloads, Archives, APKs and Large files, collected from the whole phone.
- **Recent files**: the latest files on your phone. **All →** opens the full list, which you can sort like any folder.
- **Trash**: files you deleted, kept for the number of days you choose.

The black bar at the bottom has **Home**, **Browse** and **Search**. Settings is the gear at the top right.

<br clear="right">

## Rearranging Home

Home works like a phone launcher:

1. **Long-press** anything on Home. A black **Rearranging Home** bar appears and the tiles start to wiggle.
2. You can now let go. To move a tile (a favorite or a category), hold it for a moment and drag it. The other tiles slide out of the way.
3. To move a whole section, hold its **title** and drag it up or down.
4. Tap **Hide** on a section title to hide it, and **Show** to bring it back.
5. Tap **Done**, or press Back, when you are finished.

Everything is saved as soon as you drop it. If you would rather not use long-press, turn off **Settings > Home > Long-press to rearrange**. An **Edit home** link then appears at the bottom of Home instead. The same place lets you change how long the long-press takes.

## Browsing folders

- The big title is the folder you are in. The path above it (the breadcrumbs) can be tapped to jump back to any parent folder.
- At the top: **☰** opens the side menu, the **gear** opens Settings, **+** creates a new folder or file (PFM scrolls to it) and **⋮** has show/hide hidden files, add to favorites, folder color, refresh and **Undo history**.
- You can move these buttons in **Settings > Icons and buttons > Top bar**: tap **Left** or **Right** under each one, and drag ≡ to change the order.
- Each row shows its details **under the name** and **at the end** of the row. By default that is the date and, for folders, how many folders and files sit directly inside, under the name, and the size at the end. A folder's size counts everything inside it, at every level; it is worked out in the background, so a **…** shows for a moment in large folders. In **Settings > Files and folders > Row details** you pick, for size, date, folder contents and type, whether each goes under the name, at the end, or is hidden, and drag ≡ to set the order. Every row follows it.
- The side menu lists storage, common places, your favorites, Trash and Settings.
- **The Browse tab** at the bottom shows the name of the folder you are in. **Swipe right on it to go up** a folder and **swipe left to go back down** the way you came; the ‹ › marks show when you can. What a tap, swipe or long-press on it does can be changed (see [Gestures](#gestures)).
- Folders refresh by themselves when something changes, such as a finished download. **⋮ > Refresh** (or a gesture) reloads whatever is on screen, shows a bar while it works and then the item count.

## Sorting and views

Under the title there are two columns:

- **SORT** shows the current order. Tap it to open the sort sheet. You can chain rules, for example *Date, newest first*, then *Name, A to Z*. Use **+ field** to add a rule and the arrows to reorder.
- At the bottom of the sheet choose **Remember for: All folders**, or **Only “this folder”** to give one folder its own order. PFM always remembers your choice.
- **VIEW** switches between **List** and **Grid**.
- Names sort the way people read them: *photo2* comes before *photo10*, and case doesn't matter. Sorting by size or type keeps folders together at the top (folders are ordered by how many items they hold). Files you just created, copied or extracted count as just modified.

Categories, Recent files, Trash and search results have the same SORT and VIEW options, and each remembers its own order. Search results start in **best match** order (names that start with what you typed come first).

## Search

- Tap **Search** in the bottom bar (or use a gesture). It looks through the folder you are in and everything inside it; from Home it searches the whole internal storage. Tap Search again, or Back, to close it.
- The first search in a folder lists its files in the background, so results appear while you type and get faster with every letter.
- Results start in **best match** order (names that start with what you typed come first). Tap **SORT** to sort them like any list, and **VIEW** for list or grid.
- Open a folder or an archive from the results, then go **Back** to return to the same results, where you left them. A search that was still running carries on in the meantime. The same goes for files opened in another app.
- **Go to location**: select a result and choose it at the top of **⋮**. PFM opens the file's folder, scrolls to it and highlights it for a moment. It also works in categories and Recent files, and can be put on a long-press or swipe (see [Gestures](#gestures)).

## Selecting files

- **Long-press** a file or folder to select it. Keep your finger down and **slide over other items** to select them too. The list scrolls when you reach the edge.
- While selecting:
  - tap items to add or remove them;
  - **swipe sideways** on an item to add it and everything you then slide over;
  - or **drag up or down along the icons** on the left.
  Other up/down drags scroll the list as usual. Each sweep adds to what is already selected, so you can leave gaps.
- The select-all button selects everything.
- The bottom bar shows the main actions: **Copy to, Move to, Favorite, Share, Delete**. The rest (Go to location, Zip, Cut, Copy, Rename, Open with, Color, Info, and Save locally for network files) are in **⋮**.
- **Share** works on folders too. Apps can only receive files, so PFM first packs each folder into a zip with the same name and shares that; files selected with it go as they are. If you leave PFM while it packs a big folder, a notification tells you when it is ready. The temporary zip is deleted after a day.
- While files are copied, moved, uploaded or downloaded, a bar under the title fills up and shows the file being copied, how much is done of how much, the speed and the time left. **Cancel** stops it; a file that was only half copied is removed. You can leave PFM or turn the screen off meanwhile: the work goes on, with its progress and **Cancel** in a notification, and another notification tells you when it is done.
- **When a name is already taken** in the folder you copy, move or extract into, PFM asks once before changing anything: **Keep both** (the new one gets a number), **Replace**, or **Skip**. With Replace and Skip, folders of the same name are merged. Copies to or from a network folder always keep both.
- **Moving to another place**, such as an SD card or a network folder, deletes the original only after PFM has checked that the copy is complete. If it isn't, PFM says so and keeps the original.
- **Settings > Selection actions**: tap **Bottom bar** or **⋮ menu** under each action to choose where it goes, drag ≡ to change the order, and turn **Swipe to select** on or off with its own sensitivity.

## Renaming many files

Select two or more files (or folders) and choose **⋮ > Rename**. Type once, and the preview shows the new name of every file as you go.

- **New name** is the pattern. **+ Old name**, **+ Number** and **+ Date** add `{name}`, `{n}` and `{date}` where the cursor is. For example `Trip {n}` gives *Trip 1.jpg*, *Trip 2.jpg*…, and `{date} {name}` puts the day the file was last changed in front of its name. The extension (*.jpg*) always stays.
- With a number you can choose where it **starts** and how many digits it has (1, 01, 001, 0001). Files are numbered in the order they have on screen, so sort the folder first.
- **Find** and **Replace with** change part of the old name (capitals don't matter). Leave *Replace with* empty to remove the text. The pattern must contain `{name}` for this to show.
- **Letters** writes the names in lowercase, UPPERCASE or with Each Word capitalized.
- Names that can't be used are marked in red (two files with the same name, a name already in the folder, or a character that isn't allowed), and **Rename** stays off until they are fixed. If one file can't be renamed, none are.
- On network folders files are renamed one at a time.

## Undo

- After you delete files to the trash, move them or rename them, a bar at the bottom offers **Undo** for a few seconds.
- **Undo history** keeps the last 20 of these changes, also after you close PFM. Open it from the side menu, or from **⋮** in a folder, and tap **Undo** next to any of them.
- If something else has taken a moved or deleted file's place meanwhile, the file comes back with a number added to its name. Files that were moved, renamed or deleted again since can't be put back: undo the later change first.
- A file that a move replaced is gone for good: Undo brings back the moved file, not the one it replaced.
- Copies, extracted files, permanent deletions, Clean up (it has its own Undo) and changes on network folders are not in the history.

## Favorites and folder colors

- To add a folder to favorites, select it and tap **Favorite**, or open it and choose **⋮ > Add to favorites**. Favorites appear at the top of Home and in the side menu.
- Any folder can have a color, whether or not it is a favorite: **⋮ > Folder color…**. The color shows on its icon everywhere.

## Archives

- Tap an archive to **look inside** (the highlighted choice), or to extract it whole: into a new folder, straight into the current folder, or hand it to another app. PFM opens zip, **RAR** (RAR 4 and RAR 5), **7z**, **tar** and its compressed forms (`.tar.gz`/`.tgz`, `.tar.bz2`, `.tar.xz`, `.tar.lzma`), single compressed files (`.gz`, `.bz2`, `.xz`, `.lzma`, `.Z`), and also ISO, CAB, ARJ, LZH, CPIO, DEB, RPM and WIM.
- Extracting into the current folder never overwrites anything without asking (see [Selecting files](#selecting-files)). If the archive is damaged or you cancel, the folder stays as it was.
- **Look inside** opens the archive like a folder, in the same screen: path, Sort and View, search and going up and back down all work. Going up from its top takes you back to the folder it is in.
  - Tap a file to open it. PFM unpacks only that file, to a temporary copy, so changes made in another app are not saved into the archive. An archive inside the archive opens the same way.
  - Select files or folders, then **Extract to** puts them in a folder you pick. **Copy** and then **Paste** in any folder works too, network folders included. **Share** works too (a folder is sent as a zip), and **Open with** works on files.
  - **Extract all**, at the bottom, unpacks everything into a new folder in the place you pick.
  - Extracting from inside an archive never replaces a file: if the name is taken, the new one gets a number.
  - The archive itself is never changed: there is no renaming, deleting or adding in it, and no thumbnails.
  - Works on network folders too (the archive is fetched first). `.tar.gz` and the like are unpacked to a temporary file first, so big ones take a moment to open. A single compressed file (`notes.txt.gz`) can only be extracted.
- **Passwords**: for an encrypted zip, RAR or 7z, PFM asks for the password, and asks again if it was wrong. Archives that also hide their file names (RAR `-hp`, 7z with encrypted headers) work too.
- Select files and choose **Zip** to compress them.
- Zip files opened from other apps (for example a download) can be extracted too.
- **Split files** are put back together. Keep all the parts in the same folder and tap any of them. PFM reads these styles:
  - Split zips from Info-ZIP, WinZip or WinRAR: `name.z01`, `name.z02`, … `name.zip`.
  - RAR volumes: `name.part1.rar`, `name.part2.rar` … or the older `name.rar`, `name.r00`, `name.r01` ….
  - Files cut into pieces by 7-Zip, HJSplit, Total Commander or the `split` command: `name.ext.001` (or `.000`, `.00`), `name.ext.aa` and `name.ext.part1`. An archive cut this way (`.7z.001`, `.zip.001`…) can be extracted directly or joined back into one file; any other file (a video…) can be joined back into one file.
  - If a part is missing, PFM says which one. On a network folder, save all the parts to the phone first (password-protected archives too).
- Not supported: `.zst` (Zstandard) files.

## Clean up

**Clean up** finds files you can remove to free space. Open it from the **Clean up** section on Home (second to last at first; move it or hide it like any other section), from the side menu, or with a gesture (the **Clean up** action in Settings > Gestures). The first time it scans the whole phone, which takes a few seconds; the result is kept while PFM is open, and the ↻ button scans again.

- **Safe to clean now** (the orange panel) lists things you never need to check: PFM's own trash, other apps' trash (the Gallery's recently deleted files), thumbnail caches, temp files and logs, and empty folders. Untick any of them, tap **Clean**, then tap again within three seconds to confirm. A bar shows the progress, and the result says how much was freed after checking the files are really gone. These are deleted for good.
- **Worth a look** shows the rest as cards, biggest first: large files (over 100 MB), messaging media (WhatsApp and Telegram, one row per folder), duplicates (extra copies; one copy always stays), installers (APK files), raw + JPG pairs (the JPG copy of a raw photo), old downloads (not changed for 90 days) and screenshots older than a month.
- Tap a card to see its files. Some come ticked: old versions of an app's installer, extra copies of duplicates, JPG copies of raw photos and the WhatsApp **Sent** folders. Tap a row to tick it, long-press to open the file, then tap **Move to trash**. Use the search line to find files by name. **SORT** and **VIEW** work as in folders: the same sort sheet (name, date, size, type, with a second and third rule), list or grid, and rows show the details you picked in Settings. The lists start biggest first and remember your sort. While files move, the bar shows the progress; then they leave the list and a bar with **Undo** stays for 10 seconds.
- Files moved to the trash still take space until the trash empties (see Trash below), or until you clean **PFM trash** from the orange panel.
- **App caches** asks Android to clear the cache of every app at once. Android keeps other apps' folders closed, so PFM can't do this itself.

## Network storage

PFM can open folders on a NAS, a computer or a server on your network: **SMB** (Windows shared folders and most NAS boxes: Synology, QNAP, TrueNAS, a router's USB disk), **SFTP** (any machine with SSH) and **WebDAV** (Nextcloud, ownCloud and many NAS web shares).

- Tap **+ Add network storage** under the storage bar on Home (also in the side menu and in **Settings > Network storage**). Pick the protocol and type the server's address (for example `192.168.1.20` or `nas.local`).
  - **SMB**: type the share's name, optionally followed by a folder (`photos` or `photos/2024`). Leave the username empty for guest access. The domain is usually empty.
  - **SFTP**: your username and password on that machine, and optionally the folder to start in (`/volume1/photos`). The first time, PFM remembers the server's key. If the key ever changes, PFM stops before sending your password. If you reinstalled the server on purpose, remove the connection and add it again.
  - **WebDAV**: the WebDAV path (for Nextcloud, `/remote.php/dav/files/USER`). Turn off **Use HTTPS** only for plain http servers on your home network.
- Saved connections appear under the phone's storage on Home and in the side menu. On Home each one also shows its used and free space when the server reports it (SMB and most SFTP servers do, WebDAV only sometimes). It's checked in the background at most once a minute and after you change files there, and the last known numbers stay when the server can't be reached. Tap one to browse it. Tap a folder to go in, and use ← or the back gesture to go up. To change their order, long-press Home to rearrange it, then hold a volume and drag it. A network folder opens in the same screen as a phone folder: the same top bar, path, Sort and View row, bottom bar, search (which also looks in subfolders), selection actions, file swipes and gestures. Favorites, folder colors and zip work there too (zipping or extracting fetches the files, does the work on the phone and sends the result back). Thumbnails load only for what's on screen, over a separate connection so browsing never waits for them, and are kept on the phone so each picture is fetched once. Most photos only need their built-in preview; videos read just the part of the file they need.
- **Opening a file** downloads a copy and opens it in the matching app. If you edit it there, save it to the phone and paste it back to the share, because changes don't go back to the server by themselves. The copies are kept under **Settings > Network storage > Downloaded copies**, where you can clear them.
- **Long-press** to select. From the bar you can **Copy** or **Cut** (then open a phone folder or another network folder and tap **Paste**), **Download** to a phone folder, **Share**, **Rename** or **Delete**. Deleting on the network is permanent, because network files don't go to PFM's trash.
- **⋮ > Save locally** copies the selected network files and folders to the phone in one tap, into **Download** unless you pick another folder under **Settings > Network storage > Save locally to**. You can also place it in the bottom bar (**Settings > Selection actions**).
- **Uploading**: copy or cut files on the phone, open a network folder and tap **Paste**. You can also use **+ > Upload from phone** (also in **⋮**) to pick files from any app. **⋮ > Edit connection** changes the address or password.
- **Away from home (Tailscale or another VPN)**: use the server's Tailscale address (`100.x.y.z`) or its MagicDNS name (`nas` or `nas.your-tailnet.ts.net`) as the server address, with the VPN app turned on. You can save the same NAS twice, once with its home address and once with its Tailscale address.
- **If the server can't be reached** (VPN off, other Wi-Fi, drive asleep), PFM gives up after about 8 seconds and says so, with **Try again** and **Edit connection**. Nothing else in PFM waits for it.
- Passwords are stored encrypted, with a key kept in Android's keystore. PFM connects only to the servers you add.

## Trash

Deleted files go to the Trash first, if it is on in **Settings > Delete and trash**. From the Trash you can **Restore** files or **Delete forever**. Trash is emptied automatically after 7, 14, 30 or 90 days, or never. The Trash shows its total size at the top, and on its Home tile next to the item count. When you select files anywhere, the header shows how many you picked and their combined size (folders included).

## Gestures

**Settings > Gestures** gives an action to each gesture. It has four tabs, each with its own sensitivity (Low is harder to trigger, High easier), and every gesture has a small picture next to it.

**Home** and **Folders** (folders, categories, Recent, Trash and search results) have their own set of these gestures:

| Gesture | Folders default | Home default |
| --- | --- | --- |
| Pull down at the top of a list | Search | Search |
| Swipe up (on the title, an empty spot, or at the end of a list) | Sort | Nothing |
| Swipe left | Nothing | Nothing |
| Swipe right | Go up a folder | Side menu |
| Double-tap an empty spot | Switch list / grid | Nothing |

Swipes work on the title and on empty space (every list ends with some). Side swipes that start at the very edge of the screen are ignored so the system Back gesture keeps working.

**Files** is about a file or folder in a list:

| Gesture | Default |
| --- | --- |
| Long-press | Select |
| Swipe left | Share |
| Swipe right | Nothing |

Each can be **Select** or a file action: share, delete, favorite, copy to, move to, rename, open with, zip, color, info or go to location. To turn a gesture off, choose **Nothing**. Swipes don't run while you are selecting, in Trash, or in grid view.

**Browse tab** is about the Browse button at the bottom, the same on every screen:

| Gesture | Default |
| --- | --- |
| Tap (inside a folder) | Nothing |
| Swipe left | Go back down |
| Swipe right | Go up a folder |
| Long-press | Jump to a favorite |

**Actions** you can pick: search, go up, go back down, Home, Browse, next tab and previous tab (Home → Browse → Search), new folder, sort, list/grid, hidden files, refresh, select all, Trash, jump to a favorite, **open a specific folder or file** (you choose it when you pick this action), the side menu and Settings.

**Going back:** when a gesture takes you somewhere (Settings, Search, the side menu, Trash, Home, Browse, another tab or a chosen folder), a gesture takes you back where you were. Which one is set per gesture: open the gesture's menu and pick, under **Going back**, the **same gesture** again, the **opposite** one (the default), **either**, or **none**. The row shows it, for example *Settings · back: opposite*. For example, if swipe up opens Settings, swiping down at the top of Settings closes it (or swiping up again at its end, with "Same gesture").

Gestures are off while you are selecting files or rearranging Home. **Reset** at the bottom puts every gesture back to its default.

## Settings

<img src="img/settings.jpg" width="300" align="right" alt="Settings">

Settings are grouped. Tap a group to open it; only one is open at a time.

To find a setting quickly, type in **Search settings** at the top. Each match shows where it lives (for example *Gestures › Browse tab*); tap it to open that group and tab, scroll to the setting and highlight it for a moment.

- **Appearance**: theme, pure black, accent color, whether the app icon follows the accent, animations (Normal, Subtle, Off).
- **Files and folders**: grid view, compact rows, hidden files, folders first, thumbnails, row details, folder sizes, date format (phone default, numeric, day first, ISO), show the time and its format (phone default, 24-hour, 12-hour).
- **Icons and buttons**: file icon style (Minimal, Detailed, Solid), whether a file's type (PDF, JPG…) is written in the icon or under its symbol, icon size, the top bar buttons, the bottom bar buttons (Icons, Icons + labels, Labels).
- **Home**: long-press to rearrange and its duration, which sections are shown, recent files (how many, tile size, previews, length of the full list).
- **Gestures**: four tabs (Home, Folders, Files, Browse tab), see [Gestures](#gestures).
- **Selection actions**: swipe to select, and which actions sit in the bottom bar or the ⋮ menu.
- **Delete and trash**: confirm delete, trash and when it empties itself.
- **Network storage**: saved connections (tap one to edit or remove it), add a new one, and clear the downloaded copies of network files.
- **Language**: system, English, Deutsch, Italiano or Русский.
- **Default app** and **About** (with a link to this page).

<br clear="right">

## Making PFM the default

- **Settings > Default app** opens a folder so you can pick PFM and tap **Always**. PFM then opens folder links, “View downloads” and zip files.
- ColorOS keeps its own Files app. You can hide or disable it from its app info page.
- Android’s own “Save to” and “Choose folder” screens can’t be replaced by any app, but PFM appears inside them: open the side menu of that screen and pick **PFM** to reach your favorites and common folders.
