# PFM tutorial

*[Leggi in italiano](TUTORIAL.it.md)*

PFM (Plain Files Manager) is a fast, plain file manager for Android 8.0 and newer. It has no ads, no trackers and no internet permission. This page walks through everything it can do.

- [Install and first start](#install-and-first-start)
- [Home](#home)
- [Rearranging Home](#rearranging-home)
- [Browsing folders](#browsing-folders)
- [Sorting and views](#sorting-and-views)
- [Search](#search)
- [Selecting files](#selecting-files)
- [Favorites and folder colors](#favorites-and-folder-colors)
- [Zip files](#zip-files)
- [Trash](#trash)
- [Gestures](#gestures)
- [Settings](#settings)
- [Making PFM the default](#making-pfm-the-default)

## Install and first start

1. Download the latest `PFM-x.y.z.apk` from [Releases](https://github.com/nannolo45/lite-files/releases) and open it on your phone.
2. On first start PFM asks for **All files access**. This lets it browse, copy, move and delete files anywhere on your phone. Nothing leaves your device.
3. Updates install over the top and keep your settings.

## Home

<img src="img/home.jpg" width="300" align="right" alt="Home screen">

Home is the start screen. Each part is a section with its own title, separated by a thick line:

- **Favorites**: your pinned folders. Tap one to open it.
- **Storage**: used and free space for internal storage and the SD card. Tap to browse it.
- **Categories**: Images, Videos, Audio, Docs, Downloads, Archives, APKs and Large files, collected from the whole phone.
- **Recent files**: the latest files on your phone. **All →** opens the full list, which you can sort like any folder.
- **Trash**: files you deleted, kept for the number of days you choose.

The black bar at the bottom has **Home**, **Browse** and **Search**. Settings is the gear at the top right.

Inside a folder the Browse tab shows the folder's name. **Swipe right on it to go up** a folder and **swipe left to go back down** the way you came; the ‹ › marks show when you can. What a tap, a swipe or a long-press on Browse does can be changed in **Settings > Gestures**.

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
- **+** creates a new folder or file. PFM scrolls to the new item.
- **⋮** has show/hide hidden files, add to favorites, folder color and refresh.
- The side menu (☰) lists storage, common places, your favorites, Trash and Settings.
- Folders refresh by themselves when something changes, such as a finished download.

## Sorting and views

Under the title there are two columns:

- **SORT** shows the current order. Tap it to open the sort sheet. You can chain rules, for example *Date, newest first*, then *Name, A to Z*. Use **+ field** to add a rule and the arrows to reorder.
- At the bottom of the sheet choose **Remember for: All folders**, or **Only “this folder”** to give one folder its own order. PFM always remembers your choice.
- **VIEW** switches between **List** and **Grid**.

Categories, Recent files, Trash and search results have the same SORT and VIEW options, and each remembers its own order. Search results start in **best match** order (names that start with what you typed come first).

## Search

Search looks through the folder you are in and everything inside it. The first search in a folder lists its files in the background, so results appear as you type and get faster with every letter. To jump to where a result lives, select it and choose **Go to location** in **⋮**: PFM opens its folder and briefly highlights it. The same action works in categories and Recent files, and can be put on a file swipe.

## Selecting files

- **Long-press** a file or folder to select it. Keep your finger down and **slide over other items** to select them too. The list scrolls when you reach the edge.
- While selecting, tap items to add or remove them, swipe sideways on an item to add it and everything you then slide over, or drag up or down along the icons on the left. Other up/down drags scroll the list as usual. Each sweep adds to what is already selected, so you can leave gaps.
- The select-all button selects everything.
- The bottom bar shows the main actions: **Copy to, Move to, Favorite, Share, Delete**. The rest (Zip, Cut, Copy, Rename, Open with, Color, Info) are in **⋮**.
- **Settings > Selection actions > Swipe to select** turns sliding to select on or off and sets how deliberate the slide must be.
- You can choose which actions go in the bar and in which order: **Settings > Selection actions**. Drag ≡ to move an action above or below the line.

## Favorites and folder colors

- To add a folder to favorites, select it and tap **Favorite**, or open it and choose **⋮ > Add to favorites**. Favorites appear at the top of Home and in the side menu.
- Any folder can have a color, whether or not it is a favorite: **⋮ > Folder color…**. The color shows on its icon everywhere.

## Zip files

- Tap a `.zip` file to **extract** it: into a new folder (the highlighted choice), straight into the current folder, or hand it to another app.
- Select files and choose **Zip** to compress them.
- Zip files opened from other apps (for example a download) can be extracted too.

## Trash

Deleted files go to the Trash first, if it is on in **Settings > Files**. From the Trash you can **Restore** files or **Delete forever**. Trash is emptied automatically after 7, 14, 30 or 90 days, or never.

## Gestures

**Settings > Gestures** lets you give an action to each gesture. Home and the other screens (folders, categories, Recent, Trash) have separate sets: pick **Home** or **Folders and lists** at the top. The table shows the defaults for folders and lists; on Home, pull down searches and swipe right opens the side menu.

| Gesture | Default |
| --- | --- |
| Pull down at the top of a list | Search |
| Swipe up (on the title, an empty spot, or at the end of a list) | Sort |
| Swipe left | Nothing |
| Swipe right | Go up a folder |
| Double-tap an empty spot | Switch list / grid |
| Long-press Browse | Jump to a favorite |

Actions include search, go up, go back down, Home, Browse, next tab and previous tab (Home → Browse → Search), new folder, sort, list/grid, hidden files, refresh, select all, Trash, jump to a favorite, **open a specific folder or file** (you pick it when you choose this action), the side menu and Settings. Swipes work on the title and on empty space (every list ends with some), and side swipes that start at the very edge of the screen are ignored so the system Back gesture keeps working. Settings > Gestures has four tabs: **Home**, **Folders** (folders, categories, Recent and Trash), **Files** (long-press and swipes on a file) and **Browse tab** (tap, swipe left, swipe right, long-press on Browse, the same on every screen). Each has its own sensitivity, and each gesture has a small picture next to it.

**Swipe on a file:** in lists you can swipe a file left or right to run an action. Swipe left shares it by default; pick other actions (delete, favorite, copy to, move to, rename, info and more), turn it off or change its sensitivity under **Settings > Gestures > Files**. Long-press selects by default, but it can run any of these actions instead, and **Select** can be put on a swipe.

When a gesture takes you somewhere (Settings, Search, Trash, Home or a chosen folder), doing the same gesture again, or the opposite one, takes you back where you were. For example, if swipe up opens Settings, a pull down at the top of Settings (or another swipe up at its end) closes it.

**Sensitivity** makes gestures harder (Low) or easier (High) to trigger.

## Settings

<img src="img/settings.jpg" width="300" align="right" alt="Settings">

Settings are grouped. Tap a group to open it; only one is open at a time.

- **Appearance**: theme, pure black, accent color, whether the app icon follows the accent, animations (Normal, Subtle, Off), compact rows, grid view.
- **Icons and buttons**: file icon style (Minimal, Detailed, Solid), icon size, bottom bar buttons (Icons, Icons + labels, Labels), thumbnails for lists and Recent files.
- **Home**: long-press to rearrange and its duration, which sections are shown, how many recent files Home and the full list show.
- **Gestures**: see above.
- **Selection actions**: bottom bar and ⋮ menu.
- **Files**: hidden files, folders first, confirm delete, trash.
- **Language**: system, English or Italiano.
- **Default app** and **About** (with a link to this page).

<br clear="right">

## Making PFM the default

- **Settings > Default app** opens a folder so you can pick PFM and tap **Always**. PFM then opens folder links, “View downloads” and zip files.
- ColorOS keeps its own Files app. You can hide or disable it from its app info page.
- Android’s own “Save to” and “Choose folder” screens can’t be replaced by any app, but PFM appears inside them: open the side menu of that screen and pick **PFM** to reach your favorites and common folders.
