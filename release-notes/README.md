# Release notes

What the update dialog in PFM shows under "What's new", in plain words.

For every change a user would notice, add one new file here, for example `undo.md` (one file per change, so branches never conflict):

```
en: Undo your last file actions, like moving, renaming or deleting
it: Annulla le ultime azioni sui file, come spostare, rinominare o eliminare
```

- Repeat the pair of lines for more than one feature; keep it to one short sentence each, about what people can do, not how it's built.
- Leave the file out when nothing changes for the user.
- A release lists the files added since the previous release. Don't edit an old file to announce something new: it won't be picked up.

`scripts/release_notes.py` checks these files on every build and writes the GitHub release text, which PFM reads.
